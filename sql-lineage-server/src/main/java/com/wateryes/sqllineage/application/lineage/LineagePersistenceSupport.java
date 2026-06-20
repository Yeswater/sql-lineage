package com.wateryes.sqllineage.application.lineage;

import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;

import java.util.ArrayList;
import java.util.List;

/**
 * 血缘持久化辅助工具——过滤不符合库表约束的关系记录
 */
public final class LineagePersistenceSupport {

    private LineagePersistenceSupport() {
    }

    /**
     * 判断单条字段关系是否可写入 lineage_relation（source_table / target_table 均非空）
     *
     * @param relation 字段血缘关系
     * @return 可持久化返回 true
     */
    public static boolean isPersistable(LineageRelation relation) {
        if (relation == null) {
            return false;
        }
        return isNotBlank(relation.getSourceTable()) && isNotBlank(relation.getTargetTable());
    }

    /**
     * 过滤出可持久化的字段关系列表
     *
     * @param relations 原始关系列表
     * @return 可写入数据库的关系列表（保持原顺序）
     */
    public static List<LineageRelation> filterPersistable(List<LineageRelation> relations) {
        if (relations == null || relations.isEmpty()) {
            return List.of();
        }
        List<LineageRelation> persistable = new ArrayList<>(relations.size());
        for (LineageRelation relation : relations) {
            if (isPersistable(relation)) {
                persistable.add(relation);
            }
        }
        return persistable;
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
