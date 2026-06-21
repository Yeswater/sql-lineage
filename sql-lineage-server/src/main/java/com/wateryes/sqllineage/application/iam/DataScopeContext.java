package com.wateryes.sqllineage.application.iam;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 数据权限 ThreadLocal 上下文
 */
public final class DataScopeContext {

    private static final ThreadLocal<Boolean> ALL_DATA = new ThreadLocal<>();
    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<Set<Long>> DEPT_IDS = new ThreadLocal<>();

    private DataScopeContext() {
    }

    /**
     * 标记可查看全部数据
     */
    public static void setAllData(boolean allData) {
        ALL_DATA.set(allData);
    }

    /**
     * 是否可查看全部数据
     */
    public static boolean isAllData() {
        return Boolean.TRUE.equals(ALL_DATA.get());
    }

    /**
     * 设置仅本人数据时的用户 ID
     */
    public static void setUserId(Long userId) {
        USER_ID.set(userId);
    }

    /**
     * 获取仅本人数据时的用户 ID
     */
    public static Long getUserId() {
        return USER_ID.get();
    }

    /**
     * 设置可访问的部门 ID 集合
     */
    public static void setDeptIds(Set<Long> deptIds) {
        DEPT_IDS.set(deptIds != null ? new HashSet<>(deptIds) : new HashSet<>());
    }

    /**
     * 获取可访问的部门 ID 集合
     */
    public static Set<Long> getDeptIds() {
        Set<Long> ids = DEPT_IDS.get();
        return ids != null ? ids : Collections.emptySet();
    }

    /**
     * 清理 ThreadLocal，防止泄漏
     */
    public static void clear() {
        ALL_DATA.remove();
        USER_ID.remove();
        DEPT_IDS.remove();
    }
}
