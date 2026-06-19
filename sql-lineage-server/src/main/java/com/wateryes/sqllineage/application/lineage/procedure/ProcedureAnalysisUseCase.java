package com.wateryes.sqllineage.application.lineage.procedure;

import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.domain.lineage.model.InnerSqlResult;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import com.wateryes.sqllineage.domain.lineage.model.ProcedureAnalysisResult;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.util.ProcedureParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 存储过程血缘分析用例——编排存储过程解析与内部 SQL 的血缘分析
 *
 * @author wateryes
 */
@Service
public class ProcedureAnalysisUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcedureAnalysisUseCase.class);

    private final ProcedureParser procedureParser;
    private final LineageAnalysisPort sqlLineageService;

    public ProcedureAnalysisUseCase(ProcedureParser procedureParser, LineageAnalysisPort sqlLineageService) {
        this.procedureParser = procedureParser;
        this.sqlLineageService = sqlLineageService;
    }

    /**
     * 分析存储过程的血缘关系
     *
     * @param procedureText 存储过程文本
     * @return 存储过程血缘分析结果
     */
    public ProcedureAnalysisResult analyze(String procedureText) {
        // 1. 使用 ProcedureParser 提取 SQL 片段
        List<String> statements = procedureParser.extractSqlStatements(procedureText);
        log.info("从存储过程中提取到 {} 条 SQL 语句", statements.size());

        // 2. 对每条 SQL 调用血缘分析
        List<InnerSqlResult> innerSqls = new ArrayList<>();
        Set<String> mergedSourceTables = new LinkedHashSet<>();
        Set<String> mergedTargetTables = new LinkedHashSet<>();
        List<LineageRelation> mergedRelations = new ArrayList<>();

        for (int i = 0; i < statements.size(); i++) {
            String sql = statements.get(i);
            InnerSqlResult.InnerSqlResultBuilder builder = InnerSqlResult.builder()
                    .index(i)
                    .sqlText(sql);

            try {
                SqlLineageResult lineage = sqlLineageService.analyzeLineage(sql);
                builder.lineage(lineage).status("SUCCESS");

                // 收集源表名
                if (lineage.getSourceTables() != null) {
                    for (LineageTableNode node : lineage.getSourceTables()) {
                        if (node.getTableName() != null) {
                            mergedSourceTables.add(node.getTableName());
                        }
                    }
                }

                // 收集目标表名
                if (lineage.getTargetTables() != null) {
                    for (LineageTableNode node : lineage.getTargetTables()) {
                        if (node.getTableName() != null) {
                            mergedTargetTables.add(node.getTableName());
                        }
                    }
                }

                // 收集血缘关系
                if (lineage.getRelations() != null) {
                    mergedRelations.addAll(lineage.getRelations());
                }

                log.debug("第 {} 条 SQL 分析成功: {}", i, truncateSql(sql));
            } catch (Exception e) {
                log.warn("第 {} 条 SQL 分析失败: {}, 错误: {}", i, truncateSql(sql), e.getMessage());
                builder.status("FAILED").error(e.getMessage());
            }

            innerSqls.add(builder.build());
        }

        // 3. 汇总结果
        return ProcedureAnalysisResult.builder()
                .innerSqls(innerSqls)
                .mergedSourceTables(new ArrayList<>(mergedSourceTables))
                .mergedTargetTables(new ArrayList<>(mergedTargetTables))
                .mergedRelations(mergedRelations)
                .build();
    }

    /**
     * 截断过长的 SQL 用于日志输出
     */
    private String truncateSql(String sql) {
        if (sql == null) {
            return null;
        }
        return sql.length() > 100 ? sql.substring(0, 100) + "..." : sql;
    }
}
