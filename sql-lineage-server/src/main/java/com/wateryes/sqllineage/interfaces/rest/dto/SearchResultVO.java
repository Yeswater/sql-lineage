package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 全局搜索响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultVO {

    /** 表搜索结果 */
    private List<TableSearchItemVO> tables;

    /** 分析记录搜索结果 */
    private List<AnalysisSearchItemVO> analyses;

    /** 血缘浏览搜索结果 */
    private List<BrowseSearchItemVO> browseItems;

    /** 命中总数 */
    private int total;
}
