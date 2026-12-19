package com.cf.common;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 分页查询助手。
 *
 * <p>老项目的列表接口固定每页 10 条。这里封装了所有分页列表都要做的两件事：</p>
 * <ol>
 *   <li>先查一次 COUNT(*) 得到符合条件的总条数</li>
 *   <li>再用 LIMIT 取当前页的数据</li>
 * </ol>
 *
 * <p>SQL 里的参数一律用 :参数名 的形式（命名参数），比如
 * {@code SELECT * FROM cf2_dianzan WHERE userid = :userid}，
 * 对应的值放在一个 Map 里，框架会帮我们安全地填进去，不会被 SQL 注入。</p>
 */
@Component
public class DbHelper {

    private final NamedParameterJdbcTemplate jdbc;

    // 构造方法注入：Spring 会自动把配置好的 NamedParameterJdbcTemplate 传进来
    public DbHelper(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 执行一次分页查询。
     *
     * @param listSql  “查数据”的 SQL（SELECT 列 FROM 表 WHERE ...，不要带 ORDER BY / LIMIT）
     * @param countSql “查总数”的 SQL（SELECT COUNT(*) FROM 表 WHERE ...）
     * @param orderBy  排序片段，例如 " ORDER BY id DESC"（不要带 LIMIT）
     * @param params   命名参数
     * @param page     页码，从 1 开始（传 null 或小于 1 时按第 1 页处理）
     * @param pageSize 每页条数（传 null 时默认 10，最大 100）
     * @return 分页结果
     */
    public PageResult queryPage(String listSql, String countSql, String orderBy,
                                Map<String, Object> params, Integer page, Integer pageSize) {
        int p = (page == null || page < 1) ? 1 : page;
        int size = (pageSize == null || pageSize < 1) ? 10 : Math.min(pageSize, 100);

        Map<String, Object> safeParams = params == null
                ? new HashMap<String, Object>() : new HashMap<String, Object>(params);

        // 第一步：查总数
        Long totalObj = jdbc.queryForObject(countSql, safeParams, Long.class);
        long total = totalObj == null ? 0L : totalObj;

        // 第二步：查当前页的数据；total 为 0 时就不用再查一次了
        List<Map<String, Object>> list;
        if (total == 0) {
            list = Collections.emptyList();
        } else {
            // LIMIT 的两个参数：偏移量 = (页码-1) * 每页条数
            safeParams.put("__offset", (p - 1) * size);
            safeParams.put("__size", size);
            String sql = listSql + (orderBy == null ? "" : orderBy) + " LIMIT :__offset, :__size";
            list = jdbc.queryForList(sql, safeParams);
        }
        return new PageResult(list, total, p, size);
    }
}
