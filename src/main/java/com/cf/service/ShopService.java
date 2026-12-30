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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 游戏商城业务：商品列表、购买、购买记录。
 */
@Service
public class ShopService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    @Autowired
    private UserService userService;

    /**
     * 商城首页数据：全部商品 + 我的 QB/CF点/仓库统计 + 商城告示(noticeid=5)。
     *
     * <p>商品先按品级从高到低排序（传说 &gt; 王者 &gt; 英雄 &gt; 普通），
     * 同一品级内再按价值从高到低排序，价值口径和游戏仓库完全一致（见 UserService.estimateValue）：
     * 先按 goodsid 升序查出来，算完价值后整体排序；品级和价值都相同的保持 goodsid 升序。</p>
     */
    public Map<String, Object> shopIndex(Integer userid) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM cf2_goods ORDER BY goodsid ASC", map());

        // 商品名 → 标价（折算成 QB）：原价 QB 和 原价 CF点 ÷ 100 取便宜的，正常两个价格相等
        Map<String, Double> goodsValues = new HashMap<String, Double>();
        for (Map<String, Object> row : rows) {
            String goodsname = String.valueOf(row.get("goodsname"));
            double qb = row.get("qb") == null ? 0 : ((Number) row.get("qb")).doubleValue();
            double dian = row.get("cfdian") == null ? 0 : ((Number) row.get("cfdian")).doubleValue() / 100;
            goodsValues.put(goodsname, Math.min(qb, dian));
            // 品级兜底整理成合法值（空值/未知值按英雄），前端商城卡片直接展示
            Object grade = row.get("grade");
            row.put("grade", WeaponGrade.normalize(grade == null ? null : String.valueOf(grade)));
        }

        // 先按品级从高到低（传说 > 王者 > 英雄 > 普通），同品级再按价值从高到低；
        // Collections.sort 是稳定排序：品级和价值都相同的保持上面查出来的 goodsid 顺序
        List<GoodsSortItem> entries = new ArrayList<GoodsSortItem>();
        for (Map<String, Object> row : rows) {
            String goodsname = String.valueOf(row.get("goodsname"));
            String grade = String.valueOf(row.get("grade"));
            entries.add(new GoodsSortItem(row, grade, UserService.estimateValue(goodsname, goodsValues)));
        }
        Collections.sort(entries, new Comparator<GoodsSortItem>() {
            @Override
            public int compare(GoodsSortItem a, GoodsSortItem b) {
                int gradeCompare = Integer.compare(WeaponGrade.rank(b.grade), WeaponGrade.rank(a.grade));
                if (gradeCompare != 0) {
                    return gradeCompare;
                }
                return Double.compare(b.value, a.value);
            }
        });
        List<Map<String, Object>> goods = new ArrayList<Map<String, Object>>();
        for (GoodsSortItem entry : entries) {
            goods.add(entry.goods);
        }

        Map<String, Object> user = userService.getUser(userid);
        Map<String, Object> depot = userService.getDepot(userid);

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("goods", goods);
        result.put("myQb", user.get("qb"));
        result.put("myCfdian", depot.get("cfdian"));
        result.put("head", user.get("head"));
        result.put("username", user.get("username"));
        result.put("notice", userService.getNoticeContent(5));
        return result;
    }

    /** 商城排序用的一行：goods 是要返回给前端的商品信息，grade 是品级（第一排序），value 是它的 QB 估值（第二排序） */
    private static class GoodsSortItem {
        final Map<String, Object> goods;
        final String grade;
        final double value;

        GoodsSortItem(Map<String, Object> goods, String grade, double value) {
            this.goods = goods;
            this.grade = grade;
            this.value = value;
        }
    }

    /**
     * 计算某件商品在当前折扣下的实际价格。
     *
     * <p>折扣规则和老项目前端 JS 完全一致：</p>
     * <ul>
     *   <li>QB 价格 = Math.round(qb × 折扣 / 10)</li>
     *   <li>CF点价格 = Math.round((cfdian / 100) × 折扣 / 10) × 100</li>
     * </ul>
     * 例如原价 888QB / 88800CF点，打 9 折后是 799QB / 79900CF点（向下取整到百位）。
     */
    private int[] calcPrice(Map<String, Object> goods) {
        int qb = ((Number) goods.get("qb")).intValue();
        int cfdian = ((Number) goods.get("cfdian")).intValue();
        int zhekou = ((Number) goods.get("zhekou")).intValue();
        int payQb = (int) Math.round(qb * zhekou / 10.0);
        int payCfdian = (int) Math.round((cfdian / 100.0) * zhekou / 10.0) * 100;
        return new int[]{payQb, payCfdian};
    }

    /**
     * 购买商品。
     *
     * <p>整个购买过程在一个数据库事务里完成：扣钱、减库存、发武器、写记录，
     * 任何一步失败全部回滚，不会出现“钱扣了货没到”的情况。</p>
     *
     * @param userid   购买人 ID
     * @param username 购买人用户名
     * @param goodsid  商品 ID
     * @param payType  支付方式："qb" 用 QB 支付，"cfdian" 用 CF点支付
     * @return 成功提示语（例如“购买成功！火麒麟已发往游戏仓库”）
     */
    @Transactional
    public String buy(Integer userid, String username, Integer goodsid, String payType) {
        // 1. 校验参数
        if (goodsid == null) {
            throw new BizException("请选择要购买的商品");
        }
        if (!"qb".equals(payType) && !"cfdian".equals(payType)) {
            throw new BizException("请选择支付方式");
        }

        // 2. 查商品
        List<Map<String, Object>> goodsList = jdbc.queryForList(
                "SELECT * FROM cf2_goods WHERE goodsid = :goodsid", map("goodsid", goodsid));
        if (goodsList.isEmpty()) {
            throw new BizException("商品不存在");
        }
        Map<String, Object> goods = goodsList.get(0);
        String goodsname = String.valueOf(goods.get("goodsname"));

        // 3. 库存校验
        int number = ((Number) goods.get("number")).intValue();
        if (number <= 0) {
            throw new BizException("很抱歉！" + goodsname + "已下架");
        }

        // 4. 计算价格与折扣文字
        int zhekou = ((Number) goods.get("zhekou")).intValue();
        int[] price = calcPrice(goods);
        int payQb = price[0];
        int payCfdian = price[1];
        String zhekouText;
        if (zhekou == 10) {
            zhekouText = "-";        // 原价
        } else if (zhekou == 9) {
            zhekouText = "9折";
        } else {
            zhekouText = "8折";      // 老项目只有 10 / 9 / 8 三种
        }

        // 5. 扣钱（先检查余额是否充足）
        int payAmount;
        String payUnit;
        if ("qb".equals(payType)) {
            Integer curQb = jdbc.queryForObject(
                    "SELECT qb FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class);
            if (curQb == null || curQb < payQb) {
                throw new BizException("抱歉！你的QB不足！");
            }
            jdbc.update("UPDATE cf2_user SET qb = qb - :pay WHERE userid = :userid",
                    map("pay", payQb, "userid", userid));
            payAmount = payQb;
            payUnit = "QB";
        } else {
            Integer curCfdian = jdbc.queryForObject(
                    "SELECT cfdian FROM cf2_user WHERE userid = :userid", map("userid", userid), Integer.class);
            if (curCfdian == null || curCfdian < payCfdian) {
                throw new BizException("抱歉！你的CF点不足！");
            }
            jdbc.update("UPDATE cf2_user SET cfdian = cfdian - :pay WHERE userid = :userid",
                    map("pay", payCfdian, "userid", userid));
            payAmount = payCfdian;
            payUnit = "CF点";
        }

        // 6. 库存减 1
        jdbc.update("UPDATE cf2_goods SET number = number - 1 WHERE goodsid = :goodsid", map("goodsid", goodsid));

        // 7. 把武器发到仓库：买的什么商品，仓库里就增加一件同名的武器
        userService.addDepotItem(userid, goodsname, 1);

        // 8. 写购买记录（后台可查）
        String buyText = "花费" + payAmount + payUnit + "购买" + goodsname;
        jdbc.update("INSERT INTO cf2_goods_buy (userid, username, buy, buytime, zhekou) "
                        + "VALUES (:userid, :username, :buy, :buytime, :zhekou)",
                map("userid", userid, "username", username, "buy", buyText,
                        "buytime", TimeUtil.now(), "zhekou", zhekouText));

        return "购买成功！" + goodsname + "已发往游戏仓库";
    }

    /** 我的购买记录（分页，按时间倒序） */
    public PageResult myRecords(Integer userid, Integer page) {
        String where = " WHERE userid = :userid";
        return dbHelper.queryPage(
                "SELECT * FROM cf2_goods_buy" + where,
                "SELECT COUNT(*) FROM cf2_goods_buy" + where,
                " ORDER BY buytime DESC, id DESC",
                map("userid", userid), page, 10);
    }
}
