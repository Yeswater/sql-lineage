package com.wateryes.sqllineage.application.search;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.TableMetadataEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.DatasourceMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.TableMetadataMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.AnalysisSearchItemVO;
import com.wateryes.sqllineage.interfaces.rest.dto.BrowseSearchItemVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SearchResultVO;
import com.wateryes.sqllineage.interfaces.rest.dto.TableSearchItemVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 全局搜索用例——搜索表元数据、血缘表节点与分析记录
 */
@Service
public class GlobalSearchUseCase {

    private static final Logger log = LoggerFactory.getLogger(GlobalSearchUseCase.class);

    private static final int SQL_SNIPPET_MAX_LEN = 100;

    private final TableMetadataMapper tableMetadataMapper;
    private final LineageTableNodeMapper tableNodeMapper;
    private final LineageAnalysisMapper analysisMapper;
    private final DatasourceMapper datasourceMapper;
    private final ObjectMapper objectMapper;

    public GlobalSearchUseCase(TableMetadataMapper tableMetadataMapper,
                               LineageTableNodeMapper tableNodeMapper,
                               LineageAnalysisMapper analysisMapper,
                               DatasourceMapper datasourceMapper,
                               ObjectMapper objectMapper) {
        this.tableMetadataMapper = tableMetadataMapper;
        this.tableNodeMapper = tableNodeMapper;
        this.analysisMapper = analysisMapper;
        this.datasourceMapper = datasourceMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行全局搜索
     *
     * @param keyword 搜索关键词
     * @param type    搜索范围：all / table / analysis / browse
     * @param page    页码（0-indexed）
     * @param size    每页条数
     * @return 分类搜索结果
     */
    public SearchResultVO search(String keyword, String type, int page, int size) {
        String q = keyword != null ? keyword.trim() : "";
        if (q.isBlank()) {
            return SearchResultVO.builder()
                    .tables(List.of())
                    .analyses(List.of())
                    .browseItems(List.of())
                    .total(0)
                    .build();
        }

        String scope = type != null && !type.isBlank() ? type.toLowerCase() : "all";
        int limit = Math.max(1, Math.min(size, 50));

        List<TableSearchItemVO> tables = List.of();
        List<AnalysisSearchItemVO> analyses = List.of();
        List<BrowseSearchItemVO> browseItems = List.of();

        if ("all".equals(scope) || "table".equals(scope)) {
            tables = searchTables(q, limit);
        }
        if ("all".equals(scope) || "analysis".equals(scope)) {
            analyses = searchAnalyses(q, page, limit);
        }
        if ("all".equals(scope) || "browse".equals(scope)) {
            browseItems = searchBrowse(q, limit);
        }

        return SearchResultVO.builder()
                .tables(tables)
                .analyses(analyses)
                .browseItems(browseItems)
                .total(tables.size() + analyses.size() + browseItems.size())
                .build();
    }

    private List<BrowseSearchItemVO> searchBrowse(String keyword, int limit) {
        Map<String, BrowseSearchItemVO> merged = new LinkedHashMap<>();
        List<TableMetadataEntity> metadataList = tableMetadataMapper.searchByKeyword(keyword, limit);
        Map<Long, String> datasourceNames = loadDatasourceNames(metadataList);
        for (TableMetadataEntity meta : metadataList) {
            String fullName = buildFullTableName(meta.getSchemaName(), meta.getTableName());
            merged.put(fullName.toLowerCase(), BrowseSearchItemVO.builder()
                    .name(fullName)
                    .tableName(fullName)
                    .source(datasourceNames.getOrDefault(meta.getDatasourceId(), "元数据"))
                    .build());
        }
        List<String> lineageTables = tableNodeMapper.selectDistinctTableNamesContaining(keyword, limit);
        for (String tableName : lineageTables) {
            String key = tableName.toLowerCase();
            if (!merged.containsKey(key)) {
                merged.put(key, BrowseSearchItemVO.builder()
                        .name(tableName)
                        .tableName(tableName)
                        .source("血缘分析")
                        .build());
            }
        }
        List<BrowseSearchItemVO> result = new ArrayList<>(merged.values());
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    private List<TableSearchItemVO> searchTables(String keyword, int limit) {
        Map<String, TableSearchItemVO> merged = new LinkedHashMap<>();

        List<TableMetadataEntity> metadataList = tableMetadataMapper.searchByKeyword(keyword, limit);
        Map<Long, String> datasourceNames = loadDatasourceNames(metadataList);

        for (TableMetadataEntity meta : metadataList) {
            String fullName = buildFullTableName(meta.getSchemaName(), meta.getTableName());
            merged.put(fullName.toLowerCase(), TableSearchItemVO.builder()
                    .id(String.valueOf(meta.getId()))
                    .name(fullName)
                    .source(datasourceNames.getOrDefault(meta.getDatasourceId(), "元数据"))
                    .rowCount(0)
                    .columnCount(countColumns(meta.getColumnsJson()))
                    .description(meta.getTableComment())
                    .build());
        }

        List<String> lineageTables = tableNodeMapper.selectDistinctTableNamesContaining(keyword, limit);
        for (String tableName : lineageTables) {
            String key = tableName.toLowerCase();
            if (!merged.containsKey(key)) {
                merged.put(key, TableSearchItemVO.builder()
                        .id(tableName)
                        .name(tableName)
                        .source("血缘分析")
                        .rowCount(0)
                        .columnCount(0)
                        .description(null)
                        .build());
            }
        }

        List<TableSearchItemVO> result = new ArrayList<>(merged.values());
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    private List<AnalysisSearchItemVO> searchAnalyses(String keyword, int page, int limit) {
        Page<LineageAnalysisEntity> pageParam = new Page<>(page + 1L, limit);
        LambdaQueryWrapper<LineageAnalysisEntity> wrapper = new LambdaQueryWrapper<LineageAnalysisEntity>()
                .and(w -> w.like(LineageAnalysisEntity::getOriginalSql, keyword)
                        .or()
                        .like(LineageAnalysisEntity::getSummary, keyword))
                .orderByDesc(LineageAnalysisEntity::getCreatedAt);

        Page<LineageAnalysisEntity> resultPage = analysisMapper.selectPage(pageParam, wrapper);
        List<AnalysisSearchItemVO> items = new ArrayList<>();
        for (LineageAnalysisEntity entity : resultPage.getRecords()) {
            items.add(AnalysisSearchItemVO.builder()
                    .id(entity.getId())
                    .sql(truncateSql(entity.getOriginalSql()))
                    .tableCount(countTablesForAnalysis(entity.getId()))
                    .createdAt(entity.getCreatedAt())
                    .build());
        }
        return items;
    }

    private Map<Long, String> loadDatasourceNames(List<TableMetadataEntity> metadataList) {
        Set<Long> ids = new LinkedHashSet<>();
        for (TableMetadataEntity meta : metadataList) {
            if (meta.getDatasourceId() != null) {
                ids.add(meta.getDatasourceId());
            }
        }
        Map<Long, String> names = new LinkedHashMap<>();
        for (Long id : ids) {
            DatasourceEntity ds = datasourceMapper.selectById(id);
            if (ds != null) {
                names.put(id, ds.getName() != null ? ds.getName() : ds.getType());
            }
        }
        return names;
    }

    private int countTablesForAnalysis(Long analysisId) {
        if (analysisId == null) {
            return 0;
        }
        return tableNodeMapper.selectByAnalysisId(analysisId).size();
    }

    private int countColumns(String columnsJson) {
        if (columnsJson == null || columnsJson.isBlank()) {
            return 0;
        }
        try {
            List<?> columns = objectMapper.readValue(columnsJson, new TypeReference<List<?>>() {});
            return columns != null ? columns.size() : 0;
        } catch (Exception e) {
            log.debug("解析列 JSON 失败: {}", e.getMessage());
            return 0;
        }
    }

    private String buildFullTableName(String schemaName, String tableName) {
        if (schemaName != null && !schemaName.isBlank() && tableName != null && !tableName.isBlank()) {
            if (tableName.contains(".")) {
                return tableName;
            }
            return schemaName + "." + tableName;
        }
        return tableName != null ? tableName : "";
    }

    private String truncateSql(String sql) {
        if (sql == null) {
            return "";
        }
        String trimmed = sql.replaceAll("\\s+", " ").trim();
        if (trimmed.length() <= SQL_SNIPPET_MAX_LEN) {
            return trimmed;
        }
        return trimmed.substring(0, SQL_SNIPPET_MAX_LEN) + "...";
    }
}
