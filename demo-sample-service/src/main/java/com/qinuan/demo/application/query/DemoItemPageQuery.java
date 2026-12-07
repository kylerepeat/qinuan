package com.qinuan.demo.application.query;

import com.qinuan.common.page.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 示例资源分页查询对象。
 *
 * <p>继承 {@link PageRequest} 复用 pageNo/pageSize 与上限校验，
 * 再叠加本业务的筛选条件（category）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DemoItemPageQuery extends PageRequest {

    /** 按分类筛选（可选）。 */
    private String category;
}
