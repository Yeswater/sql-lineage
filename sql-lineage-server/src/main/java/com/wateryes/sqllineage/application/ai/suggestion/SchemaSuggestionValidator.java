package com.wateryes.sqllineage.application.ai.suggestion;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;
import com.wateryes.sqllineage.domain.ai.model.SchemaValidationStatus;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Schema 推断结果校验——对比元数据与 Parser 列引用
 */
@Component
public class SchemaSuggestionValidator {

    private final IngestedTableMapper ingestedTableMapper;
    private final LineageRelationMapper relationMapper;
    private final ObjectMapper objectMapper;

    public SchemaSuggestionValidator(IngestedTableMapper ingestedTableMapper,
                                     LineageRelationMapper relationMapper,
                                     ObjectMapper objectMapper) {
        this.ingestedTableMapper = ingestedTableMapper;
        this.relationMapper = relationMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 为推断列附加校验状态
     *
     * @param analysisId 分析 ID
     * @param suggestion AI 建议
     */
    public void validate(Long analysisId, SchemaSuggestion suggestion) {
        if (suggestion == null || suggestion.getColumns() == null) {
            return;
        }
        Set<String> parserColumns = loadParserColumns(analysisId, suggestion.getTableName());
        Map<String, String> metadataTypes = loadMetadataColumnTypes(suggestion.getTableName());
        boolean tableExists = !metadataTypes.isEmpty()
                || ingestedTableMapper.existsByTableName(suggestion.getTableName());

        for (SchemaSuggestion.SuggestedColumn col : suggestion.getColumns()) {
            if (col == null || col.getColumnName() == null) {
                continue;
            }
            String name = col.getColumnName();
            SchemaValidationStatus status = SchemaValidationStatus.OK;
            if (tableExists && !parserColumns.isEmpty() && !parserColumns.contains(name.toLowerCase())) {
                status = SchemaValidationStatus.CONFLICT;
            } else if (metadataTypes.containsKey(name.toLowerCase())) {
                String metaType = metadataTypes.get(name.toLowerCase());
                if (col.getInferredType() != null && metaType != null
                        && !normalizeType(col.getInferredType()).equals(normalizeType(metaType))) {
                    status = SchemaValidationStatus.WARN;
                }
            }
            col.setValidationStatus(status.name());
        }
    }

    private Set<String> loadParserColumns(Long analysisId, String tableName) {
        Set<String> cols = new HashSet<>();
        List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(analysisId);
        if (relations == null) {
            return cols;
        }
        String simple = tableName != null && tableName.contains(".")
                ? tableName.substring(tableName.lastIndexOf('.') + 1) : tableName;
        for (LineageRelationEntity rel : relations) {
            addIfMatch(cols, rel.getSourceTable(), rel.getSourceColumn(), tableName, simple);
            addIfMatch(cols, rel.getTargetTable(), rel.getTargetColumn(), tableName, simple);
        }
        return cols;
    }

    private void addIfMatch(Set<String> cols, String relTable, String relCol,
                            String tableName, String simple) {
        if (relCol == null || relTable == null) {
            return;
        }
        if (relTable.equalsIgnoreCase(tableName) || relTable.endsWith("." + simple)
                || relTable.equalsIgnoreCase(simple)) {
            cols.add(relCol.toLowerCase());
        }
    }

    private Map<String, String> loadMetadataColumnTypes(String tableName) {
        List<IngestedTableEntity> entities = ingestedTableMapper.selectByTableName(tableName);
        if (entities == null || entities.isEmpty()) {
            return Map.of();
        }
        IngestedTableEntity entity = entities.get(0);
        if (entity.getColumns() == null || entity.getColumns().isBlank()) {
            return Map.of();
        }
        try {
            List<Map<String, Object>> columns = objectMapper.readValue(
                    entity.getColumns(), new TypeReference<>() {});
            java.util.Map<String, String> types = new java.util.LinkedHashMap<>();
            for (Map<String, Object> col : columns) {
                Object name = col.get("name");
                if (name == null) {
                    name = col.get("columnName");
                }
                Object type = col.get("type");
                if (type == null) {
                    type = col.get("dataType");
                }
                if (name != null) {
                    types.put(name.toString().toLowerCase(),
                            type != null ? type.toString() : "");
                }
            }
            return types;
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String normalizeType(String type) {
        if (type == null) {
            return "";
        }
        return type.replaceAll("\\(.*\\)", "").trim().toUpperCase();
    }
}
