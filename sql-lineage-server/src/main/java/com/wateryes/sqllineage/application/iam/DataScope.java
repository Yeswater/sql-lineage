package com.wateryes.sqllineage.application.iam;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据权限注解：在 Mapper 查询前写入部门过滤条件到 ThreadLocal
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataScope {

    /**
     * 部门表别名（用于拼接 dept_id 条件）
     */
    String deptAlias() default "";
}
