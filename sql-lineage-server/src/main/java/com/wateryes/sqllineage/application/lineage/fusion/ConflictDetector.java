package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 冲突检测器
 * <p>
 * 检测传统解析器和 AI 结果之间的差异，生成人类可读的冲突描述列表。
 * 对比三种情况：
 * <ol>
 *   <li>Parser 有而 AI 没有的关系</li>
 *   <li>AI 有而 Parser 没有的关系</li>
 *   <li>两者都有但映射不一致的关系</li>
 * </ol>
 */
@Component
public class ConflictDetector {

    /**
     * 检测 parser 和 AI 结果之间的冲突
     *
     * @param parserRelations 传统解析器的字段关系列表
     * @param aiRelations     AI 模型的字段关系列表
     * @return 冲突描述列表（人类可读的字符串）
     */
    public List<String> detect(List<LineageRelation> parserRelations, List<LineageRelation> aiRelations) {
        List<String> conflicts = new ArrayList<>();

        if ((parserRelations == null || parserRelations.isEmpty())
                && (aiRelations == null || aiRelations.isEmpty())) {
            return conflicts;
        }

        // 构建 parser 的 key → relation 映射
        Map<String, LineageRelation> parserMap = buildRelationMap(parserRelations);
        // 构建 AI 的 key → relation 映射
        Map<String, LineageRelation> aiMap = buildRelationMap(aiRelations);

        // 1. Parser 有、AI 没有
        Set<String> parserOnly = new LinkedHashSet<>(parserMap.keySet());
        parserOnly.removeAll(aiMap.keySet());
        for (String key : parserOnly) {
            LineageRelation rel = parserMap.get(key);
            conflicts.add("仅传统解析器识别: " + formatRelation(rel));
        }

        // 2. AI 有、Parser 没有
        Set<String> aiOnly = new LinkedHashSet<>(aiMap.keySet());
        aiOnly.removeAll(parserMap.keySet());
        for (String key : aiOnly) {
            LineageRelation rel = aiMap.get(key);
            conflicts.add("仅 AI 识别: " + formatRelation(rel));
        }

        // 3. 两者都有但映射不同（同一 key 但 mapping 不一致）
        Set<String> commonKeys = new LinkedHashSet<>(parserMap.keySet());
        commonKeys.retainAll(aiMap.keySet());
        for (String key : commonKeys) {
            LineageRelation parserRel = parserMap.get(key);
            LineageRelation aiRel = aiMap.get(key);
            if (!isSameMapping(parserRel, aiRel)) {
                conflicts.add("映射不一致 — 传统解析器: " + formatRelation(parserRel)
                        + " | AI: " + formatRelation(aiRel));
            }
        }

        return conflicts;
    }

    /**
     * 构建 key → relation 映射
     */
    private Map<String, LineageRelation> buildRelationMap(List<LineageRelation> relations) {
        Map<String, LineageRelation> map = new LinkedHashMap<>();
        if (relations != null) {
            for (LineageRelation rel : relations) {
                map.put(buildKey(rel), rel);
            }
        }
        return map;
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
     * 判断两条关系的映射是否一致
     */
    private boolean isSameMapping(LineageRelation a, LineageRelation b) {
        return Objects.equals(a.getSourceTable(), b.getSourceTable())
                && Objects.equals(a.getSourceColumn(), b.getSourceColumn())
                && Objects.equals(a.getTargetTable(), b.getTargetTable())
                && Objects.equals(a.getTargetColumn(), b.getTargetColumn());
    }

    /**
     * 格式化关系为可读字符串
     */
    private String formatRelation(LineageRelation rel) {
        return (rel.getSourceTable() != null ? rel.getSourceTable() : "?") + "."
                + (rel.getSourceColumn() != null ? rel.getSourceColumn() : "?") + " → "
                + (rel.getTargetTable() != null ? rel.getTargetTable() : "?") + "."
                + (rel.getTargetColumn() != null ? rel.getTargetColumn() : "?");
    }
}
