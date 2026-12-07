package com.qinuan.demo.domain.repository;

import com.qinuan.common.page.PageRequest;
import com.qinuan.demo.domain.model.DemoItem;

import java.util.List;
import java.util.Optional;

/**
 * 示例资源仓储端口（领域层定义、基础设施层实现）。
 *
 * <p>体现 DDD 依赖倒置：领域层不依赖 MyBatis/JPA，只声明需要的持久化能力，
 * 真实项目中由 infrastructure 层的 Mapper/Repository 实现本接口。
 */
public interface DemoItemRepository {

    /**
     * 保存（新增）。
     */
    DemoItem save(DemoItem item);

    /**
     * 按 ID 查询。
     */
    Optional<DemoItem> findById(Long id);

    /**
     * 名称是否已存在（用于业务唯一性校验）。
     */
    boolean existsByName(String name);

    /**
     * 分页查询。
     */
    List<DemoItem> findPage(PageRequest pageRequest, String category);

    /**
     * 满足筛选条件的总数。
     */
    long count(String category);
}
