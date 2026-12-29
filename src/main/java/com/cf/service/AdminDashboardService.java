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
        result.put("depotCount", depotItems == null ? 0L : depotItems); // 仓库武器总件数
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
        // 最近 5 条中奖公告（让首页有点“动态”内容）。
        // 后台首页复用前台的 GonggaoPanel，头像可点击查看该用户的游戏仓库，因此必须带出 userid 和 head。
        result.put("recentZhanbuGonggao", jdbc.queryForList(
                "SELECT f.id, f.userid, f.username, f.fanpai, f.fanpaitime, u.head FROM cf2_zhanbu_fanpai f "
                        + "LEFT JOIN cf2_user u ON f.userid = u.userid "
                        + "WHERE f.is_gonggao = 1 ORDER BY f.fanpaitime DESC, f.id DESC LIMIT 5", map()));
        result.put("recentGuagualeGonggao", jdbc.queryForList(
                "SELECT g.id, g.userid, g.username, g.guaka, g.guakatime, u.head FROM cf2_guaguale_guaka g "
                        + "LEFT JOIN cf2_user u ON g.userid = u.userid "
                        + "WHERE g.is_gonggao = 1 ORDER BY g.guakatime DESC, g.id DESC LIMIT 5", map()));
        result.put("recentBaoxiangGonggao", jdbc.queryForList(
                "SELECT k.id, k.userid, k.username, k.kaixiang, k.kaixiangtime, u.head FROM cf2_shengcaibaoxiang_kaixiang k "
                        + "LEFT JOIN cf2_user u ON k.userid = u.userid "
                        + "WHERE k.is_gonggao = 1 ORDER BY k.kaixiangtime DESC, k.id DESC LIMIT 5", map()));
        result.put("recentLunhuiGonggao", jdbc.queryForList(
                "SELECT c.id, c.userid, c.username, c.prize, c.choujiangtime, u.head FROM cf2_lunhui_choujiang c "
                        + "LEFT JOIN cf2_user u ON c.userid = u.userid "
                        + "WHERE c.is_gonggao = 1 ORDER BY c.choujiangtime DESC, c.id DESC LIMIT 5", map()));
        return result;
    }
}
