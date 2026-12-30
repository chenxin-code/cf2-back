package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.DbHelper;
import com.cf.common.PageResult;
import com.cf.common.TimeUtil;
import com.cf.common.WeaponGrade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static com.cf.common.ParamUtil.map;

/**
 * 刮刮乐活动业务：充值（买刮刮卡送 CF点）、刮卡抽奖、积分兑换武器、各类记录。
 *
 * <p>刮卡抽奖规则完全复刻老项目 Statics/jiekou/{sishen,wuying,...}.php：</p>
 * <ul>
 *   <li>抽三个随机数：s ∈ [111, 2399]、ss ∈ [11, 126]、sss ∈ [1, 4]
 *       （传说幽瞳还多一个 ssss ∈ [1, 4]）</li>
 *   <li>s == 222 → 200 积分；s == 333 或 444 → 100 积分</li>
 *   <li>s 命中该武器的“大奖数字” → 中武器，并按 sss 额外送积分
 *       （1→最高档、2→2分、3→1分、4→0分）</li>
 *   <li>传说幽瞳特殊：命中大奖数字后还要 ssss == 1 才中，否则补偿 10 积分</li>
 *   <li>其它情况按 ss 的小奖表决定得 10 / 5 / 3 / 2 / 1 积分或者“什么也没有”</li>
 * </ul>
 */
@Service
public class GuagualeService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    @Autowired
    private UserService userService;

    /**
     * 一把武器的刮卡规则。
     */
    private static class Rule {
        /** 中文名 */
        final String name;
        /** 命中这些 s 值就进入“中武器”判定 */
        final Set<Integer> hits;
        /** sss == 1 时额外赠送的积分（老项目里叫“大奖积分”） */
        final int bigJifen;
        /** 积分兑换所需积分；0 表示不可兑换（传说幽瞳） */
        final int exchangeCost;
        /** 是否是传说幽瞳（有额外的 1/4 概率判定） */
        final boolean special;
        /** 前端展示用图片（腾讯 CDN 外链，透明底 675×300 横图） */
        final String image;
        /** 品级：传说幽瞳为“传说”，其余都是“英雄” */
        final String grade;

        Rule(String name, Integer[] hitArr, int bigJifen, int exchangeCost, boolean special, String image, String grade) {
            this.name = name;
            this.hits = new HashSet<Integer>(Arrays.asList(hitArr));
            this.bigJifen = bigJifen;
            this.exchangeCost = exchangeCost;
            this.special = special;
            this.image = image;
            this.grade = grade;
        }
    }

    /** 六把可刮武器的规则表，key 是前端传的武器参数 */
    private static final Map<String, Rule> RULES = new LinkedHashMap<String, Rule>();

    static {
        RULES.put("sishen", new Rule("M4A1-死神", new Integer[]{555, 666}, 10, 98, false, "https://mcdn.gtimg.com/bbcdn/cf/serial/C0988.png", WeaponGrade.HERO));
        RULES.put("wuying", new Rule("AK47-无影", new Integer[]{555, 666}, 10, 98, false, "https://mcdn.gtimg.com/bbcdn/cf/serial/C0703.png", WeaponGrade.HERO));
        RULES.put("tianlong", new Rule("AWM-天龙", new Integer[]{555, 666, 777}, 5, 80, false, "https://mcdn.gtimg.com/bbcdn/cf/serial/C0437.png", WeaponGrade.HERO));
        RULES.put("tulong", new Rule("屠龙", new Integer[]{555, 666, 777, 888}, 3, 60, false, "https://mcdn.gtimg.com/bbcdn/cf/serial/C0548.png", WeaponGrade.HERO));
        RULES.put("xiuluo", new Rule("沙鹰-修罗", new Integer[]{555, 666, 777, 888}, 5, 50, false, "https://mcdn.gtimg.com/bbcdn/cf/serial/C0627.png", WeaponGrade.HERO));
        RULES.put("chuanshuoyoutong", new Rule("传说幽瞳", new Integer[]{555, 666}, 10, 0, true, "https://mcdn.gtimg.com/bbcdn/cf/serial/C6480.png", WeaponGrade.LEGEND));
    }

    /** 按武器全名查图片外链，找不到返回 null（游戏仓库展示用） */
    public static String imageOf(String name) {
        for (Rule rule : RULES.values()) {
            if (rule.name.equals(name)) {
                return rule.image;
            }
        }
        return null;
    }

    /**
     * 按武器全名查品级，找不到返回 null（游戏仓库决定背景色用）。
     * 需求：刮刮乐除了“传说幽瞳”是“传说”，其它都是“英雄”。
     */
    public static String gradeOf(String name) {
        for (Rule rule : RULES.values()) {
            if (rule.name.equals(name)) {
                return rule.grade;
            }
        }
        return null;
    }

    /** 一张刮刮卡的标价：10QB（100QB 买 11 张是打包优惠，所有武器都一样，不影响价值排序） */
    private static final double CARD_QB = 10;

    /** 平均刮一张卡能得的积分：按小奖表（ss）和 222/333/444 大额积分逐项求期望约为 0.6 分 */
    private static final double JIFEN_PER_CARD = 0.6;

    /** s 的取值范围 [111, 2399] 共有几个数（算中奖概率用） */
    private static final double S_RANGE = 2399 - 111 + 1;

    /**
     * 按获取成本折算的 QB 价值（游戏仓库按价值从高到低排序用）；不是刮刮乐武器返回 null。
     * 可兑换的按积分兑换价折算：1 积分 ≈ 10QB ÷ 0.6 ≈ 16.67QB；
     * 传说幽瞳不能兑换，按刮中概率折算：s 命中 555/666（2/2289）后还要 ssss == 1（1/4）才中，约 4578 张卡 × 10QB。
     */
    public static Double valueOf(String name) {
        for (Rule rule : RULES.values()) {
            if (!rule.name.equals(name)) {
                continue;
            }
            if (rule.exchangeCost > 0) {
                return rule.exchangeCost * (CARD_QB / JIFEN_PER_CARD);
            }
            // 不可兑换的只能刮中：每张卡中奖概率 = 命中数字个数 / 2289，传说幽瞳再乘 1/4
            double winPerCard = rule.hits.size() / S_RANGE;
            if (rule.special) {
                winPerCard /= 4;
            }
            return CARD_QB / winPerCard;
        }
        return null;
    }

    /** s 命中的大额积分：222 → 200 分 */
    private static final Set<Integer> S_200 = new HashSet<Integer>(Arrays.asList(222));
    /** s 命中的中额积分：333、444 → 100 分 */
    private static final Set<Integer> S_100 = new HashSet<Integer>(Arrays.asList(333, 444));
    /** ss 的小奖表：22 → 10 分 */
    private static final Set<Integer> SS_10 = new HashSet<Integer>(Arrays.asList(22));
    /** ss 的小奖表：33、44 → 5 分 */
    private static final Set<Integer> SS_5 = new HashSet<Integer>(Arrays.asList(33, 44));
    /** ss 的小奖表：92、23、29 → 3 分 */
    private static final Set<Integer> SS_3 = new HashSet<Integer>(Arrays.asList(92, 23, 29));
    /** ss 的小奖表：85、25、36、98、52 → 2 分 */
    private static final Set<Integer> SS_2 = new HashSet<Integer>(Arrays.asList(85, 25, 36, 98, 52));
    /** ss 的小奖表：12、66、72、20、28、77、40、88、99、50 → 1 分 */
    private static final Set<Integer> SS_1 = new HashSet<Integer>(Arrays.asList(12, 66, 72, 20, 28, 77, 40, 88, 99, 50));

    /** 查询某个用户的刮刮乐数据（cf2_guaguale：jifen 积分 / guaguaka 刮刮卡 / guaka_count 刮卡次数 / pay 花费QB） */
    private Map<String, Object> getGuaguale(Integer userid, boolean forUpdate) {
        String sql = "SELECT * FROM cf2_guaguale WHERE userid = :userid" + (forUpdate ? " FOR UPDATE" : "");
        List<Map<String, Object>> rows = jdbc.queryForList(sql, map("userid", userid));
        if (rows.isEmpty()) {
            throw new BizException("刮刮乐数据不存在");
        }
        return rows.get(0);
    }

    /** 把规则表整理成前端展示需要的武器列表 */
    private List<Map<String, Object>> weaponList() {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, Rule> e : RULES.entrySet()) {
            Rule r = e.getValue();
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("key", e.getKey());
            item.put("name", r.name);
            item.put("bigJifen", r.bigJifen);
            item.put("exchangeCost", r.exchangeCost);
            item.put("canExchange", r.exchangeCost > 0);
            item.put("image", r.image);
            item.put("grade", r.grade);
            list.add(item);
        }
        return list;
    }

    /**
     * 刮刮乐页面初始化数据：我的刮刮乐数据、QB、CF点、仓库统计、活动说明(noticeid=3)、武器规则列表。
     */
    public Map<String, Object> index(Integer userid) {
        Map<String, Object> guaguale = getGuaguale(userid, false);
        Map<String, Object> user = userService.getUser(userid);
        Map<String, Object> depot = userService.getDepot(userid);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("guaguale", guaguale);
        result.put("myQb", user.get("qb"));
        result.put("myCfdian", depot.get("cfdian"));
        result.put("depot", depot);
        result.put("notice", userService.getNoticeContent(3));
        result.put("weapons", weaponList());
        return result;
    }

    /**
     * 充值：花 QB 买刮刮卡，同时送等值 CF点。
     *
     * <p>两个档位（与老项目一致）：</p>
     * <ul>
     *   <li>10QB → 1 张刮刮卡 + 1000 CF点</li>
     *   <li>100QB → 11 张刮刮卡 + 10000 CF点</li>
     * </ul>
     *
     * @param qb 支付档位：10 或 100
     * @return 成功提示语
     */
    @Transactional
    public String pay(Integer userid, String username, Integer qb) {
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

        // 2. 根据档位确定奖励内容（文字与老项目数据库记录格式保持一致）
        int cards = (qb == 10) ? 1 : 11;
        int cfdian = (qb == 10) ? 1000 : 10000;
        String chongzhi1 = (qb == 10) ? "花费10QB充值1000CF点" : "花费100QB充值10000CF点";
        String chongzhi2 = (qb == 10) ? "1张" : "11张";

        // 3. 扣 QB
        jdbc.update("UPDATE cf2_user SET qb = qb - :qb WHERE userid = :userid",
                map("qb", qb, "userid", userid));

        // 4. 刮刮乐数据：累计花费 + 刮刮卡数量增加
        jdbc.update("UPDATE cf2_guaguale SET pay = pay + :qb, guaguaka = guaguaka + :cards WHERE userid = :userid",
                map("qb", qb, "cards", cards, "userid", userid));

        // 5. 赠送的 CF点直接进账户
        jdbc.update("UPDATE cf2_user SET cfdian = cfdian + :cfdian WHERE userid = :userid",
                map("cfdian", cfdian, "userid", userid));

        // 6. 写充值记录（后台可查）
        jdbc.update("INSERT INTO cf2_guaguale_chongzhi (userid, username, chongzhi1, chongzhi2, chongzhitime) "
                        + "VALUES (:userid, :username, :chongzhi1, :chongzhi2, :chongzhiTime)",
                map("userid", userid, "username", username, "chongzhi1", chongzhi1,
                        "chongzhi2", chongzhi2, "chongzhiTime", TimeUtil.now()));

        return "充值成功！获得" + cfdian + "CF点，" + cards + "张刮刮卡已到账";
    }

    /**
     * 刮卡抽奖（核心玩法，服务器端一次完成全部结算）。
     *
     * <p>老项目是前端先请求 jiekou/*.php 拿中奖结果，再逐个调用
     * guaguale_guaka_1/2/3 接口扣卡、加分、发武器，既容易数据不一致又可以伪造结果。
     * 现在一个事务完成：校验并锁定数据 → 扣 1 张刮刮卡、次数 +1 → 服务器随机 → 发奖写记录。</p>
     *
     * @param obj 选择要刮的武器 key：sishen / wuying / tianlong / tulong / xiuluo / chuanshuoyoutong
     * @return 刮卡结果（提示语、获得积分、是否中武器、最新数据）
     */
    @Transactional
    public Map<String, Object> guaka(Integer userid, String username, String obj) {
        // 1. 参数校验
        if (obj == null || !RULES.containsKey(obj)) {
            throw new BizException("非法操作");
        }
        Rule rule = RULES.get(obj);

        // 2. 锁定并检查刮刮卡数量
        Map<String, Object> guaguale = getGuaguale(userid, true);
        int curCards = ((Number) guaguale.get("guaguaka")).intValue();
        if (curCards <= 0) {
            throw new BizException("刮刮卡数量不足!");
        }

        // 3. 消耗 1 张刮刮卡，刮卡次数 +1
        jdbc.update("UPDATE cf2_guaguale SET guaguaka = guaguaka - 1, guaka_count = guaka_count + 1 "
                + "WHERE userid = :userid", map("userid", userid));

        // 4. 服务器随机（范围与老项目 PHP 的 rand(min, max) 完全一致，两端都包含）
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int s = rnd.nextInt(111, 2400);     // [111, 2399]
        int ss = rnd.nextInt(11, 127);      // [11, 126]
        int sss = rnd.nextInt(1, 5);        // [1, 4]
        int ssss = rule.special ? rnd.nextInt(1, 5) : 0; // 仅传说幽瞳使用

        // 5. 根据规则表判定本次结果
        int jifen = 0;              // 本次获得的积分
        boolean weaponWin = false;  // 是否中了武器
        boolean gonggao = false;    // 是否写入全站公告
        String resultText;          // 给玩家看的结果文字
        String record;              // 写入 cf2_guaguale_guaka.guaka 的文字

        if (S_200.contains(s)) {
            // 直接中 200 积分
            jifen = 200;
            gonggao = true;
            resultText = "恭喜你获得200积分";
            record = "200积分";
        } else if (S_100.contains(s)) {
            // 直接中 100 积分
            jifen = 100;
            gonggao = true;
            resultText = "恭喜你获得100积分";
            record = "100积分";
        } else if (rule.hits.contains(s)) {
            // 命中该武器的大奖数字
            if (rule.special && ssss != 1) {
                // 传说幽瞳：还有 3/4 的概率不中，改为补偿 10 积分
                jifen = 10;
                resultText = "很遗憾 你与传说幽瞳擦肩而过 补偿你10积分";
                record = "补偿10积分（与传说幽瞳擦肩而过）";
            } else {
                // 真的中了武器：按 sss 决定额外送多少积分
                weaponWin = true;
                gonggao = true;
                int extra;
                if (sss == 1) {
                    extra = rule.bigJifen;
                } else if (sss == 2) {
                    extra = 2;
                } else if (sss == 3) {
                    extra = 1;
                } else {
                    extra = 0;
                }
                jifen = extra;
                if (extra > 0) {
                    resultText = "恭喜你获得" + rule.name + "+" + extra + "积分 其中" + rule.name + "已发往游戏仓库";
                    record = rule.name + "+" + extra + "积分";
                } else {
                    resultText = "恭喜你获得" + rule.name + " 已发往游戏仓库";
                    record = rule.name;
                }
            }
        } else {
            // 小奖判定（只看 ss）
            int small = smallJifen(ss);
            if (small > 0) {
                jifen = small;
                resultText = "恭喜你获得" + small + "积分";
                record = small + "积分";
            } else {
                resultText = "很遗憾 什么也没有";
                record = "无";
            }
        }

        // 6. 积分入账
        if (jifen > 0) {
            jdbc.update("UPDATE cf2_guaguale SET jifen = jifen + :jifen WHERE userid = :userid",
                    map("jifen", jifen, "userid", userid));
        }

        // 7. 中了武器 → 发到游戏仓库
        if (weaponWin) {
            userService.addDepotItem(userid, rule.name, 1);
        }

        // 8. 写刮卡记录（guakaobj 始终记中文名；是否公告见上面的 gonggao 标记）
        int now = TimeUtil.now();
        jdbc.update("INSERT INTO cf2_guaguale_guaka "
                        + "(userid, username, guaka, guakatime, guakaobj, is_gonggao) "
                        + "VALUES (:userid, :username, :guaka, :guakaTime, :guakaobj, :isGonggao)",
                map("userid", userid, "username", username, "guaka", record,
                        "guakaTime", now, "guakaobj", rule.name, "isGonggao", gonggao ? 1 : 0));

        // 9. 组装返回结果
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("resultText", resultText);
        result.put("jifenGained", jifen);
        result.put("weaponWin", weaponWin);
        result.put("weaponKey", obj);
        result.put("weaponName", rule.name);
        result.put("weaponGrade", rule.grade);
        result.put("record", record);
        result.put("guaguale", getGuaguale(userid, false));
        result.put("myQb", jdbc.queryForObject(
                "SELECT qb FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class));
        result.put("myCfdian", jdbc.queryForObject(
                "SELECT cfdian FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class));
        return result;
    }

    /** 小奖表：根据 ss 返回 10 / 5 / 3 / 2 / 1 / 0 积分 */
    private int smallJifen(int ss) {
        if (SS_10.contains(ss)) {
            return 10;
        }
        if (SS_5.contains(ss)) {
            return 5;
        }
        if (SS_3.contains(ss)) {
            return 3;
        }
        if (SS_2.contains(ss)) {
            return 2;
        }
        if (SS_1.contains(ss)) {
            return 1;
        }
        return 0;
    }

    /**
     * 积分兑换武器（M4A1-死神 98 分 / AK47-无影 98 分 / AWM-天龙 80 分 / 屠龙 60 分 / 沙鹰-修罗 50 分）。
     * 传说幽瞳不可兑换。
     *
     * @param key 武器 key
     * @return 成功提示语
     */
    @Transactional
    public String exchange(Integer userid, String username, String key) {
        // 1. 校验武器是否可兑换
        if (key == null || !RULES.containsKey(key)) {
            throw new BizException("非法操作");
        }
        Rule rule = RULES.get(key);
        if (rule.exchangeCost <= 0) {
            throw new BizException("该武器不支持积分兑换");
        }

        // 2. 锁定并检查积分
        Map<String, Object> guaguale = getGuaguale(userid, true);
        int curJifen = ((Number) guaguale.get("jifen")).intValue();
        if (curJifen < rule.exchangeCost) {
            throw new BizException("你的剩余积分不足哦");
        }

        // 3. 扣积分
        jdbc.update("UPDATE cf2_guaguale SET jifen = jifen - :cost WHERE userid = :userid",
                map("cost", rule.exchangeCost, "userid", userid));

        // 4. 武器入库：仓库里增加一把同名武器
        userService.addDepotItem(userid, rule.name, 1);

        // 5. 写兑换记录（后台按兑换文字精确筛选，文字格式要和历史数据一致）
        String duihuanText = "使用" + rule.exchangeCost + "积分兑换了" + rule.name;
        jdbc.update("INSERT INTO cf2_guaguale_duihuan (userid, username, duihuan, duihuantime) "
                        + "VALUES (:userid, :username, :duihuan, :duihuanTime)",
                map("userid", userid, "username", username, "duihuan", duihuanText, "duihuanTime", TimeUtil.now()));

        return "兑换成功！" + rule.name + "已发往游戏仓库";
    }

    /** 我的充值记录（分页） */
    public PageResult chongzhiRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_guaguale_chongzhi" + where,
                "SELECT COUNT(*) FROM cf2_guaguale_chongzhi" + where,
                " ORDER BY chongzhitime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 我的刮卡记录（分页） */
    public PageResult guakaRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_guaguale_guaka" + where,
                "SELECT COUNT(*) FROM cf2_guaguale_guaka" + where,
                " ORDER BY guakatime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 我的兑换记录（分页） */
    public PageResult duihuanRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_guaguale_duihuan" + where,
                "SELECT COUNT(*) FROM cf2_guaguale_duihuan" + where,
                " ORDER BY duihuantime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 全站中奖公告（is_gonggao=1 的刮卡记录，按时间倒序） */
    public List<Map<String, Object>> gonggao() {
        return jdbc.queryForList(
                "SELECT g.id, g.userid, g.username, g.guaka, g.guakatime, g.guakaobj, g.is_gonggao, u.head "
                        + "FROM cf2_guaguale_guaka g LEFT JOIN cf2_user u ON g.userid = u.userid "
                        + "WHERE g.is_gonggao = 1 ORDER BY g.guakatime DESC, g.id DESC", map());
    }
}
