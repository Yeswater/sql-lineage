package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;

/**
 * 血缘表节点持久化辅助——统一字段映射，避免散落重复 builder
 */
public final class LineageTableNodePersistenceSupport {

    private static final int SNIPPET_MAX_LEN = 4000;

    private LineageTableNodePersistenceSupport() {
    }

    /**
     * 领域节点 → 持久化实体
     *
     * @param analysisId 分析记录 ID
     * @param node       表节点
     * @param nodeType   节点类型：source / target
     * @return 可 insert 的实体
     */
    public static LineageTableNodeEntity toEntity(Long analysisId, LineageTableNode node, String nodeType) {
        return LineageTableNodeEntity.builder()
                .analysisId(analysisId)
                .tableName(node.getTableName())
                .alias(node.getAlias())
                .nodeType(nodeType)
                .columns(node.getColumns() != null ? String.join(",", node.getColumns()) : null)
                .statementIndex(node.getStatementIndex())
                .sourceSqlSnippet(truncateSnippet(node.getSourceSqlSnippet()))
                .sqlOffsetStart(node.getSqlOffsetStart())
                .sqlOffsetEnd(node.getSqlOffsetEnd())
                .build();
    }

    private static String truncateSnippet(String snippet) {
        if (snippet == null || snippet.isBlank()) {
            return null;
        }
        String trimmed = snippet.trim();
        if (trimmed.length() <= SNIPPET_MAX_LEN) {
            return trimmed;
        }
        return trimmed.substring(0, SNIPPET_MAX_LEN);
    }
}
