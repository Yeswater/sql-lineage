package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页结果 VO
 *
 * @param <T> 列表元素类型
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResultVO<T> {

    /** 当前页数据 */
    private List<T> content;

    /** 总条数 */
    private long totalElements;

    /** 总页数 */
    private long totalPages;

    /** 当前页码 */
    private int page;

    /** 每页条数 */
    private int size;
}
