package com.qinuan.demo.interfaces.controller;

import com.qinuan.common.response.R;
import com.qinuan.demo.application.dto.DemoItemVO;
import com.qinuan.demo.application.service.DemoItemAppService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部服务接口示例（技术方案 8.1.3：/internal/ 前缀，8.2 内部接口规范）。
 *
 * <p>供其他微服务通过 OpenFeign 调用，返回结构与外部接口保持一致（code/message/data）。
 * 网关层会在后续网关服务中限制 /internal/** 不对外暴露。
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/demo")
public class DemoInternalController {

    private final DemoItemAppService demoItemAppService;

    /**
     * 内部查询示例：按 ID 获取资源。
     */
    @GetMapping("/items/{id}")
    public R<DemoItemVO> queryItem(@PathVariable Long id) {
        return R.ok(demoItemAppService.getById(id));
    }
}
