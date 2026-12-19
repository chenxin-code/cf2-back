package com.cf.common;

import java.util.List;
import java.util.Map;

/**
 * 分页查询的统一返回结构。
 *
 * <p>列表接口（如“我的翻牌记录”）一般会带 page 参数，返回：</p>
 * <pre>
 * {
 *   "list": [ 当前页的数据行... ],
 *   "total": 37,          // 符合条件的总记录数
 *   "page": 1,            // 当前页码（从 1 开始）
 *   "pageSize": 10,       // 每页多少条
 *   "totalPages": 4       // 总页数
 * }
 * </pre>
 *
 * <p>为什么用 Map 表示一行数据？因为 Database 里查出来的列名就是 key，
 * 例如 {"id":1, "username":"张三"}，和数据库表格一一对应，最直观。</p>
 */
public class PageResult {

    /** 当前页的数据 */
    private List<Map<String, Object>> list;

    /** 符合条件的总条数 */
    private long total;

    /** 当前页码 */
    private int page;

    /** 每页条数 */
    private int pageSize;

    /** 总页数 */
    private int totalPages;

    public PageResult() {
    }

    public PageResult(List<Map<String, Object>> list, long total, int page, int pageSize) {
        this.list = list;
        this.total = total;
        this.page = page;
        this.pageSize = pageSize;
        // 向上取整计算总页数，例如 total=21, pageSize=10 → 3 页
        this.totalPages = (int) ((total + pageSize - 1) / pageSize);
    }

    public List<Map<String, Object>> getList() {
        return list;
    }

    public void setList(List<Map<String, Object>> list) {
        this.list = list;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }
}
