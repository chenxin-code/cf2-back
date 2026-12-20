package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.ParamUtil;
import com.cf.common.TimeUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * CDKEY 业务：后台生成 CDKEY、前台凭 CDKEY 兑换 QB。
 *
 * <p>规则：</p>
 * <ol>
 *   <li>面额只能选 100~1000QB（100 的整数倍）</li>
 *   <li>生成后自动以“站长”身份把 CDKEY 发到聊天室（调用 ChatService.sendAdminMessage）</li>
 *   <li>兑换时要校验图形验证码；一枚 CDKEY 只能兑换一次（先到先得）</li>
 *   <li>兑换成功后 QB 立即到账，并自动以“站长”身份在聊天室通知兑换结果</li>
 * </ol>
 *
 * <p>数据都存在 cf2_cdkey 表里：生成时插入一行（userid / redeemtime 为 NULL），
 * 兑换时把 userid / username / redeemtime 填上。“生成记录”看整张表，“兑换记录”只看 userid 不为空的行。</p>
 */
@Service
public class CdkeyService {

    /** 生成 CDKEY 用的字符表：去掉了容易看混的 0、O、1、I、L，共 31 个字符 */
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    /** 可选面额：100 ~ 1000 QB，100 的整数倍 */
    private static final List<Integer> QB_OPTIONS = Arrays.asList(100, 200, 300, 400, 500, 600, 700, 800, 900, 1000);

    /** 安全随机数生成器：CDKEY 不能被人猜出来，所以不能用普通的 Random */
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private AuthService authService;

    @Autowired
    private ChatService chatService;

    /**
     * 后台生成一枚 CDKEY，并自动以站长身份发到聊天室。
     *
     * @param qb 面额（必须是 100~1000 的整百数）
     * @return { id, cdkey, qb, generatetime }
     */
    @Transactional
    public Map<String, Object> generate(Integer qb) {
        if (qb == null || !QB_OPTIONS.contains(qb)) {
            throw new BizException("面额只能选择100~1000QB（100的整数倍）!");
        }
        int now = TimeUtil.now();
        String cdkey = null;
        int id = 0;
        // CDKEY 有唯一索引；万一随机撞上已存在的（概率极低），就换一个重试
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = randomKey();
            KeyHolder keyHolder = new GeneratedKeyHolder();
            MapSqlParameterSource insertParams = new MapSqlParameterSource()
                    .addValue("cdkey", candidate)
                    .addValue("qb", qb)
                    .addValue("generatetime", now);
            try {
                jdbc.update("INSERT INTO cf2_cdkey (cdkey, qb, generatetime) VALUES (:cdkey, :qb, :generatetime)",
                        insertParams, keyHolder, new String[]{"id"});
                cdkey = candidate;
                id = keyHolder.getKey().intValue();
                break;
            } catch (DuplicateKeyException e) {
                // 撞车了，继续下一轮生成
            }
        }
        if (cdkey == null) {
            throw new BizException("生成CDKEY失败，请重试!");
        }

        // 以站长身份发到聊天室（和生成记录在同一个事务里：聊天消息发不出去，生成也回滚）
        chatService.sendAdminMessage("【CDKEY福利】站长发放 " + qb + "QB CDKEY 一枚：" + cdkey
                + "，先到先得，手慢无！请到「CDKEY兑换」页面兑换。");

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("id", id);
        result.put("cdkey", cdkey);
        result.put("qb", qb);
        result.put("generatetime", now);
        return result;
    }

    /**
     * 前台用户凭 CDKEY 兑换 QB。
     *
     * @param userid    当前登录用户 ID（从 Session 里取）
     * @param username  当前登录用户名（从 Session 里取）
     * @param cdkeyInput 用户输入的 CDKEY（大小写、有没有横线都行）
     * @param yzm       用户输入的图形验证码
     * @return { cdkey, qb, myQb, leijiQb, redeemtime }
     */
    @Transactional
    public Map<String, Object> redeem(Integer userid, String username, String cdkeyInput, String yzm,
                                      HttpSession session) {
        // 1. 非空校验
        if (ParamUtil.isEmpty(cdkeyInput)) {
            throw new BizException("请输入CDKEY!");
        }
        if (ParamUtil.isEmpty(yzm)) {
            throw new BizException("请输入验证码!");
        }
        // 2. 校验验证码（一次性：不管对错都会作废，防止拿同一张验证码暴力试 CDKEY）
        authService.checkCaptcha(session, yzm, "验证码错误!");
        // 3. 把输入统一成标准格式（大写 + 每 4 位一个横线），格式不对直接提示
        String cdkey = normalizeKey(cdkeyInput);
        if (cdkey == null) {
            throw new BizException("CDKEY格式不正确!");
        }
        // 4. 查出这条 CDKEY 并锁住（FOR UPDATE）：如果两个人同时兑换同一枚，
        //    后到的事务会等前一个提交后再往下走，从而读到“已兑换”，保证只能兑换一次
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, cdkey, qb, userid FROM cf2_cdkey WHERE cdkey = :cdkey FOR UPDATE",
                map("cdkey", cdkey));
        if (rows.isEmpty()) {
            throw new BizException("CDKEY不存在，请检查是否输入正确!");
        }
        Map<String, Object> row = rows.get(0);
        if (row.get("userid") != null) {
            throw new BizException("手慢了！这枚CDKEY已经被兑换过了!");
        }
        int id = ParamUtil.toInt(row.get("id"));
        int qb = ParamUtil.toInt(row.get("qb"));
        int now = TimeUtil.now();

        // 5. 标记为已兑换（WHERE 里再带一次 userid IS NULL 双重保险；受影响行数不是 1 说明被别人抢先了）
        int updated = jdbc.update(
                "UPDATE cf2_cdkey SET userid = :userid, username = :username, redeemtime = :redeemtime "
                        + "WHERE id = :id AND userid IS NULL",
                map("userid", userid, "username", username, "redeemtime", now, "id", id));
        if (updated != 1) {
            throw new BizException("手慢了！这枚CDKEY已经被兑换过了!");
        }

        // 6. 给用户加 QB，同时计入“累计获得QB”
        jdbc.update("UPDATE cf2_user SET qb = qb + :qb, leijihuode_qb = leijihuode_qb + :qb WHERE userid = :userid",
                map("qb", qb, "userid", userid));
        Integer myQb = jdbc.queryForObject("SELECT qb FROM cf2_user WHERE userid = :userid",
                map("userid", userid), Integer.class);
        Integer leijiQb = jdbc.queryForObject("SELECT leijihuode_qb FROM cf2_user WHERE userid = :userid",
                map("userid", userid), Integer.class);

        // 7. 以站长身份在聊天室通知兑换结果（同样在本事务里：通知失败则兑换整体回滚）
        chatService.sendAdminMessage("【CDKEY兑换】玩家「" + username + "」成功兑换 " + qb + "QB CDKEY，QB已到账！");

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("cdkey", cdkey);
        result.put("qb", qb);
        result.put("myQb", myQb == null ? 0 : myQb);
        result.put("leijiQb", leijiQb == null ? 0 : leijiQb);
        result.put("redeemtime", now);
        return result;
    }

    /** 随机生成一枚标准格式的 CDKEY：XXXX-XXXX-XXXX-XXXX（16 位随机字符 + 3 个横线） */
    private String randomKey() {
        StringBuilder sb = new StringBuilder(19);
        for (int i = 0; i < 16; i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append('-');
            }
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    /**
     * 把用户输入的 CDKEY 整理成标准格式（去空格、去横线、转大写，再每 4 位加横线）。
     * 整理后不是 16 位合法字符就返回 null，表示“格式不正确”。
     */
    private String normalizeKey(String input) {
        if (input == null) {
            return null;
        }
        String raw = input.trim().toUpperCase().replace(" ", "").replace("-", "");
        if (raw.length() != 16) {
            return null;
        }
        for (int i = 0; i < raw.length(); i++) {
            if (ALPHABET.indexOf(raw.charAt(i)) < 0) {
                return null;
            }
        }
        return raw.substring(0, 4) + "-" + raw.substring(4, 8) + "-" + raw.substring(8, 12) + "-" + raw.substring(12);
    }
}
