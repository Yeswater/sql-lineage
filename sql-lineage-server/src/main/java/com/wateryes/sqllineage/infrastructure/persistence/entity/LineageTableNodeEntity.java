package com.wateryes.sqllineage.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "lineage_table_node")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineageTableNodeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "analysis_id", nullable = false)
    private Long analysisId;

    @Column(name = "table_name", length = 255, nullable = false)
    private String tableName;

    @Column(length = 255)
    private String alias;

    @Column(name = "node_type", length = 50, nullable = false)
    private String nodeType;

    @Column(columnDefinition = "TEXT")
    private String columns;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
