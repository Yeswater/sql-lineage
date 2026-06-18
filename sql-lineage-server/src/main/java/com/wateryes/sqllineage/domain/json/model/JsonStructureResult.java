package com.wateryes.sqllineage.domain.json.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * JSON 结构发现结果
 * <p>
 * 上传 JSON 文件后，后端扫描所有可用数组路径并返回此结构：
 * <ul>
 *   <li>{@link #structureTree} 用于前端 ElTree 渲染树形选择器</li>
 *   <li>{@link #paths} 为展平的叶子数组路径列表，方便快速定位</li>
 * </ul>
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JsonStructureResult {

    /** 文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private long fileSize;

    /** 树形结构（根节点，前端 ElTree 直接使用） */
    private JsonPathNode structureTree;

    /** 展平的叶子数组路径列表 */
    private List<JsonPathNode> paths;

    /** 可选的数组路径总数 */
    private int totalSelectable;
}
