package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.DbHelper;
import com.cf.common.DepotFields;
import com.cf.common.PageResult;
import com.cf.common.TimeUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
     */
    public Map<String, Object> shopIndex(Integer userid) {
        List<Map<String, Object>> goods = jdbc.queryForList(
                "SELECT * FROM cf2_goods ORDER BY goodsid ASC", map());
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
     * <p>整个购买过程在一个数据库事务里完成：扣钱、减库存、发道具、写记录，
     * 任何一步失败全部回滚，不会出现“钱扣了货没到”的情况。</p>
     *
     * @param userid   购买人 ID
     * @param username 购买人用户名
     * @param goodsid  商品 ID
     * @param payType  支付方式："qb" 用 QB 支付，"cfdian" 用 CF点支付
     * @return 成功提示语（例如“购买成功！火麒麟（永久）已发往游戏仓库”）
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
        String depotName = DepotFields.requireColumn(String.valueOf(goods.get("depot_name")));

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
                    "SELECT cfdian FROM cf2_depot WHERE userid = :userid", map("userid", userid), Integer.class);
            if (curCfdian == null || curCfdian < payCfdian) {
                throw new BizException("抱歉！你的CF点不足！");
            }
            jdbc.update("UPDATE cf2_depot SET cfdian = cfdian - :pay WHERE userid = :userid",
                    map("pay", payCfdian, "userid", userid));
            payAmount = payCfdian;
            payUnit = "CF点";
        }

        // 6. 库存减 1
        jdbc.update("UPDATE cf2_goods SET number = number - 1 WHERE goodsid = :goodsid", map("goodsid", goodsid));

        // 7. 把道具发到仓库，并更新“武器总数 / V总数 / 角色总数”等统计列
        //    不同类别的商品统计口径不同（与老项目一致）：
        //    - goodsid 1、2 是角色（审判者、零）：角色总数+1、V总数+1
        //    - goodsid 17 是苍雷：只算武器总数+1，不算 V
        //    - 其它英雄级武器：武器总数+1、V总数+1
        if (goodsid == 1 || goodsid == 2) {
            jdbc.update("UPDATE cf2_depot SET " + depotName + " = " + depotName + " + 1, "
                            + "juese_count = juese_count + 1, v_count = v_count + 1 WHERE userid = :userid",
                    map("userid", userid));
        } else if (goodsid == 17) {
            jdbc.update("UPDATE cf2_depot SET " + depotName + " = " + depotName + " + 1, "
                            + "count = count + 1 WHERE userid = :userid",
                    map("userid", userid));
        } else {
            jdbc.update("UPDATE cf2_depot SET " + depotName + " = " + depotName + " + 1, "
                            + "count = count + 1, v_count = v_count + 1 WHERE userid = :userid",
                    map("userid", userid));
        }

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
