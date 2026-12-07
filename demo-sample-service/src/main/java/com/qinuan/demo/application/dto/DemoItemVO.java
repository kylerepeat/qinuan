package com.qinuan.demo.application.dto;

import com.qinuan.demo.domain.model.DemoItem;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 示例资源出参 DTO。
 *
 * <p>对外只暴露需要的字段，不直接外泄领域对象（技术方案 8.3.2 第 2 条）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemoItemVO {

    private Long id;
    private String name;
    private String category;
    private String remark;

    /**
     * 领域对象 -> 出参对象的装配方法。
     */
    public static DemoItemVO from(DemoItem item) {
        return DemoItemVO.builder()
                .id(item.getId())
                .name(item.getName())
                .category(item.getCategory())
                .remark(item.getRemark())
                .build();
    }
}
