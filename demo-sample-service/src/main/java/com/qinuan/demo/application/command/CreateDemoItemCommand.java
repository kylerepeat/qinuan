package com.qinuan.demo.application.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建示例资源命令（入参）。
 *
 * <p>承载 Bean Validation 约束，Controller 用 {@code @Valid} 触发校验，
 * 校验失败由 qinuan-common 的全局异常处理器统一转成 SYS-400 标准响应。
 */
@Data
public class CreateDemoItemCommand {

    @NotBlank(message = "名称不能为空")
    @Size(max = 64, message = "名称长度不能超过 64")
    private String name;

    @Size(max = 32, message = "分类长度不能超过 32")
    private String category;

    @Size(max = 255, message = "备注长度不能超过 255")
    private String remark;
}
