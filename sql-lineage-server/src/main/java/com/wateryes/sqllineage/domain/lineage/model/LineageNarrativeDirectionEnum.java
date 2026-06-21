package com.wateryes.sqllineage.domain.lineage.model;

/**
 * 血缘叙事方向
 */
public enum LineageNarrativeDirectionEnum {

    /** 上游溯源 */
    UP,

    /** 下游影响 */
    DOWN;

    /**
     * 从字符串解析方向
     *
     * @param code 方向码
     * @return 枚举值；默认 DOWN
     */
    public static LineageNarrativeDirectionEnum fromCode(String code) {
        if (code == null || code.isBlank()) {
            return DOWN;
        }
        try {
            return LineageNarrativeDirectionEnum.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return DOWN;
        }
    }
}
