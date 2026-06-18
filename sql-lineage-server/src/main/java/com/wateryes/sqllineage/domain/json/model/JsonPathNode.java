package com.wateryes.sqllineage.domain.json.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * JSON 路径节点——表示 JSON 中的一个数据结构节点（树形 + 展平两种用途）
 * <p>
 * 用于 JSON 结构发现 API 的返回值：
 * <ul>
 *   <li>树形结构：通过 {@link #children} 形成嵌套树，前端用 ElTree 渲染</li>
 *   <li>展平列表：所有叶子数组路径平铺在 {@link JsonStructureResult#paths} 中</li>
 * </ul>
 *
 * @author wateryes
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JsonPathNode {

    /** 当前节点的键名（如 "data"、"items"） */
    private String key;

    /** 展示标签（如 "data: Array[100]"、"result: Object"） */
    private String label;

    /** JSON Path 表达式（如 "$.data.items"） */
    private String path;

    /** 节点类型：ARRAY / OBJECT / VALUE */
    private String type;

    /** 嵌套深度（根为 1） */
    private int level;

    /** 数组元素个数（仅 ARRAY 类型有效） */
    private int itemCount;

    /** 数组元素的字段名列表（仅 ARRAY 且元素为 Object 时有效） */
    private List<String> sampleKeys;

    /** 预览数据行（前 3 条，仅 ARRAY 且元素为 Object 时有效） */
    private List<Map<String, String>> previewRows;

    /** 子节点列表（树形结构） */
    private List<JsonPathNode> children;

    /** 是否可选为数据源（仅 ARRAY 且元素为 Object 或 String 时为 true） */
    private boolean selectable;

    /** 数组元素类型：OBJECT（对象元素）/ STRING（字符串元素）/ VALUE（其他） */
    private String elementType;
}
