package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.util.SqlNodeProvenanceLocator;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 血缘表节点 SQL 溯源 enricher——分析完成后为节点填充语句索引与字符区间
 */
@Component
public class NodeSqlProvenanceEnricher {

    private final SqlNodeProvenanceLocator provenanceLocator;

    public NodeSqlProvenanceEnricher(SqlNodeProvenanceLocator provenanceLocator) {
        this.provenanceLocator = provenanceLocator;
    }

    /**
     * 为分析结果中的表节点填充 SQL 溯源字段
     *
     * @param result 血缘分析结果（原地修改节点）
     */
    public void enrich(SqlLineageResult result) {
        if (result == null || result.getOriginalSql() == null || result.getOriginalSql().isBlank()) {
            return;
        }
        String sql = result.getOriginalSql();
        enrichNodes(result.getSourceTables(), sql);
        enrichNodes(result.getTargetTables(), sql);
    }

    private void enrichNodes(List<LineageTableNode> nodes, String sql) {
        if (nodes == null || nodes.isEmpty()) {
            return;
        }
        for (LineageTableNode node : nodes) {
            if (node == null) {
                continue;
            }
            if (node.getStatementIndex() != null && node.getSqlOffsetStart() != null) {
                continue;
            }
            SqlNodeProvenanceLocator.NodeProvenance provenance = provenanceLocator.locate(sql, node);
            node.setStatementIndex(provenance.statementIndex());
            node.setSourceSqlSnippet(provenance.sourceSqlSnippet());
            node.setSqlOffsetStart(provenance.sqlOffsetStart());
            node.setSqlOffsetEnd(provenance.sqlOffsetEnd());
        }
    }
}
