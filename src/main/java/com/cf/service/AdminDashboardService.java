package com.cf.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 后台首页（数据概览）业务：统计各张表的数据量，给管理员一个全站概况。
 */
@Service
public class AdminDashboardService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    /** 查一张表的记录数（table 由本类写死的常量传入） */
    private long count(String table) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM " + table, map(), Long.class);
        return n == null ? 0L : n;
    }

    /** 后台首页需要的全部统计数据 */
    public Map<String, Object> dashboard() {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        // 基础数据
        result.put("userCount", count("cf2_user"));                 // 注册用户数
        Long depotItems = jdbc.queryForObject(
                "SELECT COALESCE(SUM(count), 0) FROM cf2_depot", map(), Long.class);
        result.put("depotCount", depotItems == null ? 0L : depotItems); // 仓库道具总件数
        result.put("goodsCount", count("cf2_goods"));               // 商品种类数
        Long stock = jdbc.queryForObject(
                "SELECT COALESCE(SUM(number), 0) FROM cf2_goods", map(), Long.class);
        result.put("goodsStock", stock == null ? 0L : stock);      // 商品库存总数
        // 互动数据
        result.put("dianzanCount", count("cf2_dianzan"));           // 点赞记录数
        result.put("chatCount", count("cf2_chat"));                 // 聊天消息数
        result.put("goodsBuyCount", count("cf2_goods_buy"));        // 商城购买记录数
        // 活动数据
        result.put("zhanbuFanpaiCount", count("cf2_zhanbu_fanpai"));              // 占卜翻牌次数
        Long zhanbuWin = jdbc.queryForObject(
                "SELECT COALESCE(SUM(zhongjiang_count), 0) FROM cf2_zhanbu", map(), Long.class);
        result.put("zhanbuWinCount", zhanbuWin == null ? 0L : zhanbuWin);        // 占卜中奖总次数
        result.put("guagualeGuakaCount", count("cf2_guaguale_guaka"));            // 刮刮乐刮卡次数
        result.put("baoxiangKaixiangCount", count("cf2_shengcaibaoxiang_kaixiang")); // 宝箱开箱次数
        result.put("lunhuiChoujiangCount", count("cf2_lunhui_choujiang"));        // 轮回抽奖次数
        // 最近 5 条中奖公告（让首页有点“动态”内容）
        result.put("recentZhanbuGonggao", jdbc.queryForList(
                "SELECT id, username, fanpai, fanpaitime FROM cf2_zhanbu_fanpai "
                        + "WHERE is_gonggao = 1 ORDER BY fanpaitime DESC, id DESC LIMIT 5", map()));
        result.put("recentGuagualeGonggao", jdbc.queryForList(
                "SELECT id, username, guaka, guakatime FROM cf2_guaguale_guaka "
                        + "WHERE is_gonggao = 1 ORDER BY guakatime DESC, id DESC LIMIT 5", map()));
        result.put("recentBaoxiangGonggao", jdbc.queryForList(
                "SELECT id, username, kaixiang, kaixiangtime FROM cf2_shengcaibaoxiang_kaixiang "
                        + "WHERE is_gonggao = 1 ORDER BY kaixiangtime DESC, id DESC LIMIT 5", map()));
        result.put("recentLunhuiGonggao", jdbc.queryForList(
                "SELECT id, username, prize, choujiangtime FROM cf2_lunhui_choujiang "
                        + "WHERE is_gonggao = 1 ORDER BY choujiangtime DESC, id DESC LIMIT 5", map()));
        return result;
    }
}
