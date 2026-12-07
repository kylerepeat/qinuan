package com.qinuan.common.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务表通用字段基类，对应技术方案 7.4.2 通用字段规范。
 *
 * <p>持久化对象（DO）可继承本类复用审计字段；金额、状态等业务字段由各领域实体自行定义。
 * 字段与库表约定保持一致：
 * <ul>
 *   <li>id：应用侧生成的全局唯一 BIGINT 业务 ID（7.4.1，不依赖数据库自增）；</li>
 *   <li>createdAt / updatedAt：DATETIME(3) 毫秒级时间；</li>
 *   <li>createdBy / updatedBy：创建人/修改人或来源；</li>
 *   <li>isDeleted：逻辑删除标记；</li>
 *   <li>version：乐观锁版本号，余额/状态竞争场景使用。</li>
 * </ul>
 */
@Data
public abstract class BaseEntity {

    /** 主键，应用侧生成的全局唯一业务 ID。 */
    private Long id;

    /** 创建时间。 */
    private LocalDateTime createdAt;

    /** 更新时间。 */
    private LocalDateTime updatedAt;

    /** 创建人或创建来源。 */
    private String createdBy;

    /** 最后修改人或修改来源。 */
    private String updatedBy;

    /** 逻辑删除标记：0 未删除，1 已删除。 */
    private Integer isDeleted;

    /** 乐观锁版本号。 */
    private Integer version;
}
