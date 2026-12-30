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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static com.cf.common.ParamUtil.map;

/**
 * 轮回抽奖活动业务：买钥匙、自选武器、抽奖、开启新一轮、购买记录、中奖记录、中奖公告。
 *
 * <p>玩法照搬 build-react 的 /demo/cf-samsara 演示页，现在改成服务端抽奖并持久化每个用户的数据：</p>
 * <ul>
 *   <li>5×5 棋盘外圈 16 格奖池，抽中即出池（不重复），16 格抽完可开启新一轮</li>
 *   <li>最后两格是自选格（王者武器 / 传说武器），开抽前必须先选好；权重挂在格子上，选哪把都不改概率</li>
 *   <li>每抽消耗钥匙参考端游「通行证轮回」的档位递增：2、2、4、6、12、18、26、42、68、88、112、158、198、266、326、400 把（全清共 1728 把）</li>
 *   <li>钥匙只能花 QB 购买：10QB 买 1 把，100QB 买 11 把（多送 1 把）</li>
 *   <li>抽中的武器存入游戏仓库（cf2_depot），抽中的 CF点 直接充入账户余额（cf2_user.cfdian）</li>
 *   <li>抽中两个自选格（王者武器 / 传说武器）时写入全站中奖公告（is_gonggao=1）</li>
 * </ul>
 */
@Service
public class LunhuiService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    @Autowired
    private UserService userService;

    /** 奖池总格数 */
    private static final int TOTAL = 16;

    /** 每抽消耗的钥匙数量（前 15 抽是端游「通行证轮回」第七赛季的真实档位，共 1328 把；第 16 抽按最后一档约 +22.6% 的涨幅续到 400） */
    private static final int[] COST_LADDER = {2, 2, 4, 6, 12, 18, 26, 42, 68, 88, 112, 158, 198, 266, 326, 400};

    /** 16 个格子按顺时针编号，中央 3×3 留给抽奖区，所以环序不能按行优先排；下标 14、15 是自选格 */
    private static final int[][] RING = {
            {0, 0}, {0, 1}, {0, 2}, {0, 3}, {0, 4},
            {1, 4}, {2, 4}, {3, 4},
            {4, 4}, {4, 3}, {4, 2}, {4, 1}, {4, 0},
            {3, 0}, {2, 0}, {1, 0}
    };

    /** 武器图片外链（腾讯 CDN）：https://.../serial/<武器ID>.png */
    private static final String SERIAL_CDN = "https://mcdn.gtimg.com/bbcdn/cf/serial/";
    /** 旧版点券类奖品的图片外链（腾讯 CDN），只在仓库里已有的 属性变更券 / 交易专用钥匙 展示时还用到 */
    private static final String ACT_CDN = "https://game.gtimg.cn/images/actdaoju/cp/a20261113sylyqmcf/";

    /** 自选格里的一个候选奖品 */
    private static class Option {
        final String id;
        final String name;
        final String image;

        Option(String id, String name) {
            this.id = id;
            this.name = name;
            this.image = SERIAL_CDN + id + ".png";
        }
    }

    /** 自选格分组：name 组名，grade 这一组武器的品级，weight 这一格的概率权重（挂在格子上，不随选择变化） */
    private static class TopGroup {
        final String name;
        final String grade;
        final double weight;
        final List<Option> options;

        TopGroup(String name, String grade, double weight, Option... options) {
            this.name = name;
            this.grade = grade;
            this.weight = weight;
            this.options = Arrays.asList(options);
        }
    }

    /** 普通奖池里的一个奖品：name 展示名；武器用 depotItem/depotCount 存仓库，CF点用 cfdian 直充账户 */
    private static class Prize {
        final String id;
        final String name;
        final String depotItem;
        final int depotCount;
        final double weight;
        final String image;
        final int cfdian;
        /** 武器品级；CF点奖品为 null（不是武器，前端不展示品级） */
        final String grade;

        Prize(String id, String name, String depotItem, int depotCount, double weight, String image, int cfdian, String grade) {
            this.id = id;
            this.name = name;
            this.depotItem = depotItem;
            this.depotCount = depotCount;
            this.weight = weight;
            this.image = image;
            this.cfdian = cfdian;
            this.grade = grade;
        }
    }

    /** 一把武器奖品：ID、全名、品级、权重（图片按 ID 拼外链，抽中入库存 1 把） */
    private static Prize weapon(String id, String name, String grade, double weight) {
        return new Prize(id, name, name, 1, weight, SERIAL_CDN + id + ".png", 0, grade);
    }

    /** 一个 CF点奖品：金额、权重（抽中直接充入账户余额，没有图片，前端用 CF点 图标展示） */
    private static Prize cfdian(int amount, double weight) {
        return new Prize("cfdian" + amount, amount + " CF点", null, 0, weight, "", amount, null);
    }

    /** 外圈前 14 格固定奖品，weight 是相对权重（抽时按剩余奖品重新归一） */
    private static final List<Prize> PRIZE_SEED = Arrays.asList(
            cfdian(2000, 600),
            cfdian(4000, 300),
            cfdian(6000, 200),
            cfdian(8000, 150),
            cfdian(10000, 120),
            cfdian(12000, 100),
            // 需求：轮回抽奖里的毛瑟-天秤座和 M240B-苍雷品级是“普通”
            weapon("C0939", "毛瑟-天秤座", WeaponGrade.NORMAL, 30),
            weapon("C0881", "M240B-苍雷", WeaponGrade.NORMAL, 30),
            // 其余固定奖池武器都是“英雄”
            weapon("C1188", "沙鹰-天神", WeaponGrade.HERO, 10),
            weapon("C0548", "屠龙", WeaponGrade.HERO, 8),
            weapon("C1283", "AN94-超新星", WeaponGrade.HERO, 6),
            weapon("C2093", "AWM-裁决", WeaponGrade.HERO, 4),
            weapon("C9482", "Scar Light-白虎", WeaponGrade.HERO, 2),
            weapon("C3351", "M200-幻神", WeaponGrade.HERO, 1.5)
    );

    /** 两个自选格各自一组候选，互不重叠；下标和 RING 末尾两格一一对应 */
    private static final TopGroup[] TOP_GROUPS = {
            // 需求：王者武器自选里的武器品级都是“王者”
            new TopGroup("王者武器", WeaponGrade.KING, 2,
                    new Option("C0748", "王者之心"), new Option("C1446", "王者之翼"),
                    new Option("C0886", "王者之魄"), new Option("C5291", "王者之势"),
                    new Option("C1050", "王者之怒"), new Option("C9976", "王者之决")),
            // 需求：传说武器自选里的武器品级都是“传说”
            new TopGroup("传说武器", WeaponGrade.LEGEND, 1,
                    new Option("C6481", "传说灵眸"), new Option("W9024", "传说圣耀"),
                    new Option("C8506", "传说圣灵"), new Option("C5469", "传说浩劫"),
                    new Option("W9026", "传说炽阳"), new Option("C9289", "传说暗裔"))
    };

    /** 服务端计算用的一格数据（普通格直接从奖品复制，自选格叠加当前选中的武器） */
    private static class Cell {
        String id;
        int row;
        int col;
        String name;
        String image;
        double weight;
        boolean selectable;
        int slot;
        String groupName;
        String pickId;
        List<Option> options;
        String depotItem;
        int depotCount;
        int cfdian;
        /** 品级：固定奖品格子取奖品品级，自选格取该组品级，CF点格为 null */
        String grade;
    }

    /** 按奖品名称查仓库展示用图片外链，找不到返回 null（游戏仓库展示用） */
    public static String imageOf(String name) {
        // 旧版点券类奖品已从奖池下架，仓库里已有的仍按原来的外链展示
        if ("属性变更券".equals(name)) {
            return ACT_CDN + "polc19.png";
        }
        if ("交易专用钥匙".equals(name)) {
            return ACT_CDN + "polc16.png";
        }
        for (Prize prize : PRIZE_SEED) {
            if (prize.depotItem != null && prize.depotItem.equals(name)) {
                return prize.image;
            }
        }
        for (TopGroup group : TOP_GROUPS) {
            for (Option option : group.options) {
                if (option.name.equals(name)) {
                    return option.image;
                }
            }
        }
        return null;
    }

    /**
     * 按奖品名称查品级，找不到返回 null（游戏仓库决定背景色用）。
     * 需求：毛瑟-天秤座、M240B-苍雷为“普通”，王者自选组为“王者”，传说自选组为“传说”，其余固定奖池武器为“英雄”。
     */
    public static String gradeOf(String name) {
        for (Prize prize : PRIZE_SEED) {
            if (prize.depotItem != null && prize.depotItem.equals(name)) {
                return prize.grade;
            }
        }
        for (TopGroup group : TOP_GROUPS) {
            for (Option option : group.options) {
                if (option.name.equals(name)) {
                    return group.grade;
                }
            }
        }
        return null;
    }

    /** 一把钥匙的标价：10QB（100QB 买 11 把是打包优惠，对所有轮回奖品都一样，不影响价值排序） */
    private static final double KEY_QB = 10;

    /**
     * 每个奖品“抽中它时平均已经花掉的钥匙数”，下标和 16 个格子一一对应
     * （前 14 个是 PRIZE_SEED 固定奖品，最后 2 个是王者 / 传说自选格）。
     * 奖池权重或钥匙阶梯改了会自动重算，不用手工改数。
     */
    private static final double[] EXPECTED_KEYS = computeExpectedKeys();

    /**
     * 精确计算每个奖品“抽中它时平均已经花掉的钥匙数”。
     *
     * <p>做法：把 16 个奖品“哪些还没抽中”的 2^16 = 65536 种组合全部枚举一遍，
     * 记下每种组合出现的概率（每次按剩余奖品的权重占比随机抽走一个）；
     * 某一抽时某奖品还在池里，它就要为这一抽的钥匙买单，
     * 把“出现概率 × 这一抽的钥匙数”按抽次累加起来，就是抽到它的平均钥匙数。</p>
     */
    private static double[] computeExpectedKeys() {
        List<Double> weights = new ArrayList<Double>();
        for (Prize prize : PRIZE_SEED) {
            weights.add(prize.weight);
        }
        for (TopGroup group : TOP_GROUPS) {
            weights.add(group.weight);
        }
        int n = weights.size();
        int size = 1 << n;
        double[] prob = new double[size];
        prob[size - 1] = 1; // 开局 16 个奖品全在池里
        double[] expected = new double[n];
        // 按池里剩余奖品数从多到少推进：每次只会从“剩 remain 个”转到“剩 remain - 1 个”
        for (int remain = n; remain >= 1; remain--) {
            int drawIndex = n - remain; // 已经抽了几次 = 这一抽的下标（从 0 开始）
            for (int mask = 0; mask < size; mask++) {
                if (prob[mask] == 0 || Integer.bitCount(mask) != remain) {
                    continue;
                }
                double totalWeight = 0;
                for (int i = 0; i < n; i++) {
                    if ((mask & (1 << i)) != 0) {
                        // 这一抽时还在池里的奖品，都要为这一抽的钥匙数买单
                        expected[i] += prob[mask] * COST_LADDER[drawIndex];
                        totalWeight += weights.get(i);
                    }
                }
                // 按权重占比抽走一个奖品，概率转移到下一抽的状态
                for (int i = 0; i < n; i++) {
                    if ((mask & (1 << i)) != 0) {
                        prob[mask ^ (1 << i)] += prob[mask] * weights.get(i) / totalWeight;
                    }
                }
            }
        }
        return expected;
    }

    /**
     * 按获取成本折算的 QB 价值（游戏仓库按价值从高到低排序用）；不在轮回奖池里返回 null。
     * 抽中它平均要花的钥匙数 × 10QB/把；自选格里选哪把武器概率都一样，所以同组候选价值相同。
     */
    public static Double valueOf(String name) {
        for (int i = 0; i < PRIZE_SEED.size(); i++) {
            Prize prize = PRIZE_SEED.get(i);
            if (prize.depotItem != null && prize.depotItem.equals(name)) {
                return round2(EXPECTED_KEYS[i] * KEY_QB);
            }
        }
        for (int g = 0; g < TOP_GROUPS.length; g++) {
            for (Option option : TOP_GROUPS[g].options) {
                if (option.name.equals(name)) {
                    return round2(EXPECTED_KEYS[PRIZE_SEED.size() + g] * KEY_QB);
                }
            }
        }
        return null;
    }

    /** 保留两位小数：权重相同的奖品（如王者自选格和 Scar Light-白虎）算出来可能有 1e-12 的浮点误差，取整后严格相等 */
    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }

    /** 查询某个用户的轮回抽奖数据（cf2_lunhui 表） */
    private Map<String, Object> getLunhui(Integer userid, boolean forUpdate) {
        String sql = "SELECT * FROM cf2_lunhui WHERE userid = :userid" + (forUpdate ? " FOR UPDATE" : "");
        List<Map<String, Object>> rows = jdbc.queryForList(sql, map("userid", userid));
        if (rows.isEmpty()) {
            throw new BizException("轮回抽奖数据不存在");
        }
        return rows.get(0);
    }

    /** 本轮已抽中的格子 ID 集合（数据库里是英文逗号分隔的字符串，空串表示一格都没抽） */
    private Set<String> parseDrawn(String csv) {
        Set<String> set = new LinkedHashSet<String>();
        if (csv != null && !csv.trim().isEmpty()) {
            for (String id : csv.split(",")) {
                if (!id.trim().isEmpty()) {
                    set.add(id.trim());
                }
            }
        }
        return set;
    }

    /** 在自选格分组里按奖品 ID 找候选，找不到返回 null */
    private Option findOption(TopGroup group, String pickId) {
        if (pickId == null || pickId.isEmpty()) {
            return null;
        }
        for (Option option : group.options) {
            if (option.id.equals(pickId)) {
                return option;
            }
        }
        return null;
    }

    /** 按环序拼出 16 个格子：前 14 格是固定奖品，最后两格是自选格（选了武器就把名字图片换成武器） */
    private List<Cell> buildCells(String pick1, String pick2) {
        List<Cell> cells = new ArrayList<Cell>();
        for (int i = 0; i < RING.length; i++) {
            Cell cell = new Cell();
            cell.row = RING[i][0];
            cell.col = RING[i][1];
            if (i >= PRIZE_SEED.size()) {
                int g = i - PRIZE_SEED.size();
                TopGroup group = TOP_GROUPS[g];
                cell.id = "top" + (g + 1);
                cell.weight = group.weight;
                cell.selectable = true;
                cell.slot = g + 1;
                cell.groupName = group.name;
                cell.grade = group.grade;
                cell.options = group.options;
                Option chosen = findOption(group, g == 0 ? pick1 : pick2);
                if (chosen != null) {
                    cell.pickId = chosen.id;
                    cell.name = chosen.name;
                    cell.image = chosen.image;
                    cell.depotItem = chosen.name;
                    cell.depotCount = 1;
                } else {
                    cell.name = group.name;
                }
            } else {
                Prize prize = PRIZE_SEED.get(i);
                cell.id = prize.id;
                cell.name = prize.name;
                cell.image = prize.image;
                cell.weight = prize.weight;
                cell.depotItem = prize.depotItem;
                cell.depotCount = prize.depotCount;
                cell.cfdian = prize.cfdian;
                cell.grade = prize.grade;
            }
            cells.add(cell);
        }
        return cells;
    }

    /** 权重转成 JSON 值：整数权重输出 300，小数权重输出 1.5（避免前端显示成 300.0） */
    private Number weightValue(double weight) {
        return weight == Math.rint(weight) ? (Number) Integer.valueOf((int) weight) : (Number) Double.valueOf(weight);
    }

    /** 把服务端格子整理成前端要的 JSON 结构 */
    private Map<String, Object> cellVo(Cell cell, boolean drawn) {
        Map<String, Object> vo = new LinkedHashMap<String, Object>();
        vo.put("id", cell.id);
        vo.put("row", cell.row);
        vo.put("col", cell.col);
        vo.put("name", cell.name);
        vo.put("image", cell.image == null ? "" : cell.image);
        vo.put("cfdian", cell.cfdian);
        // 品级：CF点奖品没有品级，返回空串让前端不展示品级标签
        vo.put("grade", cell.grade == null ? "" : cell.grade);
        vo.put("weight", weightValue(cell.weight));
        vo.put("selectable", cell.selectable);
        vo.put("slot", cell.slot);
        vo.put("groupName", cell.selectable ? cell.groupName : "");
        vo.put("pickId", cell.pickId == null ? "" : cell.pickId);
        vo.put("drawn", drawn);

        List<Map<String, Object>> options = new ArrayList<Map<String, Object>>();
        if (cell.selectable) {
            for (Option option : cell.options) {
                Map<String, Object> opt = new LinkedHashMap<String, Object>();
                opt.put("id", option.id);
                opt.put("name", option.name);
                opt.put("image", option.image);
                // 自选格里的候选武器统一使用该组的品级（王者组=王者，传说组=传说）
                opt.put("grade", cell.grade == null ? "" : cell.grade);
                options.add(opt);
            }
        }
        vo.put("options", options);
        return vo;
    }

    /**
     * 组装页面/操作后的统一数据包：16 个格子、钥匙、累计消费、本轮已抽次数、消耗档位、QB、CF点。
     * 前端拿到后直接整体替换状态即可。
     */
    private Map<String, Object> buildView(Integer userid, Map<String, Object> lunhui) {
        String pick1 = lunhui.get("pick1") == null ? "" : String.valueOf(lunhui.get("pick1"));
        String pick2 = lunhui.get("pick2") == null ? "" : String.valueOf(lunhui.get("pick2"));
        Set<String> drawnSet = parseDrawn(lunhui.get("drawn") == null ? "" : String.valueOf(lunhui.get("drawn")));
        int drawCount = ((Number) lunhui.get("draw_count")).intValue();

        List<Map<String, Object>> cells = new ArrayList<Map<String, Object>>();
        for (Cell cell : buildCells(pick1, pick2)) {
            cells.add(cellVo(cell, drawnSet.contains(cell.id)));
        }

        Map<String, Object> user = jdbc.queryForList(
                "SELECT qb, cfdian FROM cf2_user WHERE userid = :userid", map("userid", userid)).get(0);

        List<Integer> ladder = new ArrayList<Integer>();
        for (int cost : COST_LADDER) {
            ladder.add(cost);
        }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("cells", cells);
        result.put("yaoshi", lunhui.get("yaoshi"));
        result.put("spend", lunhui.get("spend"));
        result.put("drawCount", drawCount);
        result.put("total", TOTAL);
        result.put("costLadder", ladder);
        result.put("myQb", user.get("qb"));
        result.put("myCfdian", user.get("cfdian"));
        return result;
    }

    /** 轮回抽奖页面初始化数据：16 个格子 + 个人数据 + 活动说明(noticeid=8) */
    public Map<String, Object> index(Integer userid) {
        Map<String, Object> result = buildView(userid, getLunhui(userid, false));
        result.put("notice", userService.getNoticeContent(8));
        return result;
    }

    /**
     * 购买钥匙（与生财宝箱同价）：10QB 买 1 把，100QB 买 11 把（多送 1 把）。
     * 扣 QB、累计消费、加钥匙、写购买记录全部在一个事务里完成。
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

        // 4. 轮回数据：累计消费 + 钥匙数量增加
        jdbc.update("UPDATE cf2_lunhui SET spend = spend + :qb, yaoshi = yaoshi + :keys WHERE userid = :userid",
                map("qb", qb, "keys", keys, "userid", userid));

        // 5. 写购买记录（后台可查）
        jdbc.update("INSERT INTO cf2_lunhui_goumai (userid, username, goumai, goumaitime) "
                        + "VALUES (:userid, :username, :goumai, :goumaitime)",
                map("userid", userid, "username", username, "goumai", goumaiText, "goumaitime", TimeUtil.now()));

        return "购买成功！获得" + keys + "把钥匙";
    }

    /**
     * 自选格选武器：slot=1 是王者武器格，slot=2 是传说武器格。
     * 选中的只是名字和图片，格子权重固定不变；已经抽中的格子不能再换。
     */
    @Transactional
    public Map<String, Object> pick(Integer userid, Integer slot, String pickId) {
        if (slot == null || (slot != 1 && slot != 2)) {
            throw new BizException("非法操作");
        }
        TopGroup group = TOP_GROUPS[slot - 1];
        if (findOption(group, pickId) == null) {
            throw new BizException("非法操作");
        }

        Map<String, Object> lunhui = getLunhui(userid, true);
        String cellId = "top" + slot;
        if (parseDrawn(String.valueOf(lunhui.get("drawn") == null ? "" : lunhui.get("drawn"))).contains(cellId)) {
            throw new BizException("该自选格已抽中，不能更换奖品");
        }

        // 列名来自 slot 的 1/2 校验白名单，不存在注入风险
        String column = slot == 1 ? "pick1" : "pick2";
        jdbc.update("UPDATE cf2_lunhui SET " + column + " = :pickId WHERE userid = :userid",
                map("pickId", pickId, "userid", userid));

        return buildView(userid, getLunhui(userid, false));
    }

    /**
     * 抽奖（核心玩法，服务器端一次完成全部结算）：
     * 校验并锁定数据 → 检查自选与钥匙 → 按剩余奖池权重随机 → 扣钥匙、记已抽格子 →
     * 发放奖品（武器入仓库 / CF点充入账户）→ 写中奖记录 → 返回最新数据与中奖结果。
     */
    @Transactional
    public Map<String, Object> draw(Integer userid, String username) {
        // 1. 锁定并检查本轮进度
        Map<String, Object> lunhui = getLunhui(userid, true);
        int drawCount = ((Number) lunhui.get("draw_count")).intValue();
        if (drawCount >= TOTAL) {
            throw new BizException("本轮奖品已全部抽完，请开启新一轮！");
        }

        // 2. 两个自选格必须都选好了武器才能开抽
        String pick1 = lunhui.get("pick1") == null ? "" : String.valueOf(lunhui.get("pick1"));
        String pick2 = lunhui.get("pick2") == null ? "" : String.valueOf(lunhui.get("pick2"));
        List<Cell> cells = buildCells(pick1, pick2);
        for (Cell cell : cells) {
            if (cell.selectable && cell.pickId == null) {
                throw new BizException("请先自选武器！");
            }
        }

        // 3. 检查钥匙是否够本抽消耗
        int cost = COST_LADDER[drawCount];
        int curKeys = ((Number) lunhui.get("yaoshi")).intValue();
        if (curKeys < cost) {
            throw new BizException("钥匙不足，本抽需要 " + cost + " 把，还差 " + (cost - curKeys) + " 把");
        }

        // 4. 从剩余奖池按权重随机抽一格（抽中的立即出池，下抽不再参与）
        String drawnCsv = lunhui.get("drawn") == null ? "" : String.valueOf(lunhui.get("drawn"));
        Set<String> drawnSet = parseDrawn(drawnCsv);
        List<Cell> pool = new ArrayList<Cell>();
        double totalWeight = 0;
        for (Cell cell : cells) {
            if (!drawnSet.contains(cell.id)) {
                pool.add(cell);
                totalWeight += cell.weight;
            }
        }
        double roll = ThreadLocalRandom.current().nextDouble() * totalWeight;
        Cell winner = pool.get(pool.size() - 1);
        for (Cell cell : pool) {
            roll -= cell.weight;
            if (roll <= 0) {
                winner = cell;
                break;
            }
        }

        // 5. 扣钥匙、把中奖格子记进已抽列表、本轮已抽次数 +1
        String nextDrawn = drawnCsv.isEmpty() ? winner.id : drawnCsv + "," + winner.id;
        jdbc.update("UPDATE cf2_lunhui SET yaoshi = yaoshi - :cost, drawn = :drawn, draw_count = draw_count + 1 "
                + "WHERE userid = :userid", map("cost", cost, "drawn", nextDrawn, "userid", userid));

        // 6. 发放奖品：CF点直接充入账户余额，武器存入游戏仓库
        if (winner.cfdian > 0) {
            jdbc.update("UPDATE cf2_user SET cfdian = cfdian + :cfdian WHERE userid = :userid",
                    map("cfdian", winner.cfdian, "userid", userid));
        } else {
            userService.addDepotItem(userid, winner.depotItem, winner.depotCount);
        }

        // 7. 写中奖记录：抽中自选格（王者武器 / 传说武器）写入公告（is_gonggao=1），其它不公告
        boolean gonggao = winner.selectable;
        jdbc.update("INSERT INTO cf2_lunhui_choujiang (userid, username, prize, cost, choujiangtime, is_gonggao) "
                        + "VALUES (:userid, :username, :prize, :cost, :choujiangtime, :isGonggao)",
                map("userid", userid, "username", username, "prize", winner.name,
                        "cost", cost, "choujiangtime", TimeUtil.now(), "isGonggao", gonggao ? 1 : 0));

        // 8. 返回最新数据 + 本抽结果
        Map<String, Object> result = buildView(userid, getLunhui(userid, false));
        Map<String, Object> winnerVo = new LinkedHashMap<String, Object>();
        winnerVo.put("id", winner.id);
        winnerVo.put("name", winner.name);
        winnerVo.put("image", winner.image == null ? "" : winner.image);
        winnerVo.put("cfdian", winner.cfdian);
        winnerVo.put("grade", winner.grade == null ? "" : winner.grade);
        result.put("winner", winnerVo);
        result.put("cost", cost);
        result.put("gonggao", gonggao);
        result.put("finished", drawnSet.size() + 1 >= TOTAL);
        return result;
    }

    /** 开启新一轮：16 格全部抽完后才能重置（清空已抽记录与自选武器，已抽到的奖品不会收回） */
    @Transactional
    public Map<String, Object> reset(Integer userid) {
        Map<String, Object> lunhui = getLunhui(userid, true);
        int drawCount = ((Number) lunhui.get("draw_count")).intValue();
        if (drawCount < TOTAL) {
            throw new BizException("本轮奖品还没抽完，不能开启新一轮！");
        }
        jdbc.update("UPDATE cf2_lunhui SET drawn = '', draw_count = 0, pick1 = '', pick2 = '' WHERE userid = :userid",
                map("userid", userid));
        return buildView(userid, getLunhui(userid, false));
    }

    /** 我的钥匙购买记录（分页，按时间倒序） */
    public PageResult goumaiRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_lunhui_goumai" + where,
                "SELECT COUNT(*) FROM cf2_lunhui_goumai" + where,
                " ORDER BY goumaitime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 我的抽奖中奖记录（分页，按时间倒序） */
    public PageResult choujiangRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_lunhui_choujiang" + where,
                "SELECT COUNT(*) FROM cf2_lunhui_choujiang" + where,
                " ORDER BY choujiangtime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /** 全站中奖公告（is_gonggao=1 的中奖记录，即抽中王者武器 / 传说武器，按时间倒序） */
    public List<Map<String, Object>> gonggao() {
        return jdbc.queryForList(
                "SELECT c.id, c.userid, c.username, c.prize, c.cost, c.choujiangtime, c.is_gonggao, u.head "
                        + "FROM cf2_lunhui_choujiang c LEFT JOIN cf2_user u ON c.userid = u.userid "
                        + "WHERE c.is_gonggao = 1 ORDER BY c.choujiangtime DESC, c.id DESC", map());
    }
}
