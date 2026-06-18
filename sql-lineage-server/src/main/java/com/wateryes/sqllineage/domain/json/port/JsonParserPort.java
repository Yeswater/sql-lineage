package com.wateryes.sqllineage.domain.json.port;

import com.wateryes.sqllineage.domain.json.model.JsonImportResult;
import com.wateryes.sqllineage.domain.json.model.JsonParseConfig;
import com.wateryes.sqllineage.domain.json.model.JsonStructureResult;
import com.wateryes.sqllineage.domain.excel.model.SqlGenerateConfig;

import java.io.InputStream;

/**
 * JSON 解析服务端口
 * <p>
 * 提供两种能力：
 * <ul>
 *   <li>发现 JSON 结构：扫描所有可用数组路径，返回树形+展平结构</li>
 *   <li>解析 JSON 生成 SQL：按指定路径提取数组元素，生成 INSERT 语句</li>
 * </ul>
 *
 * @author wateryes
 */
public interface JsonParserPort {

    /**
     * 发现 JSON 文件中的可用数据结构
     * <p>
     * 扫描 JSON 树，找到所有元素为 Object 的数组，返回树形结构和展平路径列表。
     * 递归遍历时忽略 null 和原始值类型的节点。
     *
     * @param inputStream JSON 文件输入流
     * @param fileName    文件名（用于结果展示）
     * @return JSON 结构发现结果（含树形结构和展平路径列表）
     */
    JsonStructureResult discoverStructure(InputStream inputStream, String fileName);

    /**
     * 按指定 JSON Path 解析数组并生成 INSERT SQL
     * <p>
     * 从 JSON 中定位到 {@link JsonParseConfig#jsonPath} 指定的数组，
     * 遍历数组元素，每条元素作为一行数据生成 INSERT SQL。
     *
     * @param inputStream JSON 文件输入流
     * @param parseConfig 解析配置（JSON Path、字段映射等）
     * @param sqlConfig   SQL 生成配置（表名等）
     * @return JSON 导入结果（含记录数和 SQL 语句列表）
     */
    JsonImportResult parseAndGenerateSql(InputStream inputStream,
                                         JsonParseConfig parseConfig,
                                         SqlGenerateConfig sqlConfig);
}
