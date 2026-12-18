package com.yuxi.ich.common.query;

/**
 * 分页查询基类。
 *
 * <p>所有列表查询 DTO 继承该类，即可获得统一的分页与排序参数：
 * <pre>
 * GET /api/project/list?pageNum=1&amp;pageSize=10&amp;sortField=announce_year&amp;sortOrder=desc
 * </pre>
 * 前端无需在每个接口单独处理分页参数。
 */
public class BaseQuery {

    /** 每页条数上限，防止一次拉取过多数据 */
    public static final int MAX_PAGE_SIZE = 100;
    /** 默认每页条数 */
    public static final long DEFAULT_PAGE_SIZE = 10L;
    /** 页码上限，防止超大页码触发深分页与 offset 整数溢出 */
    public static final long MAX_PAGE_NUM = 100_000L;

    /** 页码，从 1 开始 */
    private Long pageNum = 1L;
    /** 每页条数，默认 10 */
    private Long pageSize = DEFAULT_PAGE_SIZE;
    /** 排序字段（数据库列名，snake_case） */
    private String sortField;
    /** 排序方向：asc / desc */
    private String sortOrder = "desc";

    /** 规范化页码：小于 1 归一为 1，最大不超过 MAX_PAGE_NUM */
    public static long normalizePageNum(long pageNum) {
        if (pageNum < 1) {
            return 1L;
        }
        return Math.min(pageNum, MAX_PAGE_NUM);
    }

    /** 规范化每页条数：小于 1 归一为默认 10，最大不超过 MAX_PAGE_SIZE(100) */
    public static long normalizePageSize(long pageSize) {
        if (pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    /** 基于已规范化的页码与页大小安全计算 offset，杜绝负数和乘法溢出 */
    public static long safeOffset(long pageNum, long pageSize) {
        long safeNum = normalizePageNum(pageNum);
        long safeSize = normalizePageSize(pageSize);
        return (safeNum - 1L) * safeSize;
    }

    /** 规范化 TopN / limit 参数 */
    public static int normalizeLimit(int limit, int defaultLimit, int maxLimit) {
        if (limit <= 0) {
            return defaultLimit;
        }
        return Math.min(limit, maxLimit);
    }

    public Long getPageNum() {
        return pageNum == null ? 1L : normalizePageNum(pageNum);
    }

    public void setPageNum(Long pageNum) {
        this.pageNum = pageNum;
    }

    public Long getPageSize() {
        return pageSize == null ? DEFAULT_PAGE_SIZE : normalizePageSize(pageSize);
    }

    public void setPageSize(Long pageSize) {
        this.pageSize = pageSize;
    }

    public String getSortField() {
        return sortField;
    }

    public void setSortField(String sortField) {
        this.sortField = sortField;
    }

    public String getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(String sortOrder) {
        this.sortOrder = sortOrder;
    }

    /** 是否升序 */
    public boolean isAsc() {
        return "asc".equalsIgnoreCase(sortOrder);
    }
}
