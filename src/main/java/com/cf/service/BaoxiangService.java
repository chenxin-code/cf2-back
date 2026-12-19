package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.DbHelper;
import com.cf.common.PageResult;
import com.cf.common.TimeUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static com.cf.common.ParamUtil.map;

/**
 * 生财宝箱活动业务：买钥匙、开宝箱抽 CF点、购买记录、开箱记录、中奖公告。
 *
 * <p>开箱概率完全复刻老项目 Statics/jiekou/shengcaibaoxiang.php：</p>
 * <ul>
 *   <li>抽三个随机数：s ∈ [1, 666]、ss ∈ [1, 7]、sss ∈ [1, 10]</li>
 *   <li>s == 200 → 超级大奖：ss 为奇数得 66600 CF点，偶数得 88800 CF点（计入中奖并上公告）</li>
 *   <li>s 落在 16 个指定数字之一 → 5000 CF点</li>
 *   <li>s 落在 39 个指定数字之一 → 2000 CF点</li>
 *   <li>其它情况看 sss：1~7 → 1000 CF点，8~9 → 1100 CF点，10 → 1200 CF点</li>
 * </ul>
 */
@Service
public class BaoxiangService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    @Autowired
    private UserService userService;

    /** s 命中这些数字 → 5000 CF点（与老 PHP 代码完全一致） */
    private static final Set<Integer> S_5000 = new HashSet<Integer>(Arrays.asList(
            13, 36, 71, 183, 254, 308, 335, 369, 401, 433, 498, 531, 576, 601, 643, 666));

    /** s 命中这些数字 → 2000 CF点（与老 PHP 代码完全一致） */
    private static final Set<Integer> S_2000 = new HashSet<Integer>(Arrays.asList(
            21, 58, 77, 126, 169, 195, 228, 247, 266, 298, 311, 347, 377, 383, 409, 420, 444, 455,
            477, 490, 512, 546, 588, 598, 604, 611, 619, 625, 629, 633, 637, 641, 646, 650, 654, 658,
            660, 662, 664));

    /** 查询某个用户的宝箱数据（cf2_shengcaibaoxiang：yaoshi 钥匙 / zhongjiang_count 中奖次数 / kaixiang_count 开箱次数 / spend 消费QB / leijihuode_cfdian 累计获得CF点） */
    private Map<String, Object> getBaoxiang(Integer userid, boolean forUpdate) {
        String sql = "SELECT * FROM cf2_shengcaibaoxiang WHERE userid = :userid" + (forUpdate ? " FOR UPDATE" : "");
        List<Map<String, Object>> rows = jdbc.queryForList(sql, map("userid", userid));
        if (rows.isEmpty()) {
            throw new BizException("生财宝箱数据不存在");
        }
        return rows.get(0);
    }

    /**
     * 生财宝箱页面初始化数据：我的宝箱数据、QB、CF点、仓库统计、活动说明(noticeid=4)。
     */
    public Map<String, Object> index(Integer userid) {
        Map<String, Object> baoxiang = getBaoxiang(userid, false);
        Map<String, Object> user = userService.getUser(userid);
        Map<String, Object> depot = userService.getDepot(userid);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("baoxiang", baoxiang);
        result.put("myQb", user.get("qb"));
        result.put("myCfdian", depot.get("cfdian"));
        result.put("depot", depot);
        result.put("notice", userService.getNoticeContent(4));
        return result;
    }

    /**
     * 购买宝箱钥匙。
     *
     * <p>两个档位（与老项目一致）：10QB 买 1 把，100QB 买 11 把（多送 1 把）。</p>
     *
     * @param qb 支付档位：10 或 100
     * @return 成功提示语
     */
    @Transactional
    public String buy(Integer userid, String username, Integer qb) {
        if (qb == null || (qb != 10 && qb != 100)) {
            throw new BizException("非法操作");
        }

        // 1. 锁定并检查 QB 余额
        List<Integer> qbRows = jdbc.queryForList(
                "SELECT qb FROM cf2_user WHERE userid = :userid FOR UPDATE", map("userid", userid), Integer.class);
        int curQb = qbRows.isEmpty() || qbRows.get(0) == null ? 0 : qbRows.get(0);
        if (curQb < qb) {
            throw new BizException("抱歉！你的QB不足！");
        }

        // 2. 根据档位确定钥匙数量与记录文字
        int keys = (qb == 10) ? 1 : 11;
        String goumaiText = (qb == 10) ? "消费10QB购买1把钥匙" : "消费100QB购买11把钥匙";

        // 3. 扣 QB
        jdbc.update("UPDATE cf2_user SET qb = qb - :qb WHERE userid = :userid",
                map("qb", qb, "userid", userid));

        // 4. 宝箱数据：累计消费 + 钥匙数量增加
        jdbc.update("UPDATE cf2_shengcaibaoxiang SET spend = spend + :qb, yaoshi = yaoshi + :keys "
                + "WHERE userid = :userid", map("qb", qb, "keys", keys, "userid", userid));

        // 5. 写购买记录（后台可查）
        jdbc.update("INSERT INTO cf2_shengcaibaoxiang_goumai (userid, username, goumai, goumaitime) "
                        + "VALUES (:userid, :username, :goumai, :goumaiTime)",
                map("userid", userid, "username", username, "goumai", goumaiText, "goumaiTime", TimeUtil.now()));

        return "购买成功！获得" + keys + "把钥匙";
    }

    /**
     * 开启生财宝箱（服务器端一次完成全部结算）。
     *
     * <p>老项目是前端请求 jiekou/shengcaibaoxiang.php 拿结果，再调用
     * kaiqishengcaibaoxiang_1/2/3/4 接口扣钥匙、发 CF点、写记录。
     * 现在一个事务完成：校验并锁定数据 → 扣 1 把钥匙、开箱次数 +1 → 服务器随机 →
     * 发放 CF点、累计获得、写开箱记录。</p>
     *
     * @return 开箱结果（提示语、获得 CF点、是否超级大奖、最新数据）
     */
    @Transactional
    public Map<String, Object> open(Integer userid, String username) {
        // 1. 锁定并检查钥匙数量
        Map<String, Object> baoxiang = getBaoxiang(userid, true);
        int curKeys = ((Number) baoxiang.get("yaoshi")).intValue();
        if (curKeys < 1) {
            throw new BizException("钥匙数量不足！");
        }

        // 2. 消耗 1 把钥匙，开箱次数 +1
        jdbc.update("UPDATE cf2_shengcaibaoxiang SET yaoshi = yaoshi - 1, kaixiang_count = kaixiang_count + 1 "
                + "WHERE userid = :userid", map("userid", userid));

        // 3. 服务器随机（范围与老项目 PHP 的 rand(min, max) 完全一致，两端都包含）
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int s = rnd.nextInt(1, 667);    // [1, 666]
        int ss = rnd.nextInt(1, 8);     // [1, 7]
        int sss = rnd.nextInt(1, 11);   // [1, 10]

        // 4. 判定获得的 CF点
        int cfdian;
        boolean jackpot; // 是否超级大奖（88800 / 66600）
        if (s == 200) {
            jackpot = true;
            cfdian = (ss == 1 || ss == 3 || ss == 5 || ss == 7) ? 66600 : 88800;
        } else if (S_5000.contains(s)) {
            jackpot = false;
            cfdian = 5000;
        } else if (S_2000.contains(s)) {
            jackpot = false;
            cfdian = 2000;
        } else if (sss <= 7) {
            jackpot = false;
            cfdian = 1000;
        } else if (sss <= 9) {
            jackpot = false;
            cfdian = 1100;
        } else {
            jackpot = false;
            cfdian = 1200;
        }

        // 5. 超级大奖：中奖次数 +1
        if (jackpot) {
            jdbc.update("UPDATE cf2_shengcaibaoxiang SET zhongjiang_count = zhongjiang_count + 1 "
                    + "WHERE userid = :userid", map("userid", userid));
        }

        // 6. 累计获得 CF点 + CF点进仓库
        jdbc.update("UPDATE cf2_shengcaibaoxiang SET leijihuode_cfdian = leijihuode_cfdian + :cfdian "
                + "WHERE userid = :userid", map("cfdian", cfdian, "userid", userid));
        jdbc.update("UPDATE cf2_depot SET cfdian = cfdian + :cfdian WHERE userid = :userid",
                map("cfdian", cfdian, "userid", userid));

        // 7. 写开箱记录：超级大奖写入公告（is_gonggao=1），其它不公告
        int now = TimeUtil.now();
        jdbc.update("INSERT INTO cf2_shengcaibaoxiang_kaixiang "
                        + "(userid, username, kaixiang, kaixiangtime, is_gonggao) "
                        + "VALUES (:userid, :username, :kaixiang, :kaixiangTime, :isGonggao)",
                map("userid", userid, "username", username, "kaixiang", cfdian + "CF点",
                        "kaixiangTime", now, "isGonggao", jackpot ? 1 : 0));

        // 8. 组装返回结果
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("resultText", "获得" + cfdian + "CF点");
        result.put("cfdian", cfdian);
        result.put("jackpot", jackpot);
        result.put("baoxiang", getBaoxiang(userid, false));
        result.put("myQb", jdbc.queryForObject(
                "SELECT qb FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class));
        result.put("myCfdian", jdbc.queryForObject(
                "SELECT cfdian FROM cf2_depot WHERE userid = :userid", map("userid", userid), Integer.class));
        return result;
    }

    /** 我的钥匙购买记录（分页） */
    public PageResult goumaiRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_shengcaibaoxiang_goumai" + where,
                "SELECT COUNT(*) FROM cf2_shengcaibaoxiang_goumai" + where,
                " ORDER BY goumaitime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 我的开箱记录（分页） */
    public PageResult kaixiangRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_shengcaibaoxiang_kaixiang" + where,
                "SELECT COUNT(*) FROM cf2_shengcaibaoxiang_kaixiang" + where,
                " ORDER BY kaixiangtime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 全站中奖公告（is_gonggao=1 的开箱记录，按时间倒序） */
    public List<Map<String, Object>> gonggao() {
        return jdbc.queryForList(
                "SELECT k.id, k.userid, k.username, k.kaixiang, k.kaixiangtime, k.is_gonggao, u.head "
                        + "FROM cf2_shengcaibaoxiang_kaixiang k LEFT JOIN cf2_user u ON k.userid = u.userid "
                        + "WHERE k.is_gonggao = 1 ORDER BY k.kaixiangtime DESC, k.id DESC", map());
    }
}
