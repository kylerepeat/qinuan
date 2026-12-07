package com.qinuan.demo.domain.service;

import com.qinuan.common.exception.BizException;
import com.qinuan.demo.domain.exception.DemoErrorCode;
import com.qinuan.demo.domain.model.DemoItem;
import com.qinuan.demo.domain.repository.DemoItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 示例领域服务：承载与示例资源相关的领域规则。
 *
 * <p>领域服务只操作领域对象与仓储端口，不感知 Web 层；事务边界放在应用服务层。
 */
@Service
@RequiredArgsConstructor
public class DemoItemDomainService {

    private final DemoItemRepository demoItemRepository;

    /**
     * 内存自增 ID，仅用于脚手架演示；真实项目使用应用侧全局 ID 生成器（技术方案 7.4.1）。
     */
    private final AtomicLong idGenerator = new AtomicLong(1000);

    /**
     * 创建领域对象并执行名称唯一规则。
     */
    public DemoItem create(String name, String category, String remark) {
        if (demoItemRepository.existsByName(name)) {
            // 业务规则不满足时抛业务异常，由全局处理器映射为 DEMO-002 / 409
            throw new BizException(DemoErrorCode.ITEM_NAME_DUPLICATED);
        }
        DemoItem item = DemoItem.builder()
                .id(idGenerator.incrementAndGet())
                .name(name)
                .category(category)
                .remark(remark)
                .build();
        return demoItemRepository.save(item);
    }

    /**
     * 按 ID 加载，不存在则抛 DEMO-001 / 404。
     */
    public DemoItem requireById(Long id) {
        return demoItemRepository.findById(id)
                .orElseThrow(() -> new BizException(DemoErrorCode.ITEM_NOT_FOUND,
                        DemoErrorCode.ITEM_NOT_FOUND.getMessage() + ": id=" + id));
    }
}
