package com.wateryes.sqllineage.domain.iam.model;

/**
 * 通用状态枚举
 */
public enum CommonStatusEnum {

    /** 正常 / 启用 */
    ACTIVE,

    /** 停用 / 禁用 */
    DISABLED;

    /**
     * 从字符串解析状态
     *
     * @param value 状态值
     * @return 状态；无法识别时返回 ACTIVE
     */
    public static CommonStatusEnum fromValue(String value) {
        if (value == null || value.isBlank()) {
            return ACTIVE;
        }
        try {
            return CommonStatusEnum.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ACTIVE;
        }
    }
}
