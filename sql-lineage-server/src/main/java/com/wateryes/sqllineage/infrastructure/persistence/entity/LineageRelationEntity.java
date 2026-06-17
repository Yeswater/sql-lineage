package com.wateryes.sqllineage.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "lineage_relation")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineageRelationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "analysis_id", nullable = false)
    private Long analysisId;

    @Column(name = "source_table", length = 255, nullable = false)
    private String sourceTable;

    @Column(name = "source_column", length = 255)
    private String sourceColumn;

    @Column(name = "target_table", length = 255, nullable = false)
    private String targetTable;

    @Column(name = "target_column", length = 255)
    private String targetColumn;

    @Column(name = "relation_type", length = 50)
    private String relationType;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
