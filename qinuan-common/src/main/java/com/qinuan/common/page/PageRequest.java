package com.qinuan.common.page;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一分页查询入参。
 *
 * <p>对应技术方案 8.1.5：分页查询统一使用 {@code pageNo、pageSize} 结构。
 * 业务列表查询的 Query 对象可继承本类复用分页字段，并叠加自己的筛选条件。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageRequest {

    /** 默认页码。 */
    public static final int DEFAULT_PAGE_NO = 1;

    /** 默认每页条数。 */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** 最大每页条数，防止一次性拉取超大数据集（技术方案 8.1.5 第 5 条）。 */
    public static final int MAX_PAGE_SIZE = 100;

    /** 页码，从 1 开始。 */
    @Min(value = 1, message = "pageNo 不能小于 1")
    private Integer pageNo = DEFAULT_PAGE_NO;

    /** 每页条数，1 ~ 100。 */
    @Min(value = 1, message = "pageSize 不能小于 1")
    @Max(value = MAX_PAGE_SIZE, message = "pageSize 不能超过 100")
    private Integer pageSize = DEFAULT_PAGE_SIZE;

    /**
     * 计算 SQL offset（MySQL LIMIT 偏移量）。
     */
    public long offset() {
        int safePageNo = pageNo == null || pageNo < 1 ? DEFAULT_PAGE_NO : pageNo;
        int safePageSize = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return (long) (safePageNo - 1) * safePageSize;
    }

    /**
     * 归一化后的每页条数，避免 null 透传到 SQL。
     */
    public int safePageSize() {
        return (pageSize == null || pageSize < 1) ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }

    /**
     * 归一化后的页码。
     */
    public int safePageNo() {
        return (pageNo == null || pageNo < 1) ? DEFAULT_PAGE_NO : pageNo;
    }
}
