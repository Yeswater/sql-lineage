package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.application.datasource.MetadataBrowseFilterUseCase;
import com.wateryes.sqllineage.application.lineage.impact.ImpactAnalysisUseCase;
import com.wateryes.sqllineage.application.lineage.trace.TraceAnalysisUseCase;
import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.GlobalLineageGraphVO;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageBrowseVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 血缘查询服务
 * <p>
 * 统一血缘浏览入口，组合影响分析（下游）和溯源分析（上游）能力。
 * 供 LineageBrowseController 调用。
 *
 * @author wateryes
 */
@Service
public class LineageQueryService {

    private static final Logger log = LoggerFactory.getLogger(LineageQueryService.class);

    private final ImpactAnalysisUseCase impactAnalysisUseCase;
    private final TraceAnalysisUseCase traceAnalysisUseCase;
    private final LineageRelationMapper relationMapper;
    private final MetadataBrowseFilterUseCase metadataBrowseFilterUseCase;

    public LineageQueryService(ImpactAnalysisUseCase impactAnalysisUseCase,
                               TraceAnalysisUseCase traceAnalysisUseCase,
                               LineageRelationMapper relationMapper,
                               MetadataBrowseFilterUseCase metadataBrowseFilterUseCase) {
        this.impactAnalysisUseCase = impactAnalysisUseCase;
        this.traceAnalysisUseCase = traceAnalysisUseCase;
        this.relationMapper = relationMapper;
        this.metadataBrowseFilterUseCase = metadataBrowseFilterUseCase;
    }

    /**
     * 浏览血缘关系
     *
     * @param tableName 被分析的表名
     * @param direction 方向：upstream（仅上游）/ downstream（仅下游）/ both（上下游）
     * @param depth     最大遍历深度
     * @return 血缘浏览结果
     */
    public LineageBrowseVO browse(String tableName, String direction, int depth, String columnName) {
        log.info("浏览血缘关系: tableName={}, direction={}, depth={}, columnName={}",
                tableName, direction, depth, columnName);

        List<LineageBrowseVO.TableNode> upstream = List.of();
        List<LineageBrowseVO.TableNode> downstream = List.of();
        String upstreamSummary = "未找到上游血缘关系";
        String downstreamSummary = "未找到下游血缘关系";

        // 查询上游（溯源）
        if ("upstream".equals(direction) || "both".equals(direction)) {
            TraceResult traceResult = traceAnalysisUseCase.analyze(tableName, depth);
            upstream = toTableNodes(traceResult.getDirectUpstream(), traceResult.getIndirectUpstream());
            int total = traceResult.getTotalAffectedN() != null ? traceResult.getTotalAffectedN() : 0;
            upstreamSummary = total > 0
                    ? "涉及 " + depth + " 层、" + total + " 张上游表"
                    : "未找到上游血缘关系";
        }

        // 查询下游（影响）
        if ("downstream".equals(direction) || "both".equals(direction)) {
            ImpactResult impactResult = impactAnalysisUseCase.analyze(tableName, depth);
            downstream = toTableNodes(impactResult.getDirectDownstream(), impactResult.getIndirectDownstream());
            int total = impactResult.getTotalAffectedN() != null ? impactResult.getTotalAffectedN() : 0;
            downstreamSummary = total > 0
                    ? "涉及 " + depth + " 层、" + total + " 张下游表"
                    : "未找到下游血缘关系";
        }

        List<LineageBrowseVO.ColumnRelationNode> columnRelations = List.of();
        if (StringUtils.hasText(columnName)) {
            columnRelations = loadColumnRelations(tableName, columnName);
        }

        List<LineageBrowseVO.TableEdge> tableEdges = buildTableEdges(tableName, upstream, downstream);

        return LineageBrowseVO.builder()
                .upstream(upstream)
                .downstream(downstream)
                .upstreamSummary(upstreamSummary)
                .downstreamSummary(downstreamSummary)
                .columnRelations(columnRelations)
                .tableEdges(tableEdges)
                .build();
    }

    /**
     * 查询指定表在列级血缘中出现过的列名
     *
     * @param tableName 表名
     * @return 列名列表（去重、有序）
     */
    public List<String> listLineageColumnsByTable(String tableName) {
        if (!StringUtils.hasText(tableName)) {
            return List.of();
        }
        try {
            List<String> columns = relationMapper.selectLineageColumnsByTable(tableName.trim());
            return columns != null ? columns : List.of();
        } catch (Exception e) {
            log.warn("查询表列级血缘列名失败: table={}, error={}", tableName, e.getMessage());
            return List.of();
        }
    }

    /**
     * 全局表级血缘图谱（可按数据源元数据范围过滤）
     *
     * @param datasourceId 数据源 ID，为空时返回全库表级边
     * @return 力导向图谱节点与边
     */
    public GlobalLineageGraphVO globalGraph(Long datasourceId) {
        Set<String> scopedTables = loadScopedTableNames(datasourceId);
        List<LineageRelationEntity> relations = relationMapper.selectAllTableRelations();
        if (relations == null || relations.isEmpty()) {
            return GlobalLineageGraphVO.builder()
                    .nodes(List.of())
                    .edges(List.of())
                    .summary("暂无表级血缘关系")
                    .build();
        }

        Set<String> edgeKeys = new HashSet<>();
        Map<String, LineageBrowseVO.TableEdge> edgeMap = new HashMap<>();
        Map<String, Integer> degreeMap = new HashMap<>();

        for (LineageRelationEntity rel : relations) {
            if (rel.getSourceTable() == null || rel.getTargetTable() == null) {
                continue;
            }
            if (!scopedTables.isEmpty()
                    && (!tableInScope(rel.getSourceTable(), scopedTables)
                    || !tableInScope(rel.getTargetTable(), scopedTables))) {
                continue;
            }
            String type = rel.getRelationType() != null ? rel.getRelationType() : "unknown";
            String key = rel.getSourceTable() + "->" + rel.getTargetTable() + "@" + type;
            LineageBrowseVO.TableEdge candidate = LineageBrowseVO.TableEdge.builder()
                    .sourceTable(rel.getSourceTable())
                    .targetTable(rel.getTargetTable())
                    .relationType(type)
                    .confidence(rel.getConfidence())
                    .parseSource(rel.getParseSource())
                    .build();
            if (!edgeKeys.contains(key)) {
                edgeKeys.add(key);
                edgeMap.put(key, candidate);
            } else {
                LineageBrowseVO.TableEdge existing = edgeMap.get(key);
                if (existing != null) {
                    existing.setConfidence(pickConservativeConfidence(existing.getConfidence(), rel.getConfidence()));
                    if (existing.getParseSource() == null) {
                        existing.setParseSource(rel.getParseSource());
                    }
                }
            }
            degreeMap.merge(rel.getSourceTable(), 1, Integer::sum);
            degreeMap.merge(rel.getTargetTable(), 1, Integer::sum);
        }

        List<LineageBrowseVO.TableEdge> edges = new ArrayList<>(edgeMap.values());
        Set<String> nodeNames = new LinkedHashSet<>();
        if (!scopedTables.isEmpty()) {
            nodeNames.addAll(scopedTables);
        }
        edges.forEach(e -> {
            nodeNames.add(e.getSourceTable());
            nodeNames.add(e.getTargetTable());
        });

        List<GlobalLineageGraphVO.GraphNode> nodes = nodeNames.stream()
                .map(name -> GlobalLineageGraphVO.GraphNode.builder()
                        .tableName(name)
                        .degree(degreeMap.getOrDefault(name, 0))
                        .build())
                .toList();

        String summary = edges.isEmpty()
                ? "当前范围内暂无表级血缘关系"
                : "共 " + nodes.size() + " 张表、" + edges.size() + " 条表级边";

        return GlobalLineageGraphVO.builder()
                .nodes(nodes)
                .edges(edges)
                .summary(summary)
                .build();
    }

    /** 加载数据源下已同步表名集合；datasourceId 为空时不限制 */
    private Set<String> loadScopedTableNames(Long datasourceId) {
        if (datasourceId == null) {
            return Set.of();
        }
        Set<String> names = new LinkedHashSet<>();
        if (metadataBrowseFilterUseCase.requiresSchemaSelection(datasourceId)) {
            for (String schema : metadataBrowseFilterUseCase.listSchemas(datasourceId)) {
                names.addAll(metadataBrowseFilterUseCase.listTables(datasourceId, schema));
            }
        } else {
            names.addAll(metadataBrowseFilterUseCase.listTables(datasourceId, null));
        }
        return names;
    }

    /** 判断表名是否落在元数据范围内（支持 schema.table 与短名匹配） */
    private boolean tableInScope(String tableName, Set<String> scopedTables) {
        if (tableName == null || scopedTables.isEmpty()) {
            return true;
        }
        if (scopedTables.contains(tableName)) {
            return true;
        }
        String simple = tableName.contains(".") ? tableName.substring(tableName.lastIndexOf('.') + 1) : tableName;
        for (String scoped : scopedTables) {
            if (scoped.equals(tableName) || scoped.endsWith("." + simple) || tableName.endsWith("." + simple)) {
                return true;
            }
            String scopedSimple = scoped.contains(".") ? scoped.substring(scoped.lastIndexOf('.') + 1) : scoped;
            if (simple.equalsIgnoreCase(scopedSimple)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 在 browse 子图内收集表级边（两端均在 involved 集合中）
     */
    private List<LineageBrowseVO.TableEdge> buildTableEdges(
            String centerTable,
            List<LineageBrowseVO.TableNode> upstream,
            List<LineageBrowseVO.TableNode> downstream) {
        Set<String> involved = new LinkedHashSet<>();
        if (StringUtils.hasText(centerTable)) {
            involved.add(centerTable);
        }
        if (upstream != null) {
            upstream.forEach(t -> {
                if (t.getTableName() != null) {
                    involved.add(t.getTableName());
                }
            });
        }
        if (downstream != null) {
            downstream.forEach(t -> {
                if (t.getTableName() != null) {
                    involved.add(t.getTableName());
                }
            });
        }
        if (involved.size() < 2) {
            return List.of();
        }

        Set<String> edgeKeys = new HashSet<>();
        Map<String, LineageBrowseVO.TableEdge> edgeMap = new HashMap<>();
        List<LineageBrowseVO.TableEdge> edges = new ArrayList<>();
        for (String table : involved) {
            appendTableEdgesFromRelations(edgeMap, edgeKeys, involved, relationMapper.selectBySourceTable(table));
        }
        edges.addAll(edgeMap.values());
        return edges;
    }

    private void appendTableEdgesFromRelations(
            Map<String, LineageBrowseVO.TableEdge> edgeMap,
            Set<String> edgeKeys,
            Set<String> involved,
            List<LineageRelationEntity> relations) {
        if (relations == null) {
            return;
        }
        for (LineageRelationEntity rel : relations) {
            if (rel.getSourceTable() == null || rel.getTargetTable() == null) {
                continue;
            }
            if (!involved.contains(rel.getSourceTable()) || !involved.contains(rel.getTargetTable())) {
                continue;
            }
            String type = rel.getRelationType() != null ? rel.getRelationType() : "unknown";
            String key = rel.getSourceTable() + "->" + rel.getTargetTable() + "@" + type;
            LineageBrowseVO.TableEdge candidate = LineageBrowseVO.TableEdge.builder()
                    .sourceTable(rel.getSourceTable())
                    .targetTable(rel.getTargetTable())
                    .relationType(type)
                    .confidence(rel.getConfidence())
                    .parseSource(rel.getParseSource())
                    .build();
            if (!edgeKeys.contains(key)) {
                edgeKeys.add(key);
                edgeMap.put(key, candidate);
                continue;
            }
            LineageBrowseVO.TableEdge existing = edgeMap.get(key);
            if (existing != null) {
                existing.setConfidence(pickConservativeConfidence(existing.getConfidence(), rel.getConfidence()));
                if (existing.getParseSource() == null) {
                    existing.setParseSource(rel.getParseSource());
                }
            }
        }
    }

    /**
     * 合并重复表边时取更保守（更低可信）的置信度
     */
    private String pickConservativeConfidence(String current, String incoming) {
        int currentRank = confidenceRank(current);
        int incomingRank = confidenceRank(incoming);
        if (incomingRank < currentRank) {
            return incoming;
        }
        return current;
    }

    /** 数值越小表示置信度越低（越保守） */
    private int confidenceRank(String confidence) {
        if (confidence == null || confidence.isBlank()) {
            return 3;
        }
        return switch (confidence) {
            case "CONFLICT" -> 0;
            case "AI_LOW" -> 1;
            case "AI_MEDIUM" -> 2;
            case "AI_HIGH" -> 3;
            case "PARSER_MEDIUM" -> 4;
            case "PARSER_HIGH" -> 5;
            case "HYBRID" -> 6;
            default -> 3;
        };
    }

    private List<LineageBrowseVO.ColumnRelationNode> loadColumnRelations(String tableName, String columnName) {
        List<LineageRelationEntity> relations;
        try {
            relations = relationMapper.selectByTableAndColumn(tableName, columnName);
        } catch (Exception e) {
            log.warn("查询列级血缘失败: table={}, column={}, error={}", tableName, columnName, e.getMessage());
            return List.of();
        }
        if (relations == null || relations.isEmpty()) {
            return List.of();
        }
        List<LineageBrowseVO.ColumnRelationNode> nodes = new ArrayList<>();
        for (LineageRelationEntity rel : relations) {
            nodes.add(LineageBrowseVO.ColumnRelationNode.builder()
                    .sourceTable(rel.getSourceTable())
                    .sourceColumn(rel.getSourceColumn())
                    .targetTable(rel.getTargetTable())
                    .targetColumn(rel.getTargetColumn())
                    .relationType(rel.getRelationType())
                    .confidence(rel.getConfidence())
                    .parseSource(rel.getParseSource())
                    .build());
        }
        return nodes;
    }

    /**
     * 将上游表列表转换为 TableNode 列表
     */
    private List<LineageBrowseVO.TableNode> toTableNodes(
            List<?> direct, List<?> indirect) {
        Stream<LineageBrowseVO.TableNode> directStream = direct != null
                ? direct.stream().map(this::toTableNode)
                : Stream.empty();
        Stream<LineageBrowseVO.TableNode> indirectStream = indirect != null
                ? indirect.stream().map(this::toTableNode)
                : Stream.empty();
        return Stream.concat(directStream, indirectStream).collect(Collectors.toList());
    }

    /**
     * 将上游或下游表对象转换为 TableNode
     */
    private LineageBrowseVO.TableNode toTableNode(Object obj) {
        if (obj instanceof TraceResult.UpstreamTable ut) {
            return LineageBrowseVO.TableNode.builder()
                    .tableName(ut.getTableName())
                    .relationType(ut.getRelationType())
                    .depth(ut.getDepth())
                    .build();
        }
        if (obj instanceof ImpactResult.DownstreamTable dt) {
            return LineageBrowseVO.TableNode.builder()
                    .tableName(dt.getTableName())
                    .relationType(dt.getRelationType())
                    .depth(dt.getDepth())
                    .build();
        }
        return LineageBrowseVO.TableNode.builder()
                .tableName(obj.toString())
                .build();
    }
}
