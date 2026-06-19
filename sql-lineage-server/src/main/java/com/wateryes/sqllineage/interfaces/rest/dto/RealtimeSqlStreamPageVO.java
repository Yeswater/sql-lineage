package com.wateryes.sqllineage.interfaces.rest.dto;

import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 实时 SQL 流分页结果 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeSqlStreamPageVO {

    /** 当前页记录 */
    private List<RealtimeLineageEvent> records;

    /** 总记录数 */
    private long total;

    /** 当前页码 */
    private int page;

    /** 每页条数 */
    private int size;
}
