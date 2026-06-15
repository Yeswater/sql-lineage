package com.wateryes.sqllineage.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "lineage_analysis")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LineageAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "original_sql", columnDefinition = "TEXT", nullable = false)
    private String originalSql;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "raw_response", columnDefinition = "TEXT")
    private String rawResponse;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
