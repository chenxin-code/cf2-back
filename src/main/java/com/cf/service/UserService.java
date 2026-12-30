package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.DbHelper;
import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.TimeUtil;
import com.cf.common.WeaponGrade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static com.cf.common.ParamUtil.map;

/**
 * 用户侧的通用业务：首页数据、点赞、游戏仓库、账号统计。
 */
@Service
public class UserService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    /**
     * 点赞随机 QB 奖池（与老项目 LoginAction::dianzan 里的 $arr 数组完全一致）。
     * 数组里有 10、20、30…100 这些面额，随机抽一个，出现次数越多的面额概率越高。
     */
    private static final int[] QB_POOL = {
            10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
            10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10,
            10, 10, 10, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 20, 30, 30, 30, 30, 30, 30,
            30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40, 50, 50, 50, 50, 50, 50, 50, 50, 50, 60, 60, 60, 60, 60, 60, 60,
            60, 70, 70, 70, 70, 70, 70, 70, 80, 80, 80, 80, 80, 80, 90, 90, 90, 90, 90, 100, 100, 100, 100
    };

    /** 读取公告内容（noticeid 见数据库 cf2_notice 表：1 首页公告 / 2 占卜 / 3 刮刮乐 / 4 生财宝箱 / 5 商城 / 6 站长公告 / 7 聊天室 / 8 轮回抽奖） */
    public String getNoticeContent(int noticeid) {
        List<String> list = jdbc.queryForList(
                "SELECT content FROM cf2_notice WHERE noticeid = :noticeid",
                map("noticeid", noticeid), String.class);
        return list.isEmpty() || list.get(0) == null ? "" : list.get(0);
    }

    /**
     * 查询某个用户的游戏仓库。
     *
     * <p>仓库由两部分组成：</p>
     * <ul>
     *   <li>CF点：存在 cf2_user.cfdian 字段里</li>
     *   <li>武器：存在 cf2_depot 表里，一个用户的一种武器占一行（item 武器名称、count 数量）</li>
     * </ul>
     *
     * <p>每件武器顺带查出展示图片 image：商城商品用 cf2_goods.logo，
     * 占卜 / 刮刮乐 / 轮回抽奖的奖品用各自固定的外链图片，都对不上时为空字符串（前端用文字兜底）。</p>
     *
     * <p>每件武器还会返回品级 grade（普通 / 英雄 / 王者 / 传说），前端仓库按品级显示不同背景色。
     * 品级取值优先级：优先用商城商品表 cf2_goods.grade（后台可以给每个商品单独设置品级），
     * 商品表里没有同名商品时，再依次按占卜 / 刮刮乐 / 轮回奖池里该武器的固定品级判断，
     * 都对不上（比如旧道具）统一按“英雄”兜底，与需求“剩下的武器品级都是英雄”一致。</p>
     *
     * <p>列表先按品级从高到低排序（传说 &gt; 王者 &gt; 英雄 &gt; 普通），
     * 同一品级内再按“价值”从高到低排序：价值 = 获得它的期望花费（统一折算成 QB），
     * 同一把武器多个途径都能拿到时取最便宜的那个途径，具体换算见 estimateValue；
     * 品级和价值都相同的（包括都不认识的旧道具，价值按 0 算）保持入库顺序（id 升序）。</p>
     *
     * @return { cfdian: 当前CF点, total: 武器总件数,
     *           items: [{ item: 'AK47-火麒麟', count: 2, image: 'https://...', grade: '英雄' }, ...] }
     */
    public Map<String, Object> getDepot(Integer userid) {
        List<Map<String, Object>> users = jdbc.queryForList(
                "SELECT cfdian FROM cf2_user WHERE userid = :userid", map("userid", userid));
        if (users.isEmpty()) {
            throw new BizException("用户不存在");
        }
        Integer cfdian = ParamUtil.toInt(users.get(0).get("cfdian"));

        // 商城商品名 → 商品图片链接（没填链接的商品不放进来）；商品名 → 商标价（折算成 QB，仓库排序算价值用）
        Map<String, String> goodsLogos = new HashMap<String, String>();
        Map<String, Double> goodsValues = new HashMap<String, Double>();
        // 商城商品名 → 后台设置的品级（合法值已整理，空值按英雄兜底）
        Map<String, String> goodsGrades = new HashMap<String, String>();
        for (Map<String, Object> goods : jdbc.queryForList(
                "SELECT goodsname, logo, qb, cfdian, grade FROM cf2_goods", map())) {
            String goodsname = String.valueOf(goods.get("goodsname"));
            Object logo = goods.get("logo");
            if (logo != null && !String.valueOf(logo).trim().isEmpty()) {
                goodsLogos.put(goodsname, String.valueOf(logo).trim());
            }
            // 标价按原价算（打折是限时活动不算价值）：原价 QB 和 原价 CF点 ÷ 100 取便宜的，正常两个价格相等
            double qb = goods.get("qb") == null ? 0 : ((Number) goods.get("qb")).doubleValue();
            double dian = goods.get("cfdian") == null ? 0 : ((Number) goods.get("cfdian")).doubleValue() / 100;
            goodsValues.put(goodsname, Math.min(qb, dian));
            Object grade = goods.get("grade");
            goodsGrades.put(goodsname, WeaponGrade.normalize(grade == null ? null : String.valueOf(grade)));
        }

        // 只取数量大于 0 的武器：先按入库顺序（id 升序）查出来，算完价值后再整体按价值从高到低排
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT item, count FROM cf2_depot WHERE userid = :userid AND count > 0 ORDER BY id ASC",
                map("userid", userid));
        List<DepotSortItem> entries = new ArrayList<DepotSortItem>();
        long total = 0;
        for (Map<String, Object> row : rows) {
            String item = String.valueOf(row.get("item"));
            Integer count = ParamUtil.toInt(row.get("count"));
            total += count == null ? 0 : count;

            // 依次找图片：商城商品 → 占卜武器 → 刮刮乐武器 → 轮回抽奖奖品
            String image = goodsLogos.get(item);
            if (image == null) {
                image = ZhanbuService.imageOf(item);
            }
            if (image == null) {
                image = GuagualeService.imageOf(item);
            }
            if (image == null) {
                image = LunhuiService.imageOf(item);
            }

            // 复杂度顺序解析品级：商品表优先（后台可改），其次各活动奖池固定规则，最后默认英雄
            String grade = goodsGrades.get(item);
            if (grade == null) {
                grade = ZhanbuService.gradeOf(item);
            }
            if (grade == null) {
                grade = GuagualeService.gradeOf(item);
            }
            if (grade == null) {
                grade = LunhuiService.gradeOf(item);
            }
            if (grade == null) {
                grade = WeaponGrade.DEFAULT;
            }

            Map<String, Object> vo = new LinkedHashMap<String, Object>();
            vo.put("item", item);
            vo.put("count", count == null ? 0 : count);
            vo.put("image", image == null ? "" : image);
            vo.put("grade", grade);
            entries.add(new DepotSortItem(vo, grade, estimateValue(item, goodsValues)));
        }

        // 先按品级从高到低（传说 > 王者 > 英雄 > 普通），同品级再按价值从高到低；
        // Collections.sort 是稳定排序：品级和价值都相同的保持上面查出来的入库顺序
        Collections.sort(entries, new Comparator<DepotSortItem>() {
            @Override
            public int compare(DepotSortItem a, DepotSortItem b) {
                int gradeCompare = Integer.compare(WeaponGrade.rank(b.grade), WeaponGrade.rank(a.grade));
                if (gradeCompare != 0) {
                    return gradeCompare;
                }
                return Double.compare(b.value, a.value);
            }
        });
        List<Map<String, Object>> items = new ArrayList<Map<String, Object>>();
        for (DepotSortItem entry : entries) {
            items.add(entry.vo);
        }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("cfdian", cfdian == null ? 0 : cfdian);
        result.put("total", total);
        result.put("items", items);
        return result;
    }

    /** 仓库排序用的一行：vo 是要返回给前端的武器信息，grade 是品级（第一排序），value 是它的 QB 估值（第二排序） */
    private static class DepotSortItem {
        final Map<String, Object> vo;
        final String grade;
        final double value;

        DepotSortItem(Map<String, Object> vo, String grade, double value) {
            this.vo = vo;
            this.grade = grade;
            this.value = value;
        }
    }

    /**
     * 估算一件武器的价值（单位 QB，游戏仓库和游戏商城都按它从高到低排序）。
     *
     * <p>价值 = 获得它的期望花费，同一把武器多个途径都能拿到时取最便宜的那个途径：</p>
     * <ul>
     *   <li>商城商品：按标价（原价 QB 与 原价 CF点 ÷ 100 取便宜的）</li>
     *   <li>占卜武器：1410QB（10QB 一个占卜球 × 141 次才中一次的期望）</li>
     *   <li>刮刮乐武器：积分兑换价折算（10QB 一张卡、平均一张卡约 0.6 积分 → 1 积分 ≈ 16.67QB）；
     *       传说幽瞳不能兑换，按刮中概率折算 ≈ 45780QB</li>
     *   <li>轮回抽奖奖品：抽中它时平均已花的钥匙数 × 10QB/把（按当前奖池权重精确算，见 LunhuiService）</li>
     *   <li>哪个来源都对不上（已下架的旧道具 属性变更券 / 交易专用钥匙、后台新加的商品名称等）：0，排最后</li>
     * </ul>
     */
    public static double estimateValue(String item, Map<String, Double> goodsValues) {
        Double best = goodsValues.get(item);
        best = cheaper(best, ZhanbuService.valueOf(item));
        best = cheaper(best, GuagualeService.valueOf(item));
        best = cheaper(best, LunhuiService.valueOf(item));
        return best == null ? 0 : best;
    }

    /** 两个价值里取便宜的（null 表示这个来源没有该武器，不参与比较） */
    private static Double cheaper(Double a, Double b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return Math.min(a, b);
    }

    /**
     * 往某个用户的游戏仓库里增加武器：没有这件武器就新增一行，已有就累加数量。
     * 借助 (userid, item) 唯一索引 + ON DUPLICATE KEY UPDATE，一条 SQL 完成“有则加、无则插”。
     *
     * @param userid   用户 ID
     * @param item     武器名称（商城购买时就是商品名称，活动奖品如“火麒麟”）
     * @param quantity 增加的数量
     */
    public void addDepotItem(Integer userid, String item, int quantity) {
        jdbc.update("INSERT INTO cf2_depot (userid, item, count) VALUES (:userid, :item, :quantity) "
                        + "ON DUPLICATE KEY UPDATE count = count + :quantity",
                map("userid", userid, "item", item, "quantity", quantity));
    }

    /** 查询某个用户的基础信息（不含密码） */
    public Map<String, Object> getUser(Integer userid) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT userid, username, head, qb, leijihuode_qb, dianzancount, lastdianzantime, "
                        + "loginroot, dianzanroot, chatroot, registertime FROM cf2_user WHERE userid = :userid",
                map("userid", userid));
        if (rows.isEmpty()) {
            throw new BizException("用户不存在");
        }
        return rows.get(0);
    }

    // =====================================================================
    // 首页
    // =====================================================================

    /**
     * 首页需要的全部数据：
     * 用户信息(含QB)、仓库(含CF点与数量统计)、全站点赞总数、首页公告、站长公告、服务器当前时间。
     */
    public Map<String, Object> homeIndex(Integer userid) {
        Map<String, Object> user = getUser(userid);
        Map<String, Object> depot = getDepot(userid);
        Long totalDianzan = jdbc.queryForObject(
                "SELECT COUNT(*) FROM cf2_dianzan", Collections.<String, Object>emptyMap(), Long.class);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("user", user);
        result.put("depot", depot);
        result.put("totalDianzanCount", totalDianzan == null ? 0L : totalDianzan);
        result.put("notice", getNoticeContent(1));          // 首页公告
        result.put("zhanzhangNotice", getNoticeContent(6)); // 站长公告
        // 服务器当前时间（秒）：前端配合 user.lastdianzantime 算点赞冷却倒计时，避免受本机时钟影响
        result.put("serverTime", TimeUtil.now());
        return result;
    }

    /**
     * 点赞：每分钟只能点一次，首次点赞固定 +100QB，之后随机 +10~100QB。
     *
     * @return { message: 提示语, qbGained: 本次获得QB, qb: 最新QB余额, ... }
     */
    @Transactional
    public Map<String, Object> dianzan(Integer userid) {
        Map<String, Object> user = getUser(userid);

        // 1. 是否有点赞权限（后台管理员可以禁止某个用户点赞）
        Integer dianzanroot = ParamUtil.toInt(user.get("dianzanroot"));
        if (dianzanroot == null || dianzanroot != 1) {
            throw new BizException("对不起 你没有点赞权限 若有疑问请与站长联系");
        }

        int now = TimeUtil.now();
        Integer last = ParamUtil.toInt(user.get("lastdianzantime"));
        int lastTime = last == null ? 0 : last;

        int qbGained;
        String message;
        String recordText; // 写入 cf2_dianzan.dianzan 的文字

        if (lastTime == 0) {
            // 首次点赞
            qbGained = 100;
            message = "首赞成功!获得100qb   友情提示:每分钟只能点赞1次";
            recordText = "首赞+100QB";
        } else {
            // 非首次：距离上次点赞必须满 60 秒
            if (now - lastTime < 60) {
                throw new BizException("每分钟只能点赞1次!");
            }
            qbGained = QB_POOL[ThreadLocalRandom.current().nextInt(QB_POOL.length)];
            message = "点赞成功!获得" + qbGained + "qb";
            recordText = "+" + qbGained + "QB";
        }

        // 2. 更新用户：点赞次数+1、QB+奖励、累计获得QB+奖励、记录本次点赞时间
        jdbc.update("UPDATE cf2_user SET dianzancount = dianzancount + 1, qb = qb + :qb, "
                        + "leijihuode_qb = leijihuode_qb + :qb, lastdianzantime = :now WHERE userid = :userid",
                map("qb", qbGained, "now", now, "userid", userid));

        // 3. 写入点赞记录（后台可以查到）
        jdbc.update("INSERT INTO cf2_dianzan (userid, username, dianzan, dianzantime) "
                        + "VALUES (:userid, :username, :dianzan, :now)",
                map("userid", userid, "username", user.get("username"), "dianzan", recordText, "now", now));

        // 4. 查一下最新余额一起返回，前端可以直接刷新显示
        Integer newQb = jdbc.queryForObject(
                "SELECT qb FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("message", message);
        result.put("qbGained", qbGained);
        result.put("qb", newQb);
        return result;
    }

    /** 我的点赞记录（分页，按时间倒序） */
    public PageResult dianzanRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_dianzan" + where,
                "SELECT COUNT(*) FROM cf2_dianzan" + where,
                " ORDER BY dianzantime DESC, id DESC",
                map("userid", userid), page, 10);
    }

    /**
     * 首页“我的资产”统计：
     * myqb 我的QB / mycfdian 我的CF点 / leijihuodeQb 累计获得QB /
     * dianzanCount 已点赞次数 / totalDianzanCount 全站被点赞总数。
     */
    public Map<String, Object> stats(Integer userid) {
        Map<String, Object> user = getUser(userid);
        Map<String, Object> depot = getDepot(userid);
        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM cf2_dianzan", Collections.<String, Object>emptyMap(), Long.class);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("myqb", user.get("qb"));
        result.put("mycfdian", depot.get("cfdian"));
        result.put("leijihuodeQb", user.get("leijihuode_qb"));
        result.put("dianzanCount", user.get("dianzancount"));
        result.put("totalDianzanCount", total == null ? 0L : total);
        result.put("head", user.get("head"));
        result.put("username", user.get("username"));
        return result;
    }
}
