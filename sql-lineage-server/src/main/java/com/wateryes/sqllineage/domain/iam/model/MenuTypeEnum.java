package com.wateryes.sqllineage.domain.iam.model;

/**
 * 菜单类型枚举
 */
public enum MenuTypeEnum {

    /** 目录 */
    M,

    /** 菜单 */
    C,

    /** 按钮 */
    F;

    /**
     * 从字符串解析菜单类型
     *
     * @param value 类型值
     * @return 菜单类型；无法识别时返回 C
     */
    public static MenuTypeEnum fromValue(String value) {
        if (value == null || value.isBlank()) {
            return C;
        }
        try {
            return MenuTypeEnum.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return C;
        }
    }
}
