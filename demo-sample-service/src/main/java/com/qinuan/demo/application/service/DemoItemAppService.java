package com.qinuan.demo.application.service;

import com.qinuan.common.page.PageResult;
import com.qinuan.demo.application.command.CreateDemoItemCommand;
import com.qinuan.demo.application.dto.DemoItemVO;
import com.qinuan.demo.application.query.DemoItemPageQuery;
import com.qinuan.demo.domain.model.DemoItem;
import com.qinuan.demo.domain.repository.DemoItemRepository;
import com.qinuan.demo.domain.service.DemoItemDomainService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 示例应用服务：编排领域对象与仓储，定义事务边界（技术方案 4.3.4：事务不放 Controller）。
 *
 * <p>负责 DTO/命令与领域对象之间的转换，不承载具体业务规则（规则下沉领域服务）。
 */
@Service
@RequiredArgsConstructor
public class DemoItemAppService {

    private final DemoItemDomainService demoItemDomainService;
    private final DemoItemRepository demoItemRepository;

    /**
     * 创建资源。
     */
    @Transactional(rollbackFor = Exception.class)
    public DemoItemVO create(CreateDemoItemCommand command) {
        DemoItem created = demoItemDomainService.create(
                command.getName(), command.getCategory(), command.getRemark());
        return DemoItemVO.from(created);
    }

    /**
     * 查询详情。
     */
    @Transactional(readOnly = true)
    public DemoItemVO getById(Long id) {
        return DemoItemVO.from(demoItemDomainService.requireById(id));
    }

    /**
     * 分页查询。
     */
    @Transactional(readOnly = true)
    public PageResult<DemoItemVO> page(DemoItemPageQuery query) {
        List<DemoItem> items = demoItemRepository.findPage(query, query.getCategory());
        long total = demoItemRepository.count(query.getCategory());
        List<DemoItemVO> records = items.stream().map(DemoItemVO::from).collect(Collectors.toList());
        return PageResult.of(query.safePageNo(), query.safePageSize(), total, records);
    }
}
