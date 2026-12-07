package com.qinuan.demo.interfaces.controller;

import com.qinuan.common.page.PageResult;
import com.qinuan.common.response.R;
import com.qinuan.demo.application.command.CreateDemoItemCommand;
import com.qinuan.demo.application.dto.DemoItemVO;
import com.qinuan.demo.application.query.DemoItemPageQuery;
import com.qinuan.demo.application.service.DemoItemAppService;
import com.qinuan.demo.infrastructure.config.DemoProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 示例接口（App 用户端前缀，技术方案 8.1.3）。
 *
 * <p>一个控制器覆盖脚手架要求的全部接口范式，后续业务服务照此分层编写：
 * <ol>
 *   <li>正常返回：{@link #getItem} / {@link #createItem}</li>
 *   <li>分页返回：{@link #pageItems}</li>
 *   <li>业务报错：{@link #getItem} 资源不存在时由全局处理器返回 DEMO-001/404；
 *       {@link #createItem} 名称重复返回 DEMO-002/409</li>
 *   <li>参数校验：{@link #createItem} 的 {@code @Valid} + {@link #getItem} 路径变量校验</li>
 *   <li>未捕获异常：{@link #unexpectedError} 抛裸异常，由全局处理器兜底为 SYS-500</li>
 * </ol>
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/app/v1/demo")
public class DemoController {

    private final DemoItemAppService demoItemAppService;
    private final DemoProperties demoProperties;

    /**
     * 场景 1：正常返回（单条详情）。
     * 路径变量带约束，id 非法时触发 ConstraintViolationException -> SYS-400。
     */
    @GetMapping("/items/{id}")
    public R<DemoItemVO> getItem(@PathVariable @Min(value = 1, message = "id 必须为正整数") Long id) {
        return R.ok(demoItemAppService.getById(id));
    }

    /**
     * 场景 2：分页返回，结构为 pageNo/pageSize/total/records。
     */
    @GetMapping("/items")
    public R<PageResult<DemoItemVO>> pageItems(DemoItemPageQuery query) {
        return R.ok(demoItemAppService.page(query));
    }

    /**
     * 场景 3：正常创建（@Valid 触发参数校验 -> SYS-400；名称重复 -> 业务异常 DEMO-002/409）。
     */
    @PostMapping("/items")
    public R<DemoItemVO> createItem(@Valid @RequestBody CreateDemoItemCommand command) {
        return R.ok(demoItemAppService.create(command));
    }

    /**
     * 场景 4：未捕获异常演示。
     * 抛出非 BizException 的运行时异常，验证全局兜底处理器返回 SYS-500 且不外泄堆栈。
     */
    @GetMapping("/errors/unexpected")
    public R<Void> unexpectedError() {
        throw new IllegalStateException("演示未捕获异常（该详细信息不应出现在响应中）");
    }

    /**
     * 配置中心下发验证：读取 qinuan.demo.* 配置。
     */
    @GetMapping("/config")
    public R<Map<String, Object>> configView() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("featureEnabled", demoProperties.isFeatureEnabled());
        view.put("maxPageSize", demoProperties.getMaxPageSize());
        view.put("welcomeMessage", demoProperties.getWelcomeMessage());
        return R.ok(view);
    }
}
