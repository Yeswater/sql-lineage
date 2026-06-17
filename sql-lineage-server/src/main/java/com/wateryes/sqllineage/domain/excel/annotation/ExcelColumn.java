package com.wateryes.sqllineage.domain.excel.annotation;

import java.lang.annotation.*;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ExcelColumn {

    String value() default "";

    int index() default -1;

    boolean required() default false;
}
