package com.wateryes.sqllineage.application.integration;

import com.wateryes.sqllineage.application.integration.model.IntegrationRequest;
import com.wateryes.sqllineage.application.integration.model.IntegrationResult;
import com.wateryes.sqllineage.domain.json.model.JsonStructureResult;
import org.springframework.web.multipart.MultipartFile;

/**
 * JSON 导入血缘分析用例接口
 * <p>
 * 提供两种能力：
 * <ul>
 *   <li>发现 JSON 结构：上传文件后返回所有可用数组路径，供前端树形选择</li>
 *   <li>JSON 血缘分析：按选定路径解析 JSON 生成 SQL，异步发送到 RocketMQ</li>
 * </ul>
 *
 * @author wateryes
 */
public interface JsonSqlLineageUseCase {

    /**
     * 发现 JSON 文件中的可用数据结构
     * <p>
     * 扫描 JSON 树，返回所有元素为 Object 的数组路径（树形+展平），
     * 前端可据此渲染路径选择器让用户选择数据源。
     *
     * @param file 上传的 JSON 文件
     * @return JSON 结构发现结果
     */
    JsonStructureResult discoverStructure(MultipartFile file);

    /**
     * 按选定路径解析 JSON 并执行全链路血缘分析
     * <p>
     * 流程：解析 JSON 数组 → 生成 INSERT SQL → 发送到 RocketMQ 异步处理。
     * 与 Excel 导入共享同一套 MQ + StateGraph 下游链路。
     *
     * @param file    上传的 JSON 文件
     * @param request 集成请求（含 jsonPath、tableName、columnMapping 等）
     * @return 集成分析结果
     */
    IntegrationResult processJsonFile(MultipartFile file, IntegrationRequest request);
}
