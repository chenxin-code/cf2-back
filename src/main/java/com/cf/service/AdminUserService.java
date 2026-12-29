package com.cf.service;

import com.cf.common.BizException;
import com.cf.common.DbHelper;
import com.cf.common.PageResult;
import com.cf.common.ParamUtil;
import com.cf.common.SqlWhere;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 后台管理：用户列表 / 权限开关 / 游戏仓库 / 占卜、刮刮乐、生财宝箱、轮回抽奖的用户汇总列表。
 *
 * <p>每个查询方法的参数 params 就是前端 GET 请求携带的查询条件（Map 的 key 是参数名）。
 * 条件为空或者选了“全部”时就不参与过滤，这样一套接口就能支持任意条件组合。</p>
 */
@Service
public class AdminUserService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    @Autowired
    private DbHelper dbHelper;

    @Autowired
    private UserService userService;

    /**
     * 用户列表（分页），支持按用户名模糊、用户ID、三种权限状态、注册时间段筛选。
     *
     * <p>排序：默认按注册时间倒序（最新注册的在前）；前端点「武器总数」「累计获得QB」或「点赞次数」表头时，
     * 传 sortBy=total / leijihuode_qb / dianzancount 与 sortOrder=asc / desc 走后端排序。
     * 字段名和排序方向都走白名单，避免把前端参数直接拼进 SQL；相同值再按 userid 倒序保证分页稳定。</p>
     */
    public PageResult users(Map<String, String> params) {
        SqlWhere where = new SqlWhere()
                .like("username", ParamUtil.q(params, "username"))
                .eq("userid", ParamUtil.qInt(params, "userid"));

        // 权限筛选：允许 → 1，禁止 → 0，全部或其他值 → 不过滤
        applyRootFilter(where, "loginroot", ParamUtil.q(params, "loginroot"));
        applyRootFilter(where, "dianzanroot", ParamUtil.q(params, "dianzanroot"));
        applyRootFilter(where, "chatroot", ParamUtil.q(params, "chatroot"));

        // 注册时间段
        where.dayRange("registertime", ParamUtil.q(params, "registertime1"), ParamUtil.q(params, "registertime2"));

        // 后端排序白名单：只允许这三列（total 是下面子查询算出的别名），方向只允许 asc / desc
        String sortBy = ParamUtil.q(params, "sortBy");
        String orderBy = " ORDER BY registertime DESC, userid DESC";
        if ("total".equals(sortBy) || "leijihuode_qb".equals(sortBy) || "dianzancount".equals(sortBy)) {
            String direction = "asc".equalsIgnoreCase(ParamUtil.q(params, "sortOrder")) ? "ASC" : "DESC";
            orderBy = " ORDER BY " + sortBy + " " + direction + ", userid DESC";
        }

        // 武器总数 = cf2_depot 里该用户所有武器的 count 之和（与后台“仓库信息”页口径一致）。
        // 注意：不查询 password 字段（密码哈希不需要给前端看）
        String columns = "userid, username, showpassword, "
                + "(SELECT COALESCE(SUM(d.count), 0) FROM cf2_depot d WHERE d.userid = cf2_user.userid) AS total, "
                + "head, qb, cfdian, leijihuode_qb, dianzancount, "
                + "lastdianzantime, loginroot, dianzanroot, chatroot, registertime";
        return dbHelper.queryPage(
                "SELECT " + columns + " FROM cf2_user" + where.sql(),
                "SELECT COUNT(*) FROM cf2_user" + where.sql(),
                orderBy,
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));
    }

    /** 权限筛选的公共写法：允许→1，禁止→0，其它情况不过滤 */
    private void applyRootFilter(SqlWhere where, String column, String value) {
        if ("允许".equals(value)) {
            where.eq(column, 1);
        } else if ("禁止".equals(value)) {
            where.eq(column, 0);
        }
    }

    /**
     * 切换某个用户的权限开关（登录权限 loginroot / 点赞权限 dianzanroot / 聊天权限 chatroot）。
     * 老项目的行为是“翻转”：原来 1 就改成 0，原来 0 就改成 1。
     *
     * @param userid 用户 ID
     * @param field  要修改的字段名，只允许三个固定值（白名单）
     * @return "修改成功"
     */
    @Transactional
    public String toggleRoot(Integer userid, String field) {
        // 1. 字段白名单校验：字段名要拼进 SQL，绝不能相信前端传来的任意字符串
        if (!"loginroot".equals(field) && !"dianzanroot".equals(field) && !"chatroot".equals(field)) {
            throw new BizException("非法操作");
        }
        if (userid == null) {
            throw new BizException("修改失败");
        }

        // 2. 查出当前值
        List<Integer> rows = jdbc.queryForList(
                "SELECT " + field + " FROM cf2_user WHERE userid = :userid",
                map("userid", userid), Integer.class);
        if (rows.isEmpty() || rows.get(0) == null) {
            throw new BizException("修改失败");
        }

        // 3. 翻转：1 → 0，0 → 1
        int next = rows.get(0).intValue() == 1 ? 0 : 1;
        int updated = jdbc.update("UPDATE cf2_user SET " + field + " = :next WHERE userid = :userid",
                map("next", next, "userid", userid));
        if (updated <= 0) {
            throw new BizException("修改失败");
        }
        return "修改成功";
    }

    // =====================================================================
    // 仓库列表 / 占卜列表 / 刮刮乐列表 / 生财宝箱列表
    // =====================================================================

    /**
     * 仓库列表（分页）：列出所有用户及其武器总件数。
     * 可按用户名（模糊）、用户ID（精确）、武器名称（模糊，筛选拥有该武器的用户）筛选，按用户ID倒序。
     */
    public PageResult depots(Map<String, String> params) {
        SqlWhere where = new SqlWhere()
                .like("u.username", ParamUtil.q(params, "username"))
                .eq("u.userid", ParamUtil.qInt(params, "userid"));

        // 武器名称筛选：只要仓库里有任意一件数量大于 0 的武器名称包含关键词，就算命中
        String item = ParamUtil.q(params, "item");
        if (ParamUtil.hasText(item)) {
            where.raw("EXISTS (SELECT 1 FROM cf2_depot d WHERE d.userid = u.userid AND d.count > 0 "
                            + "AND d.item LIKE :itemKw)",
                    map("itemKw", "%" + item + "%"));
        }

        String from = " FROM cf2_user u";
        return dbHelper.queryPage(
                "SELECT u.userid, u.username, "
                        + "(SELECT COALESCE(SUM(d.count), 0) FROM cf2_depot d WHERE d.userid = u.userid) AS total"
                        + from + where.sql(),
                "SELECT COUNT(*)" + from + where.sql(),
                " ORDER BY u.userid DESC",
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));
    }

    /** 查看某个用户的完整仓库数据（后台“查看仓库”弹窗用，格式和前台 /api/depot/me 一样） */
    public Map<String, Object> depot(Integer userid) {
        if (userid == null) {
            throw new BizException("请指定用户");
        }
        return userService.getDepot(userid);
    }

    /** 占卜信息列表（分页）：可按用户名、用户ID、是否中过奖（zhongjiang_count 是否大于 0）筛选，按用户ID倒序 */
    public PageResult zhanbuList(Map<String, String> params) {
        SqlWhere where = new SqlWhere()
                .like("username", ParamUtil.q(params, "username"))
                .eq("userid", ParamUtil.qInt(params, "userid"));
        applyZhongjiangFilter(where, ParamUtil.q(params, "is_zhongjiang"));
        return dbHelper.queryPage(
                "SELECT * FROM cf2_zhanbu" + where.sql(),
                "SELECT COUNT(*) FROM cf2_zhanbu" + where.sql(),
                " ORDER BY userid DESC",
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));
    }

    /** 刮刮乐信息列表（分页）：可按用户名、用户ID筛选，按用户ID倒序 */
    public PageResult guagualeList(Map<String, String> params) {
        SqlWhere where = new SqlWhere()
                .like("username", ParamUtil.q(params, "username"))
                .eq("userid", ParamUtil.qInt(params, "userid"));
        return dbHelper.queryPage(
                "SELECT * FROM cf2_guaguale" + where.sql(),
                "SELECT COUNT(*) FROM cf2_guaguale" + where.sql(),
                " ORDER BY userid DESC",
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));
    }

    /** 生财宝箱信息列表（分页）：可按用户名、用户ID、是否中过奖筛选，按用户ID倒序 */
    public PageResult baoxiangList(Map<String, String> params) {
        SqlWhere where = new SqlWhere()
                .like("username", ParamUtil.q(params, "username"))
                .eq("userid", ParamUtil.qInt(params, "userid"));
        applyZhongjiangFilter(where, ParamUtil.q(params, "is_zhongjiang"));
        return dbHelper.queryPage(
                "SELECT * FROM cf2_shengcaibaoxiang" + where.sql(),
                "SELECT COUNT(*) FROM cf2_shengcaibaoxiang" + where.sql(),
                " ORDER BY userid DESC",
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));
    }

    /** 是否中奖筛选：有中奖 → zhongjiang_count <> 0，无中奖 → zhongjiang_count = 0 */
    private void applyZhongjiangFilter(SqlWhere where, String value) {
        if ("有中奖".equals(value)) {
            where.raw("zhongjiang_count <> 0", null);
        } else if ("无中奖".equals(value)) {
            where.raw("zhongjiang_count = 0", null);
        }
    }

    /** 轮回抽奖信息列表（分页）：可按用户名、用户ID、本轮状态（进行中/已抽完）筛选，按用户ID倒序 */
    public PageResult lunhuiList(Map<String, String> params) {
        SqlWhere where = new SqlWhere()
                .like("username", ParamUtil.q(params, "username"))
                .eq("userid", ParamUtil.qInt(params, "userid"));
        String status = ParamUtil.q(params, "status");
        if ("进行中".equals(status)) {
            where.raw("draw_count < 16", null);
        } else if ("已抽完".equals(status)) {
            where.raw("draw_count >= 16", null);
        }
        return dbHelper.queryPage(
                "SELECT * FROM cf2_lunhui" + where.sql(),
                "SELECT COUNT(*) FROM cf2_lunhui" + where.sql(),
                " ORDER BY userid DESC",
                where.params(),
                ParamUtil.qInt(params, "page"),
                ParamUtil.qInt(params, "pageSize"));
    }
}
