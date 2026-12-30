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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static com.cf.common.ParamUtil.map;

/**
 * 占卜活动业务：购买占卜球、翻牌抽奖、翻牌记录、购买记录、中奖公告。
 *
 * <p>占卜规则和老项目完全一致（老项目的概率写在前端 JS 调用的
 * Statics/jiekou/zhanbu.php 里，现在挪到后端由服务器决定结果，前端只负责展示）：</p>
 * <ul>
 *   <li>翻牌消耗 1 个占卜球，从 3 张卡牌里选 1 张翻开</li>
 *   <li>抽一次随机数 s ∈ [10, 150]，只有 s == 66 才中奖（概率 1/141）</li>
 *   <li>中奖：选中的卡牌就是目标武器，另外两张是 100~700 CF点（装饰用，不发放）</li>
 *   <li>没中奖：目标武器随机藏在另外两张牌之一，选中的卡牌是 100~700 CF点（真实发放）</li>
 * </ul>
 */
@Service
public class ZhanbuService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    @Autowired
    private UserService userService;

    /** 占卜武器：全名 + 图片外链地址 */
    private static class Weapon {
        final String name;
        final String image;

        Weapon(String name, String image) {
            this.name = name;
            this.image = image;
        }
    }

    /**
     * 占卜奖池里的 7 把武器。
     * key 是老项目图片的文件名（也是前端选择目标武器时传的参数），
     * value 里存武器全名（会写进仓库、翻牌记录、中奖公告）和武器图片的外链地址（腾讯 CDN）。
     * 使用 LinkedHashMap 保持插入顺序，前端按这个顺序展示 7 个武器选项。
     */
    private static final Map<String, Weapon> WEAPONS = new LinkedHashMap<String, Weapon>();

    static {
        WEAPONS.put("huoqilin", new Weapon("AK47-火麒麟", "https://mcdn.gtimg.com/bbcdn/cf/serial/C0390.png"));
        WEAPONS.put("heiwushi", new Weapon("AK47-黑武士", "https://mcdn.gtimg.com/bbcdn/cf/serial/C1019.png"));
        WEAPONS.put("leishen", new Weapon("M4A1-雷神", "https://mcdn.gtimg.com/bbcdn/cf/serial/C0457.png"));
        WEAPONS.put("heilong", new Weapon("M4A1-黑龙", "https://mcdn.gtimg.com/bbcdn/cf/serial/C0456.png"));
        WEAPONS.put("heiqishi", new Weapon("M4A1-黑骑士", "https://mcdn.gtimg.com/bbcdn/cf/serial/C0547.png"));
        WEAPONS.put("huimie", new Weapon("Barrett-毁灭", "https://mcdn.gtimg.com/bbcdn/cf/serial/C0599.png"));
        WEAPONS.put("jiguang", new Weapon("Barrett-极光", "https://mcdn.gtimg.com/bbcdn/cf/serial/C0775.png"));
    }

    /** 按武器全名查图片外链，找不到返回 null（游戏仓库展示用） */
    public static String imageOf(String name) {
        for (Weapon weapon : WEAPONS.values()) {
            if (weapon.name.equals(name)) {
                return weapon.image;
            }
        }
        return null;
    }

    /**
     * 按武器全名查品级，找不到返回 null（游戏仓库决定背景色用）。
     * 需求：占卜翻牌里的所有武器品级都是“英雄”。
     */
    public static String gradeOf(String name) {
        for (Weapon weapon : WEAPONS.values()) {
            if (weapon.name.equals(name)) {
                return WeaponGrade.HERO;
            }
        }
        return null;
    }

    /** 一个占卜球的标价：10QB（100QB 买 11 个是打包优惠，各把武器都一样，不影响价值排序） */
    private static final double BALL_QB = 10;

    /** 翻一次牌中奖概率的分母：s 取 [10, 150] 共 141 个数，只有 s == 66 才中奖 */
    private static final int WIN_ODDS = 141;

    /**
     * 按获取成本折算的 QB 价值（游戏仓库按价值从高到低排序用）；不是占卜武器返回 null。
     * 7 把武器中奖率相同，期望花费都是 141 次 × 10QB = 1410QB。
     */
    public static Double valueOf(String name) {
        for (Weapon weapon : WEAPONS.values()) {
            if (weapon.name.equals(name)) {
                return WIN_ODDS * BALL_QB;
            }
        }
        return null;
    }

    /** 查询某个用户的占卜数据（cf2_zhanbu 表：zhanbuqiu 占卜球 / zhongjiang_count 中奖次数 / fanpai_count 翻牌次数 / cost 消费QB） */
    private Map<String, Object> getZhanbu(Integer userid, boolean forUpdate) {
        String sql = "SELECT * FROM cf2_zhanbu WHERE userid = :userid" + (forUpdate ? " FOR UPDATE" : "");
        List<Map<String, Object>> rows = jdbc.queryForList(sql, map("userid", userid));
        if (rows.isEmpty()) {
            throw new BizException("占卜数据不存在");
        }
        return rows.get(0);
    }

    /** 把 7 把武器整理成前端好用的列表（key、武器全名、图片外链地址、品级） */
    private List<Map<String, Object>> weaponList() {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, Weapon> e : WEAPONS.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("key", e.getKey());
            item.put("name", e.getValue().name);
            item.put("image", e.getValue().image);
            // 占卜翻牌的所有武器固定为“英雄”品级
            item.put("grade", WeaponGrade.HERO);
            list.add(item);
        }
        return list;
    }

    /**
     * 占卜页面初始化数据：我的占卜数据、QB、CF点、仓库统计、活动说明(noticeid=2)、7 把武器。
     */
    public Map<String, Object> index(Integer userid) {
        Map<String, Object> zhanbu = getZhanbu(userid, false);
        Map<String, Object> user = userService.getUser(userid);
        Map<String, Object> depot = userService.getDepot(userid);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("zhanbu", zhanbu);
        result.put("myQb", user.get("qb"));
        result.put("myCfdian", depot.get("cfdian"));
        result.put("depot", depot);
        result.put("notice", userService.getNoticeContent(2));
        result.put("weapons", weaponList());
        return result;
    }

    /**
     * 购买占卜球。
     *
     * <p>两个档位（与老项目一致）：10QB 买 1 个，100QB 买 11 个（多送 1 个）。
     * 扣 QB、累计消费、加占卜球、写购买记录 全部在同一个事务里完成。</p>
     *
     * @param qb 支付档位：10 或 100
     * @return 成功提示语
     */
    @Transactional
    public String buy(Integer userid, String username, Integer qb) {
        if (qb == null || (qb != 10 && qb != 100)) {
            throw new BizException("非法操作");
        }

        // 1. 校验 QB 余额（SELECT ... FOR UPDATE 锁住这一行，防止并发重复消费）
        List<Integer> qbRows = jdbc.queryForList(
                "SELECT qb FROM cf2_user WHERE userid = :userid FOR UPDATE", map("userid", userid), Integer.class);
        int curQb = qbRows.isEmpty() || qbRows.get(0) == null ? 0 : qbRows.get(0);
        if (curQb < qb) {
            throw new BizException("抱歉！你的QB不足！");
        }

        // 2. 确定本次能买到几个占卜球
        int balls = (qb == 10) ? 1 : 11;
        String goumaiText = (qb == 10) ? "消费10QB购买1个占卜球" : "消费100QB购买11个占卜球";

        // 3. 扣 QB
        jdbc.update("UPDATE cf2_user SET qb = qb - :qb WHERE userid = :userid",
                map("qb", qb, "userid", userid));

        // 4. 占卜数据：累计消费 + 占卜球数量增加
        jdbc.update("UPDATE cf2_zhanbu SET cost = cost + :qb, zhanbuqiu = zhanbuqiu + :balls WHERE userid = :userid",
                map("qb", qb, "balls", balls, "userid", userid));

        // 5. 写购买记录（后台可以查到）
        jdbc.update("INSERT INTO cf2_zhanbu_goumai (userid, username, goumai, goumaitime) "
                        + "VALUES (:userid, :username, :goumai, :goumaiTime)",
                map("userid", userid, "username", username, "goumai", goumaiText, "goumaiTime", TimeUtil.now()));

        return "购买成功！获得" + balls + "个占卜球";
    }

    /**
     * 翻牌抽奖（核心玩法，服务器端一次完成全部结算）。
     *
     * <p>老项目里“检查占卜球 → 扣占卜球 → 随机中奖 → 发奖写记录”是前端分 4 个接口依次调用的，
     * 中间任何一个请求失败数据就乱了，而且结果受前端控制。现在合并成一个事务：</p>
     * <ol>
     *   <li>校验并锁定占卜数据，占卜球不足直接报错</li>
     *   <li>扣 1 个占卜球、翻牌次数 +1</li>
     *   <li>服务器随机决定中奖与否、每张牌展示的内容、发放的 CF点奖励</li>
     *   <li>中奖发武器（仓库增加一把同名武器、中奖次数 +1、写中奖公告）</li>
     *   <li>没中奖发 CF点（账户 CF点增加、写普通翻牌记录）</li>
     *   <li>把更新后的数据一并返回，前端直接刷新界面</li>
     * </ol>
     *
     * @param userid    用户 ID
     * @param username  用户名
     * @param weaponKey 玩家选择的占卜目标，例如 "huoqilin"
     * @param card      玩家翻开的卡牌：1、2 或 3
     * @return 翻牌结果（是否中奖、三张牌分别是什么、提示文字、最新数据）
     */
    @Transactional
    public Map<String, Object> fanpai(Integer userid, String username, String weaponKey, Integer card) {
        // 1. 参数校验：目标武器必须是 7 把之一，卡牌必须是 1~3
        if (weaponKey == null || !WEAPONS.containsKey(weaponKey)) {
            throw new BizException("非法操作");
        }
        if (card == null || card < 1 || card > 3) {
            throw new BizException("非法操作");
        }
        String weaponName = WEAPONS.get(weaponKey).name;

        // 2. 锁定并检查占卜球
        Map<String, Object> zhanbu = getZhanbu(userid, true);
        int curBalls = ((Number) zhanbu.get("zhanbuqiu")).intValue();
        if (curBalls <= 0) {
            throw new BizException("占卜球数量不足!");
        }

        int now = TimeUtil.now();

        // 3. 扣除占卜球并累计翻牌次数
        jdbc.update("UPDATE cf2_zhanbu SET zhanbuqiu = zhanbuqiu - 1, fanpai_count = fanpai_count + 1 "
                + "WHERE userid = :userid", map("userid", userid));

        // 4. 随机判定（完全复刻老项目 jiekou/zhanbu.php）：
        //    s 在 10~150 之间均匀随机，只有等于 66 才中奖（1/141）
        //    ss 在 1~2 之间随机，没中奖时用来决定武器藏在另外两张牌的哪一张
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int s = rnd.nextInt(10, 151);   // [10, 150]
        int ss = rnd.nextInt(1, 3);     // [1, 2]
        boolean win = (s == 66);

        // 5. 生成三张卡牌
        List<Map<String, Object>> cards = new ArrayList<Map<String, Object>>();
        int weaponCard;          // 目标武器最终出现在第几张牌
        int reward = 0;          // 没中奖时真实发放的 CF点
        String resultText;       // 警告区提示语
        String tishi;            // 结果区提示语

        if (win) {
            // ---------- 中奖：选中的卡牌就是武器，另外两张是随机的 CF点 装饰牌 ----------
            weaponCard = card;
            for (int i = 1; i <= 3; i++) {
                if (i == card) {
                    cards.add(weaponCard(weaponKey));
                } else {
                    cards.add(cfdianCard(randomCfdian(rnd), false));
                }
            }
            resultText = "恭喜中奖 " + weaponName + "在卡牌" + card;
            tishi = "获得" + weaponName + "   已发往游戏仓库";

            // 中奖次数 +1
            jdbc.update("UPDATE cf2_zhanbu SET zhongjiang_count = zhongjiang_count + 1 WHERE userid = :userid",
                    map("userid", userid));
            // 武器入库：仓库里增加一把同名武器（如“AK47-火麒麟”）
            userService.addDepotItem(userid, weaponName, 1);
            // 写翻牌记录，中奖记录会展示在“中奖公告”里
            jdbc.update("INSERT INTO cf2_zhanbu_fanpai "
                            + "(userid, username, fanpai, fanpaitime, fanpaiobj, fanpaimubiao, is_gonggao) "
                            + "VALUES (:userid, :username, :fanpai, :fanpaiTime, :fanpaiobj, :fanpaimubiao, 1)",
                    map("userid", userid, "username", username, "fanpai", weaponName,
                            "fanpaiTime", now, "fanpaiobj", "卡牌" + card, "fanpaimubiao", weaponName));
        } else {
            // ---------- 没中奖：武器藏在另外两张牌之一，选中的牌是真实发放的 CF点 ----------
            // 武器位置规则（与老项目前端 JS 完全一致）：
            //   选 1 号牌 → 武器在 2 或 3 号（ss=1 在 2 号，ss=2 在 3 号）
            //   选 2 号牌 → 武器在 1 或 3 号（ss=1 在 1 号，ss=2 在 3 号）
            //   选 3 号牌 → 武器在 1 或 2 号（ss=1 在 1 号，ss=2 在 2 号）
            if (card == 1) {
                weaponCard = (ss == 1) ? 2 : 3;
            } else if (card == 2) {
                weaponCard = (ss == 1) ? 1 : 3;
            } else {
                weaponCard = (ss == 1) ? 1 : 2;
            }

            reward = randomCfdian(rnd);                 // 玩家翻开的这张牌 = 真实奖励
            int decoration = randomCfdian(rnd);         // 剩下的那张牌 = 装饰用随机 CF点

            for (int i = 1; i <= 3; i++) {
                if (i == weaponCard) {
                    cards.add(weaponCard(weaponKey));
                } else if (i == card) {
                    cards.add(cfdianCard(reward, true));
                } else {
                    cards.add(cfdianCard(decoration, false));
                }
            }
            resultText = "很遗憾 " + weaponName + "在卡牌" + weaponCard;
            tishi = "获得" + reward + "CF点 请查收";

            // CF点入账
            jdbc.update("UPDATE cf2_user SET cfdian = cfdian + :reward WHERE userid = :userid",
                    map("reward", reward, "userid", userid));
            // 写翻牌记录（不公告）
            jdbc.update("INSERT INTO cf2_zhanbu_fanpai "
                            + "(userid, username, fanpai, fanpaitime, fanpaiobj, fanpaimubiao, is_gonggao) "
                            + "VALUES (:userid, :username, :fanpai, :fanpaiTime, :fanpaiobj, :fanpaimubiao, 0)",
                    map("userid", userid, "username", username, "fanpai", reward + "CF点",
                            "fanpaiTime", now, "fanpaiobj", "卡牌" + card, "fanpaimubiao", weaponName));
        }

        // 6. 组装返回结果，前端按 cards 数组依次翻开三张牌、按 resultText / tishi 显示文字
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("win", win);
        result.put("weaponKey", weaponKey);
        result.put("weaponName", weaponName);
        result.put("weaponGrade", WeaponGrade.HERO);
        result.put("chosenCard", card);
        result.put("weaponCard", weaponCard);
        result.put("resultText", resultText);
        result.put("tishi", tishi);
        result.put("reward", reward);
        result.put("cards", cards);
        // 最新的占卜数据与余额，前端拿到后直接更新统计区和顶部资产
        result.put("zhanbu", getZhanbu(userid, false));
        result.put("myQb", jdbc.queryForObject(
                "SELECT qb FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class));
        result.put("myCfdian", jdbc.queryForObject(
                "SELECT cfdian FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class));
        return result;
    }

    /** 生成一张“武器牌”的数据 */
    private Map<String, Object> weaponCard(String key) {
        Weapon weapon = WEAPONS.get(key);
        Map<String, Object> card = new LinkedHashMap<String, Object>();
        card.put("type", "weapon");
        card.put("key", key);
        card.put("name", weapon.name);
        card.put("image", weapon.image);
        card.put("grade", WeaponGrade.HERO);
        return card;
    }

    /** 生成一张“CF点牌”的数据（没有图片，前端用 CF点 图标 + 面额展示）；highlight=true 表示这是玩家翻开并真实获得的那一张 */
    private Map<String, Object> cfdianCard(int amount, boolean highlight) {
        Map<String, Object> card = new LinkedHashMap<String, Object>();
        card.put("type", "cfdian");
        card.put("amount", amount);
        card.put("highlight", highlight);
        return card;
    }

    /** 随机 CF点金额：100、200 ... 700 中的一个（旧 JS 的 suiji_cfdian 返回 7 张图之一） */
    private int randomCfdian(ThreadLocalRandom rnd) {
        return (1 + rnd.nextInt(7)) * 100;
    }

    /** 我的翻牌记录（分页，按时间倒序） */
    public PageResult records(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_zhanbu_fanpai" + where,
                "SELECT COUNT(*) FROM cf2_zhanbu_fanpai" + where,
                " ORDER BY fanpaitime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 我的占卜球购买记录（分页，按时间倒序） */
    public PageResult buyRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_zhanbu_goumai" + where,
                "SELECT COUNT(*) FROM cf2_zhanbu_goumai" + where,
                " ORDER BY goumaitime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /**
     * 全站中奖公告（cf2_zhanbu_fanpai 里 is_gonggao=1 的记录，按时间倒序）。
     * 关联 cf2_user 取出中奖人头像和最新用户名。
     */
    public List<Map<String, Object>> gonggao() {
        return jdbc.queryForList(
                "SELECT f.id, f.userid, f.username, f.fanpai, f.fanpaitime, f.fanpaiobj, f.fanpaimubiao, "
                        + "f.is_gonggao, u.head "
                        + "FROM cf2_zhanbu_fanpai f LEFT JOIN cf2_user u ON f.userid = u.userid "
                        + "WHERE f.is_gonggao = 1 ORDER BY f.fanpaitime DESC, f.id DESC", map());
    }
}
