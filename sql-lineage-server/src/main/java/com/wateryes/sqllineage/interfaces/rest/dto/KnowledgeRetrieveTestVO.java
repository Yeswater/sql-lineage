package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识召回测试响应 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeRetrieveTestVO {

    /** 查询文本 */
    private String query;

    /** 命中片段 */
    private java.util.List<KnowledgeChunkVO> hits;
}
