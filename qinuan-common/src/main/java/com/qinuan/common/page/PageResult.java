package com.qinuan.common.page;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 统一分页返回结构。
 *
 * <p>对应技术方案 8.1.5：
 * <pre>
 * "data": { "pageNo": 1, "pageSize": 20, "total": 128, "records": [] }
 * </pre>
 *
 * @param <T> 列表元素类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    /** 当前页码。 */
    private Integer pageNo;

    /** 每页条数。 */
    private Integer pageSize;

    /** 总记录数。 */
    private Long total;

    /** 当前页数据。 */
    private List<T> records;

    /**
     * 组装分页结果。
     */
    public static <T> PageResult<T> of(int pageNo, int pageSize, long total, List<T> records) {
        return new PageResult<>(pageNo, pageSize, total, records == null ? Collections.emptyList() : records);
    }

    /**
     * 空结果。
     */
    public static <T> PageResult<T> empty(PageRequest request) {
        return new PageResult<>(request.safePageNo(), request.safePageSize(), 0L, Collections.emptyList());
    }

    /**
     * 元素类型转换：DO -> VO/DTO 时复用分页元数据，避免重复计算 total。
     */
    public <R> PageResult<R> map(Function<? super T, ? extends R> converter) {
        List<R> converted = this.records == null
                ? Collections.emptyList()
                : this.records.stream().map(converter).collect(Collectors.toList());
        return new PageResult<>(this.pageNo, this.pageSize, this.total, converted);
    }
}
