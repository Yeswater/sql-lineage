package com.wateryes.sqllineage.infrastructure.persistence.repository;

import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * 分析记录仓库
 *
 * @author wateryes
 */
@Repository
public interface LineageAnalysisRepository extends JpaRepository<LineageAnalysisEntity, Long> {

    /**
     * 分页查询所有分析记录，按创建时间倒序
     */
    Page<LineageAnalysisEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /**
     * 全量查询（历史兼容，前端已改用分页）
     */
    java.util.List<LineageAnalysisEntity> findAllByOrderByCreatedAtDesc();
}
