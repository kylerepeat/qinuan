package com.qinuan.demo.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 示例领域对象（演示聚合根写法）。
 *
 * <p>真实业务中这里只承载领域状态与业务规则，不出现任何 Web/持久化注解；
 * 脚手架用内存数据演示，后续落库时由 infrastructure 层的 DO 与本对象互转。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemoItem {

    /** 业务 ID（应用侧生成，呼应技术方案 7.4.1 全局唯一 BIGINT）。 */
    private Long id;

    /** 名称。 */
    private String name;

    /** 分类。 */
    private String category;

    /** 备注。 */
    private String remark;
}
