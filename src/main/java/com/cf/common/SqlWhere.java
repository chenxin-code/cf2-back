package com.cf.common;

import java.util.HashMap;
import java.util.Map;

/**
 * 拼装动态查询条件的小工具（给后台的“筛选查询”用）。
 *
 * <p>后台很多列表要按“用户名模糊搜索、用户ID精确匹配、时间段”等条件组合查询。
 * 如果直接拼字符串，很容易写出 SQL 注入漏洞；这里把所有条件都做成
 * “SQL 片段 + 占位符参数”成对出现，值统一放到 params 里，由
 * NamedParameterJdbcTemplate 安全地填充到 :参数名 的位置。</p>
 *
 * <p>用法示例：</p>
 * <pre>
 * SqlWhere where = new SqlWhere()
 *         .like("username", username)
 *         .eq("userid", userid)
 *         .between("buytime", startTime, endTime);
 * jdbc.queryForList("SELECT * FROM cf2_goods_buy" + where.sql(), where.params());
 * </pre>
 * 生成的 SQL 是：SELECT * FROM cf2_goods_buy WHERE 1=1 AND username LIKE :p1 AND userid = :p2 ...
 *
 * <p>注意：col（列名）必须是代码里写死的常量，不能来自用户输入。</p>
 */
public class SqlWhere {

    /** 条件片段，始终以 WHERE 1=1 开头，后面每个条件用 AND 拼接 */
    private final StringBuilder sql = new StringBuilder(" WHERE 1=1");

    /** 占位符对应的真实参数值 */
    private final Map<String, Object> params = new HashMap<String, Object>();

    /** 自动生成参数名：p1、p2、p3... 避免重名 */
    private int counter = 0;

    private String nextKey() {
        counter++;
        return "p" + counter;
    }

    /** 等于：col = 值（值为 null 或空串时忽略这个条件） */
    public SqlWhere eq(String col, Object val) {
        if (val == null) {
            return this;
        }
        if (val instanceof String && ((String) val).isEmpty()) {
            return this;
        }
        String key = nextKey();
        sql.append(" AND ").append(col).append(" = :").append(key);
        params.put(key, val);
        return this;
    }

    /** 模糊匹配：col LIKE '%值%'（值为空时忽略这个条件） */
    public SqlWhere like(String col, String val) {
        if (!ParamUtil.hasText(val)) {
            return this;
        }
        String key = nextKey();
        sql.append(" AND ").append(col).append(" LIKE :").append(key);
        params.put(key, "%" + val + "%");
        return this;
    }

    /** 大于等于：col >= 值 */
    public SqlWhere gte(String col, Object val) {
        if (val == null) {
            return this;
        }
        String key = nextKey();
        sql.append(" AND ").append(col).append(" >= :").append(key);
        params.put(key, val);
        return this;
    }

    /** 小于等于：col <= 值 */
    public SqlWhere lte(String col, Object val) {
        if (val == null) {
            return this;
        }
        String key = nextKey();
        sql.append(" AND ").append(col).append(" <= :").append(key);
        params.put(key, val);
        return this;
    }

    /**
     * 时间段筛选：同时兼容“只填开始日期 / 只填结束日期 / 两个都填”。
     *
     * @param col      时间列名
     * @param startDay 开始日期 "yyyy-MM-dd"（可为空）
     * @param endDay   结束日期 "yyyy-MM-dd"（可为空）
     */
    public SqlWhere dayRange(String col, String startDay, String endDay) {
        Integer start = TimeUtil.parseDay(startDay, false); // 当天 00:00:00
        Integer end = TimeUtil.parseDay(endDay, true);      // 当天 23:59:59
        if (start != null) {
            gte(col, start);
        }
        if (end != null) {
            lte(col, end);
        }
        return this;
    }

    /** 自定义条件片段（自己写 SQL 片段和参数名），例如 "EXISTS (SELECT 1 FROM cf2_depot d WHERE ...)" */
    public SqlWhere raw(String condition, Map<String, Object> extraParams) {
        sql.append(" AND (").append(condition).append(")");
        if (extraParams != null) {
            params.putAll(extraParams);
        }
        return this;
    }

    /** 取拼接好的 WHERE 片段（以 " WHERE 1=1" 开头） */
    public String sql() {
        return sql.toString();
    }

    /** 取占位符参数表 */
    public Map<String, Object> params() {
        return params;
    }
}
