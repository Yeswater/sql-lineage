package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 字段级血缘融合器
 * <p>
 * 逐条对比 parser 和 AI 的字段映射关系。
 * 以 "sourceTable.sourceColumn→targetTable.targetColumn" 作为唯一 key，
 * parser 结果为主，AI 补充 parser 没有的映射。
 * 若两者对同一 key 存在不同映射，标记为冲突。
 */
@Component
public class ColumnLineageFuser {

    /**
     * 融合字段级血缘
     *
     * @param parserRelations 传统解析器的字段关系列表
     * @param aiRelations     AI 模型的字段关系列表
     * @return [0]=合并后的关系列表, [1]=冲突的关系列表
     */
    public List<List<LineageRelation>> fuse(List<LineageRelation> parserRelations, List<LineageRelation> aiRelations) {
        // 用 "sourceTable.sourceColumn→targetTable.targetColumn" 作为唯一 key
        Map<String, LineageRelation> mergedMap = new LinkedHashMap<>();
        List<LineageRelation> conflicts = new ArrayList<>();

        // 先把 parser 的结果全部加入
        if (parserRelations != null) {
            for (LineageRelation rel : parserRelations) {
                String key = buildKey(rel);
                mergedMap.put(key, rel);
            }
        }

        // AI 结果：如果 key 已存在且映射不同，标记冲突；否则补充
        if (aiRelations != null) {
            for (LineageRelation rel : aiRelations) {
                String key = buildKey(rel);
                LineageRelation existing = mergedMap.get(key);
                if (existing != null) {
                    // key 相同（同源同目标字段），但 mapping 不一致
                    if (!isSameMapping(existing, rel)) {
                        conflicts.add(rel);
                    }
                    // mapping 一致则跳过（保留 parser 的）
                } else {
                    // parser 没有的，用 AI 补充
                    mergedMap.put(key, rel);
                }
            }
        }

        List<LineageRelation> merged = new ArrayList<>(mergedMap.values());
        return List.of(merged, conflicts);
    }

    /**
     * 构建关系唯一标识 key
     */
    private String buildKey(LineageRelation relation) {
        return (relation.getSourceTable() != null ? relation.getSourceTable() : "") + "."
                + (relation.getSourceColumn() != null ? relation.getSourceColumn() : "") + "→"
                + (relation.getTargetTable() != null ? relation.getTargetTable() : "") + "."
                + (relation.getTargetColumn() != null ? relation.getTargetColumn() : "");
    }

    /**
     * 判断两条关系的映射是否一致（比较源和目标字段）
     */
    private boolean isSameMapping(LineageRelation a, LineageRelation b) {
        return Objects.equals(a.getSourceTable(), b.getSourceTable())
                && Objects.equals(a.getSourceColumn(), b.getSourceColumn())
                && Objects.equals(a.getTargetTable(), b.getTargetTable())
                && Objects.equals(a.getTargetColumn(), b.getTargetColumn());
    }
}
