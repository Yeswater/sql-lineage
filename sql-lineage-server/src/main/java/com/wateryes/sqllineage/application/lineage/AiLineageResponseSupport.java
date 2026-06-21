package com.wateryes.sqllineage.application.lineage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 血缘 JSON 响应解析辅助——兼容 LLM 常见非标准输出
 */
public final class AiLineageResponseSupport {

    private AiLineageResponseSupport() {
    }

    /**
     * 解析 sourceTables / targetTables，兼容：
     * <ul>
     *   <li>标准对象数组：[{"tableName":"t1","alias":"","type":"table","columns":[]}]</li>
     *   <li>字符串数组：["schema.table1","t2"]</li>
     *   <li>混合格式：["t1", {"tableName":"t2"}]</li>
     * </ul>
     */
    public static List<LineageTableNode> parseTableNodes(Object raw, ObjectMapper objectMapper) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> items)) {
            return List.of();
        }
        List<LineageTableNode> nodes = new ArrayList<>();
        for (Object item : items) {
            LineageTableNode node = toTableNode(item, objectMapper);
            if (node != null && node.getTableName() != null && !node.getTableName().isBlank()) {
                nodes.add(node);
            }
        }
        return nodes;
    }

    /**
     * 解析 relations 字段（对象数组；非数组时返回空列表）
     */
    public static List<LineageRelation> parseRelations(Object raw, ObjectMapper objectMapper) {
        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof List<?> items)) {
            return List.of();
        }
        List<LineageRelation> relations = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof Map<?, ?>) {
                relations.add(objectMapper.convertValue(item, LineageRelation.class));
            }
        }
        return relations;
    }

    private static LineageTableNode toTableNode(Object item, ObjectMapper objectMapper) {
        if (item == null) {
            return null;
        }
        if (item instanceof String tableName) {
            String name = tableName.trim();
            if (name.isEmpty()) {
                return null;
            }
            return LineageTableNode.builder()
                    .tableName(name)
                    .type("table")
                    .build();
        }
        if (item instanceof Map<?, ?> map) {
            LineageTableNode node = objectMapper.convertValue(map, LineageTableNode.class);
            if ((node.getTableName() == null || node.getTableName().isBlank()) && map.get("name") != null) {
                node.setTableName(String.valueOf(map.get("name")).trim());
            }
            if (node.getType() == null || node.getType().isBlank()) {
                node.setType("table");
            }
            return node;
        }
        return objectMapper.convertValue(item, LineageTableNode.class);
    }
}
