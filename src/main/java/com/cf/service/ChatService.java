package com.cf.service;

import com.cf.common.BadWords;
import com.cf.common.BizException;
import com.cf.common.ParamUtil;
import com.cf.common.TimeUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 聊天室业务：拉取新消息、发送消息（普通用户和站长的发送规则略有不同）。
 */
@Service
public class ChatService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private UserService userService;

    /**
     * 聊天室页面说明（cf2_notice 表 noticeid=7 的内容）。
     *
     * @return { notice: "聊天室说明文字" }
     */
    public Map<String, Object> pageInfo() {
        Map<String, Object> result = new java.util.LinkedHashMap<String, Object>();
        result.put("notice", userService.getNoticeContent(7));
        return result;
    }

    /**
     * 获取 id 大于 maxId 的聊天消息（按 id 从小到大）。
     *
     * <p>表 cf2_chat 只存了 userid，用户名和头像要去 cf2_user 表里关联查询（LEFT JOIN）。
     * 站长的消息 userid = -1，cf2_user 里没有这条记录，所以用 CASE WHEN 特殊处理：
     * 用户名固定显示“站长”，头像留空（前端会显示默认头像）。</p>
     */
    public List<Map<String, Object>> messages(long maxId) {
        // 站长发放 CDKEY 的消息格式固定为「【CDKEY福利】站长发放 xQB CDKEY 一枚：XXXX-XXXX-XXXX-XXXX，...」。
        // 这里从消息文本里提取标准 19 位 CDKEY 并左连 cf2_cdkey，把兑换状态（兑换人、兑换时间）一起返回，
        // 前端据此给已兑换的发放消息加「已兑换」标记，无需改表结构，历史消息也自动生效。
        String cdkeyExpr = "SUBSTRING(c.message, LOCATE('一枚：', c.message) + CHAR_LENGTH('一枚：'), 19)";
        String isCdkeyMessage = "c.is_zhanzhang = 1 AND c.message LIKE '【CDKEY福利】%' AND LOCATE('一枚：', c.message) > 0";
        String sql = "SELECT c.id, c.userid, "
                + "CASE WHEN c.userid = -1 THEN '站长' ELSE u.username END AS username, "
                + "c.message, c.sendtime, "
                + "CASE WHEN c.userid = -1 THEN NULL ELSE u.head END AS head, "
                + "c.is_zhanzhang, "
                + "CASE WHEN " + isCdkeyMessage + " THEN " + cdkeyExpr + " END AS cdkey, "
                + "k.userid AS redeemed_userid, k.username AS redeemed_by, "
                + "ru.head AS redeemed_head, "
                + "k.qb AS redeemed_qb, k.redeemtime AS redeemtime "
                + "FROM cf2_chat c LEFT JOIN cf2_user u ON c.userid = u.userid "
                + "LEFT JOIN cf2_cdkey k ON " + isCdkeyMessage + " AND k.cdkey = " + cdkeyExpr + " "
                // 兑换人可能修改过头像，这里再左连一次 cf2_user 取最新头像，给「已兑换」悬浮卡片显示
                + "LEFT JOIN cf2_user ru ON k.userid = ru.userid "
                // 老版本兑换成功时会往聊天室发一条站长通知「【CDKEY兑换】...」，
                // 现在不再发送，而且历史里的这类通知也不在聊天列表显示（兑换信息改在「已兑换」悬浮提示里看）
                + "WHERE c.id > :maxId AND NOT (c.is_zhanzhang = 1 AND c.message LIKE '【CDKEY兑换】%') "
                + "ORDER BY c.id ASC";
        return jdbc.queryForList(sql, map("maxId", maxId));
    }

    /**
     * 已兑换的 CDKEY 状态列表（给聊天室同步「已兑换」标记用）。
     *
     * <p>兑换时不再往聊天室发通知消息，所以聊天室每轮轮询除了拉新消息，还会拉一次这个状态，
     * 把之前已加载的「站长发放 CDKEY」消息补上兑换人、兑换人头像、面额和兑换时间。</p>
     *
     * @return [{ cdkey, redeemed_userid, redeemed_by, redeemed_head, redeemed_qb, redeemtime }, ...]
     */
    public List<Map<String, Object>> redeemedCdkeys() {
        return jdbc.queryForList(
                "SELECT k.cdkey, k.userid AS redeemed_userid, k.username AS redeemed_by, "
                        + "u.head AS redeemed_head, k.qb AS redeemed_qb, k.redeemtime AS redeemtime "
                        + "FROM cf2_cdkey k LEFT JOIN cf2_user u ON k.userid = u.userid "
                        + "WHERE k.userid IS NOT NULL",
                map());
    }

    /**
     * 普通用户发送聊天消息。
     * 规则（与老项目一致）：不能为空、不能纯空格、不能超过 3000 字节、敏感词替换成 **。
     *
     * @return 成功提示语
     */
    public String sendUserMessage(Integer userid, String username, String msg) {
        // 1. 空消息校验（输入 "0" 视为有效内容）
        if (msg == null || msg.isEmpty() || "0".equals(msg)) {
            if ("0".equals(msg)) {
                checkChatPermission(userid);
                insertChat(userid, msg, 0);
                return "发送聊天消息成功！";
            }
            throw new BizException("请输入聊天消息!");
        }
        // 2. 纯空格
        if (ParamUtil.isSpaceOnly(msg)) {
            throw new BizException("聊天消息不能为纯空格!");
        }
        // 3. 是否被站长禁言（chatroot：1 允许，0 禁言）
        checkChatPermission(userid);
        // 4. 长度限制：老项目 strlen 按字节算（UTF-8 下一个汉字 3 字节），这里保持一致
        if (utf8Length(msg) > 3000) {
            throw new BizException("聊天消息内容超出限制！");
        }
        // 5. 敏感词过滤，然后入库
        String filtered = BadWords.filterChatMessage(msg);
        insertChat(userid, filtered, 0);
        return "发送聊天消息成功！";
    }

    /**
     * 站长（后台管理员）发送聊天消息：不受敏感词和禁言限制，userid 固定 -1，is_zhanzhang = 1。
     *
     * @return 成功提示语
     */
    public String sendAdminMessage(String msg) {
        if (msg == null || msg.isEmpty() || "0".equals(msg)) {
            if ("0".equals(msg)) {
                insertChat(-1, msg, 1);
                return "发送聊天消息成功！";
            }
            throw new BizException("请输入聊天消息!");
        }
        if (ParamUtil.isSpaceOnly(msg)) {
            throw new BizException("聊天消息不能为纯空格!");
        }
        if (utf8Length(msg) > 3000) {
            throw new BizException("聊天消息内容超出限制！");
        }
        // 站长可以发送包含敏感词的消息，这里不过滤
        insertChat(-1, msg, 1);
        return "发送聊天消息成功！";
    }

    /** 检查用户是否有聊天权限 */
    private void checkChatPermission(Integer userid) {
        List<Integer> roots = jdbc.queryForList(
                "SELECT chatroot FROM cf2_user WHERE userid = :userid",
                map("userid", userid), Integer.class);
        Integer chatroot = roots.isEmpty() ? null : roots.get(0);
        if (chatroot == null || chatroot != 1) {
            throw new BizException("对不起！你已被站长禁言");
        }
    }

    /** 插入一条聊天消息 */
    private void insertChat(int userid, String message, int isZhanzhang) {
        jdbc.update("INSERT INTO cf2_chat (userid, message, sendtime, is_zhanzhang) "
                        + "VALUES (:userid, :message, :sendtime, :is_zhanzhang)",
                map("userid", userid, "message", message, "sendtime", TimeUtil.now(), "is_zhanzhang", isZhanzhang));
    }

    /** 计算字符串按 UTF-8 编码后的字节长度（等价于老 PHP 的 strlen） */
    private int utf8Length(String text) {
        try {
            return text.getBytes("UTF-8").length;
        } catch (UnsupportedEncodingException e) {
            return text.length();
        }
    }
}
