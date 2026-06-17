package com.wateryes.sqllineage.infrastructure.persistence.repository;

import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 表节点仓库
 *
 * @author wateryes
 */
@Repository
public interface LineageTableNodeRepository extends JpaRepository<LineageTableNodeEntity, Long> {

    List<LineageTableNodeEntity> findByAnalysisId(Long analysisId);

    void deleteByAnalysisId(Long analysisId);

    /**
     * 按表名查询所有历史节点（用于跨分析上下文注入）
     */
    List<LineageTableNodeEntity> findByTableName(String tableName);

    /**
     * 查询某个表的最新节点记录
     */
    java.util.Optional<LineageTableNodeEntity> findTopByTableNameOrderByCreatedAtDesc(String tableName);
}
