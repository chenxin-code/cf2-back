package com.cf.service;

import com.cf.common.DbHelper;
import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.SqlWhere;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 后台管理：13 类流水记录的分页查询（全部支持多条件筛选）。
 *
 * <p>这些列表的筛选逻辑几乎一样，所以抽出几个小助手方法：</p>
 * <ul>
 *   <li>{@link #base} 统一处理“记录ID / 用户名模糊 / 用户ID”三个公共条件</li>
 *   <li>{@link #exact} 处理下拉框的“精确匹配”条件（值为空或“全部”时忽略）</li>
 *   <li>{@link #gonggao} 处理“是否公告”下拉框</li>
 *   <li>{@link #cdkeyQb} 处理 CDKEY 的“面额”下拉框（选项形如 "100QB"）</li>
 *   <li>{@link #page} 统一执行分页查询，并附带“占总记录数百分比”统计</li>
 * </ul>
 */
@Service
public class AdminRecordService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    /** 公共条件：记录ID 精确、用户名模糊、用户ID 精确 */
    private SqlWhere base(SqlWhere where, Map<String, String> params) {
        return where.eq("id", ParamUtil.qInt(params, "id"))
                .like("username", ParamUtil.q(params, "username"))
                .eq("userid", ParamUtil.qInt(params, "userid"));
    }

    /** 精确匹配条件：值为空或“全部”时忽略 */
    private void exact(SqlWhere where, String column, String value) {
        if (value != null && !value.isEmpty() && !"全部".equals(value)) {
            where.eq(column, value);
        }
    }

    /** “是否公告”下拉框：公告 → 1，不公告 → 0，全部/空 → 忽略 */
    private void gonggao(SqlWhere where, String value) {
        if ("公告".equals(value)) {
            where.eq("is_gonggao", 1);
        } else if ("不公告".equals(value)) {
            where.eq("is_gonggao", 0);
        }
    }

    /** CDKEY 面额下拉框：选项是 "100QB" ~ "1000QB"，去掉 QB 后缀转成数字精确匹配 */
    private void cdkeyQb(SqlWhere where, String value) {
        if (value == null || value.isEmpty() || "全部".equals(value)) {
            return;
        }
        String num = value.endsWith("QB") ? value.substring(0, value.length() - 2) : value;
        where.eq("qb", ParamUtil.toInt(num));
    }

    /**
     * 执行分页查询，并附带“当前筛选结果条数 / 占总记录数百分比”的信息。
     * table 参数全部来自本类里写死的表名常量，不存在注入风险。
     */
    private Map<String, Object> page(String table, SqlWhere where, String orderBy, Map<String, String> params) {
        PageResult pr = dbHelper.queryPage(
                "SELECT * FROM " + table + where.sql(),
                "SELECT COUNT(*) FROM " + table + where.sql(),
                orderBy,
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));

        // 整张表的总记录数，用来算占比（老项目界面上的“占总记录数的百分比”）
        Long all = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, map(), Long.class);
        long allTotal = all == null ? 0L : all;
        double percent = allTotal == 0 ? 0.0 : Math.round(pr.getTotal() * 10000.0 / allTotal) / 100.0;

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("list", pr.getList());
        result.put("total", pr.getTotal());
        result.put("page", pr.getPage());
        result.put("pageSize", pr.getPageSize());
        result.put("totalPages", pr.getTotalPages());
        result.put("allTotal", allTotal);   // 整张表总记录数
        result.put("percent", percent);     // 本次筛选结果占总记录数的百分比
        return result;
    }

    /**
     * 1. 商城购买记录（cf2_goods_buy）
     * 筛选：id、username、userid、buy(模糊)、buytime1/2(购买日期)、zhekou(全部|原价|9折|8折)
     */
    public Map<String, Object> goodsBuy(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("buy", ParamUtil.q(params, "buy"))
                .dayRange("buytime", ParamUtil.q(params, "buytime1"), ParamUtil.q(params, "buytime2"));
        String zhekou = ParamUtil.q(params, "zhekou");
        if ("原价".equals(zhekou)) {
            where.eq("zhekou", "-");
        } else if ("9折".equals(zhekou) || "8折".equals(zhekou)) {
            where.eq("zhekou", zhekou);
        }
        return page("cf2_goods_buy", where, " ORDER BY buytime DESC, userid ASC, id DESC", params);
    }

    /**
     * 2. 占卜购买记录（cf2_zhanbu_goumai）
     * 筛选：id、username、userid、goumai(模糊)、goumaitime1/2
     */
    public Map<String, Object> zhanbuGoumai(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("goumai", ParamUtil.q(params, "goumai"))
                .dayRange("goumaitime", ParamUtil.q(params, "goumaitime1"), ParamUtil.q(params, "goumaitime2"));
        return page("cf2_zhanbu_goumai", where, " ORDER BY goumaitime DESC, userid ASC, id DESC", params);
    }

    /**
     * 3. 占卜翻牌记录（cf2_zhanbu_fanpai）
     * 筛选：id、username、userid、fanpai(精确：7个武器名或100~700CF点)、fanpaitime1/2、
     *      fanpaiobj(卡牌1/2/3)、fanpaimubiao(7个目标武器名)、is_gonggao(全部|公告|不公告)
     */
    public Map<String, Object> zhanbuFanpai(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params);
        exact(where, "fanpai", ParamUtil.q(params, "fanpai"));
        where.dayRange("fanpaitime", ParamUtil.q(params, "fanpaitime1"), ParamUtil.q(params, "fanpaitime2"));
        exact(where, "fanpaiobj", ParamUtil.q(params, "fanpaiobj"));
        exact(where, "fanpaimubiao", ParamUtil.q(params, "fanpaimubiao"));
        gonggao(where, ParamUtil.q(params, "is_gonggao"));
        return page("cf2_zhanbu_fanpai", where, " ORDER BY fanpaitime DESC, userid ASC, id DESC", params);
    }

    /**
     * 4. 刮刮乐充值记录（cf2_guaguale_chongzhi）
     * 筛选：id、username、userid、chongzhi1(模糊)、chongzhi2(模糊)、chongzhitime1/2
     */
    public Map<String, Object> guagualeChongzhi(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("chongzhi1", ParamUtil.q(params, "chongzhi1"))
                .like("chongzhi2", ParamUtil.q(params, "chongzhi2"))
                .dayRange("chongzhitime", ParamUtil.q(params, "chongzhitime1"), ParamUtil.q(params, "chongzhitime2"));
        return page("cf2_guaguale_chongzhi", where, " ORDER BY chongzhitime DESC, userid ASC, id DESC", params);
    }

    /**
     * 5. 刮刮乐刮卡记录（cf2_guaguale_guaka）
     * 筛选：id、username、userid、guaka(模糊)、guakatime1/2、
     *      guakaobj(M4A1-死神/AK47-无影/AWM-天龙/屠龙/沙鹰-修罗/王者之心)、is_gonggao(全部|公告|不公告)
     */
    public Map<String, Object> guagualeGuaka(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("guaka", ParamUtil.q(params, "guaka"))
                .dayRange("guakatime", ParamUtil.q(params, "guakatime1"), ParamUtil.q(params, "guakatime2"));
        exact(where, "guakaobj", ParamUtil.q(params, "guakaobj"));
        gonggao(where, ParamUtil.q(params, "is_gonggao"));
        return page("cf2_guaguale_guaka", where, " ORDER BY guakatime DESC, userid ASC, id DESC", params);
    }

    /**
     * 6. 刮刮乐兑换记录（cf2_guaguale_duihuan）
     * 筛选：id、username、userid、duihuan(精确：5种兑换文字)、duihuantime1/2
     */
    public Map<String, Object> guagualeDuihuan(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params);
        exact(where, "duihuan", ParamUtil.q(params, "duihuan"));
        where.dayRange("duihuantime", ParamUtil.q(params, "duihuantime1"), ParamUtil.q(params, "duihuantime2"));
        return page("cf2_guaguale_duihuan", where, " ORDER BY duihuantime DESC, userid ASC, id DESC", params);
    }

    /**
     * 7. 生财宝箱购买记录（cf2_shengcaibaoxiang_goumai）
     * 筛选：id、username、userid、goumai(模糊)、goumaitime1/2
     */
    public Map<String, Object> baoxiangGoumai(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("goumai", ParamUtil.q(params, "goumai"))
                .dayRange("goumaitime", ParamUtil.q(params, "goumaitime1"), ParamUtil.q(params, "goumaitime2"));
        return page("cf2_shengcaibaoxiang_goumai", where, " ORDER BY goumaitime DESC, userid ASC, id DESC", params);
    }

    /**
     * 8. 生财宝箱开箱记录（cf2_shengcaibaoxiang_kaixiang）
     * 筛选：id、username、userid、kaixiang(精确：1000/1100/1200/2000/5000/66600/88800CF点)、
     *      kaixiangtime1/2、is_gonggao(全部|公告|不公告)
     */
    public Map<String, Object> baoxiangKaixiang(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params);
        exact(where, "kaixiang", ParamUtil.q(params, "kaixiang"));
        where.dayRange("kaixiangtime", ParamUtil.q(params, "kaixiangtime1"), ParamUtil.q(params, "kaixiangtime2"));
        gonggao(where, ParamUtil.q(params, "is_gonggao"));
        return page("cf2_shengcaibaoxiang_kaixiang", where, " ORDER BY kaixiangtime DESC, userid ASC, id DESC", params);
    }

    /**
     * 9. 点赞记录（cf2_dianzan）
     * 筛选：id、username、userid、dianzantime1/2、dianzan(精确：+10QB ~ +100QB、首赞+100QB)
     */
    public Map<String, Object> dianzan(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .dayRange("dianzantime", ParamUtil.q(params, "dianzantime1"), ParamUtil.q(params, "dianzantime2"));
        exact(where, "dianzan", ParamUtil.q(params, "dianzan"));
        return page("cf2_dianzan", where, " ORDER BY dianzantime DESC, userid ASC, id DESC", params);
    }

    /**
     * 10. CDKEY生成记录（cf2_cdkey 整张表：生成时插入一行，兑换后填上兑换人和兑换时间）
     * 筛选：id、cdkey(模糊)、qb(面额)、status(全部|未兑换|已兑换)、username/userid(兑换人)、generatetime1/2
     */
    public Map<String, Object> cdkeyGenerate(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("cdkey", ParamUtil.q(params, "cdkey"))
                .dayRange("generatetime", ParamUtil.q(params, "generatetime1"), ParamUtil.q(params, "generatetime2"));
        cdkeyQb(where, ParamUtil.q(params, "qb"));
        String status = ParamUtil.q(params, "status");
        if ("未兑换".equals(status)) {
            where.raw("userid IS NULL", null);
        } else if ("已兑换".equals(status)) {
            where.raw("userid IS NOT NULL", null);
        }
        return page("cf2_cdkey", where, " ORDER BY generatetime DESC, id DESC", params);
    }

    /**
     * 11. CDKEY兑换记录（cf2_cdkey 中已被兑换的那些行）
     * 筛选：id、cdkey(模糊)、qb(面额)、username、userid、redeemtime1/2
     */
    public Map<String, Object> cdkeyRedeem(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("cdkey", ParamUtil.q(params, "cdkey"))
                .dayRange("redeemtime", ParamUtil.q(params, "redeemtime1"), ParamUtil.q(params, "redeemtime2"));
        where.raw("userid IS NOT NULL", null);
        cdkeyQb(where, ParamUtil.q(params, "qb"));
        return page("cf2_cdkey", where, " ORDER BY redeemtime DESC, id DESC", params);
    }

    /**
     * 12. 轮回抽奖购买记录（cf2_lunhui_goumai）
     * 筛选：id、username、userid、goumai(模糊)、goumaitime1/2
     */
    public Map<String, Object> lunhuiGoumai(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("goumai", ParamUtil.q(params, "goumai"))
                .dayRange("goumaitime", ParamUtil.q(params, "goumaitime1"), ParamUtil.q(params, "goumaitime2"));
        return page("cf2_lunhui_goumai", where, " ORDER BY goumaitime DESC, userid ASC, id DESC", params);
    }

    /**
     * 13. 轮回抽奖中奖记录（cf2_lunhui_choujiang）
     * 筛选：id、username、userid、prize(模糊)、choujiangtime1/2、is_gonggao(全部|公告|不公告)
     */
    public Map<String, Object> lunhuiChoujiang(Map<String, String> params) {
        SqlWhere where = base(new SqlWhere(), params)
                .like("prize", ParamUtil.q(params, "prize"))
                .dayRange("choujiangtime", ParamUtil.q(params, "choujiangtime1"), ParamUtil.q(params, "choujiangtime2"));
        gonggao(where, ParamUtil.q(params, "is_gonggao"));
        return page("cf2_lunhui_choujiang", where, " ORDER BY choujiangtime DESC, userid ASC, id DESC", params);
    }
}
