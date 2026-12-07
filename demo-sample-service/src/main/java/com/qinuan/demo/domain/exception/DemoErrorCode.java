package com.qinuan.demo.domain.exception;

import com.qinuan.common.error.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 示例服务业务错误码（模块前缀 DEMO）。
 *
 * <p>演示技术方案 8.6.3 的分段编码：模块前缀 + 场景编号 + 错误序号。
 * 后续真实业务服务按所属模块选用 AUTH/MEMBER/ORDER/PAY/POINT 等前缀建枚举。
 */
@Getter
public enum DemoErrorCode implements ErrorCode {

    /** 资源不存在：演示 404 语义。 */
    ITEM_NOT_FOUND("DEMO-001", "示例资源不存在", HttpStatus.NOT_FOUND.value()),

    /** 业务规则冲突：演示 409 语义（如名称重复）。 */
    ITEM_NAME_DUPLICATED("DEMO-002", "示例资源名称已存在", HttpStatus.CONFLICT.value());

    private final String code;
    private final String message;
    private final int httpStatus;

    DemoErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }
}
