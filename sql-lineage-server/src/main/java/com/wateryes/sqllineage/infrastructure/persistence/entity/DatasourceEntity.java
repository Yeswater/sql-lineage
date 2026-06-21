package com.wateryes.sqllineage.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 数据源实体
 *
 * @author wateryes
 */
@TableName("datasource")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DatasourceEntity {

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 数据源名称 */
    private String name;

    /** 类型: PostgreSQL / MySQL / ClickHouse */
    private String type;

    /** 连接地址 */
    private String host;

    /** 端口 */
    private Integer port;

    /** 数据库名 */
    @TableField("database_name")
    private String databaseName;

    /** 连接用户名 */
    private String username;

    /** 连接密码（加密存储） */
    private String password;

    /** 状态: ONLINE / OFFLINE / ERROR */
    private String status;

    /** 最后同步时间 */
    @TableField("last_sync_at")
    private LocalDateTime lastSyncAt;

    /** 扩展连接属性 JSON（如 ssl=true, charset=utf8） */
    @TableField("properties_json")
    private String propertiesJson;

    /** 创建人用户 ID */
    @TableField("create_by")
    private Long createBy;

    /** 所属部门 ID */
    @TableField("dept_id")
    private Long deptId;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
