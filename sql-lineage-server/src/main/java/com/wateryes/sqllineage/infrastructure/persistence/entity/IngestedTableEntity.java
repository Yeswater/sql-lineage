package com.wateryes.sqllineage.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * 基线元数据表——存储从数据库导入的存量表/视图定义
 * <p>
 * 作为 AI 血缘分析的上文，让 AI 能够精确推导字段级依赖。
 * 与 LineageTableNodeEntity（分析结果）物理分离，职责清晰。
 *
 * @author wateryes
 */
@Entity
@Table(name = "ingested_table")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IngestedTableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 表名 */
    @Column(name = "table_name", length = 255, nullable = false)
    private String tableName;

    /** 别名 */
    @Column(length = 255)
    private String alias;

    /** 表类型：TABLE / VIEW / MATERIALIZED_VIEW */
    @Column(name = "table_type", length = 50, nullable = false)
    @Builder.Default
    private String tableType = "TABLE";

    /** 列定义 JSON：[{"name":"a","type":"int","comment":"..."}] */
    @Column(columnDefinition = "TEXT", nullable = false)
    private String columns;

    /** 来源描述：手动导入 / 数据库连接 */
    @Column(length = 255)
    private String source;

    /** 模式名（如 public、dbo） */
    @Column(length = 128)
    private String schemaName;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
