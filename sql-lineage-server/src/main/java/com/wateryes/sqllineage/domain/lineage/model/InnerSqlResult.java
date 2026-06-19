package com.wateryes.sqllineage.domain.lineage.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 存储过程内部 SQL 分析结果
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InnerSqlResult {

    /** SQL 序号（从 0 开始） */
    private int index;

    /** SQL 文本原文 */
    private String sqlText;

    /** 该 SQL 的血缘分析结果 */
    private SqlLineageResult lineage;

    /** 分析状态：SUCCESS / FAILED */
    private String status;

    /** 失败时的错误信息 */
    private String error;
}
