package com.wateryes.sqllineage.infrastructure.persistence.repository;

import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 基线元数据仓库
 *
 * @author wateryes
 */
@Repository
public interface IngestedTableRepository extends JpaRepository<IngestedTableEntity, Long> {

    /**
     * 按表名查询基线元数据
     */
    List<IngestedTableEntity> findByTableName(String tableName);

    /**
     * 按表名模糊查询
     */
    List<IngestedTableEntity> findByTableNameContainingIgnoreCase(String keyword);

    /**
     * 按类型查询
     */
    List<IngestedTableEntity> findByTableType(String tableType);

    /**
     * 按表名精确查找最新一条（用于去重）
     */
    Optional<IngestedTableEntity> findTopByTableNameOrderByUpdatedAtDesc(String tableName);

    /**
     * 检查表名是否已存在
     */
    boolean existsByTableName(String tableName);
}
