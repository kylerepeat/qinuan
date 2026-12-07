package com.qinuan.demo.infrastructure.repository;

import com.qinuan.common.page.PageRequest;
import com.qinuan.demo.domain.model.DemoItem;
import com.qinuan.demo.domain.repository.DemoItemRepository;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

/**
 * 内存版仓储实现。
 *
 * <p>脚手架用于在无数据库时演示完整调用链与统一响应；真实业务服务在此包下提供
 * 基于 MyBatis Mapper 的实现，领域层接口保持不变即可平滑替换（DDD 依赖倒置）。
 */
@Repository
public class InMemoryDemoItemRepository implements DemoItemRepository {

    private final ConcurrentMap<Long, DemoItem> store = new ConcurrentHashMap<>();

    @Override
    public DemoItem save(DemoItem item) {
        store.put(item.getId(), item);
        return item;
    }

    @Override
    public Optional<DemoItem> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsByName(String name) {
        return store.values().stream().anyMatch(item -> item.getName().equals(name));
    }

    @Override
    public List<DemoItem> findPage(PageRequest pageRequest, String category) {
        return store.values().stream()
                .filter(item -> category == null || category.isBlank() || category.equals(item.getCategory()))
                .sorted(Comparator.comparing(DemoItem::getId))
                .skip(pageRequest.offset())
                .limit(pageRequest.safePageSize())
                .collect(Collectors.toList());
    }

    @Override
    public long count(String category) {
        return store.values().stream()
                .filter(item -> category == null || category.isBlank() || category.equals(item.getCategory()))
                .count();
    }
}
