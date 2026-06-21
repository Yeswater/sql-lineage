package com.wateryes.sqllineage.domain.iam.model;

/**
 * 数据权限范围枚举
 */
public enum DataScopeEnum {

    /** 全部数据 */
    ALL,

    /** 自定义部门 */
    CUSTOM,

    /** 本部门 */
    DEPT,

    /** 本部门及子部门 */
    DEPT_AND_CHILD,

    /** 仅本人 */
    SELF;

    /**
     * 从字符串解析数据范围
     *
     * @param value 范围值
     * @return 数据范围；无法识别时返回 ALL
     */
    public static DataScopeEnum fromValue(String value) {
        if (value == null || value.isBlank()) {
            return ALL;
        }
        try {
            return DataScopeEnum.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ALL;
        }
    }
}
