package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.lineage.LineageQueryService;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.interfaces.rest.dto.GlobalLineageGraphVO;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageBrowseVO;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/**
 * 血缘浏览控制器——提供统一的上下游血缘查询入口
 * <p>
 * 合并 ImpactController（影响分析/下游）和 TraceController（溯源分析/上游）的功能。
 * 前端通过此端点一次请求即可获取指定表的完整上下游血缘关系。
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/sqllineage/browse")
public class LineageBrowseController {

    private final LineageQueryService lineageQueryService;

    public LineageBrowseController(LineageQueryService lineageQueryService) {
        this.lineageQueryService = lineageQueryService;
    }

    /**
     * 浏览血缘关系
     *
     * @param tableName 被分析的表名
     * @param direction 查询方向：upstream（仅上游）/ downstream（仅下游）/ both（上下游，默认）
     * @param depth      最大遍历深度（默认 10）
     * @param columnName 可选列名，指定时额外返回列级直接关系
     * @return 包含上下游血缘关系的浏览结果
     */
    @GetMapping
    public Result<LineageBrowseVO> browse(
            @RequestParam String tableName,
            @RequestParam(defaultValue = "both") String direction,
            @RequestParam(defaultValue = "10") int depth,
            @RequestParam(required = false) String columnName) {
        LineageBrowseVO vo = lineageQueryService.browse(tableName, direction, depth, columnName);
        return Result.success(vo);
    }

    /**
     * 全局表级血缘图谱
     *
     * @param datasourceId 可选数据源 ID，限定为已同步元数据表范围
     * @return 图谱节点与边
     */
    @GetMapping("/global-graph")
    public Result<GlobalLineageGraphVO> globalGraph(
            @RequestParam(required = false) Long datasourceId) {
        return Result.success(lineageQueryService.globalGraph(datasourceId));
    }

    /**
     * 查询指定表参与列级血缘的列名集合（用于元数据树高亮）
     *
     * @param tableName 表名
     * @return 列名列表
     */
    @GetMapping("/lineage-columns")
    public Result<List<String>> lineageColumns(@RequestParam String tableName) {
        return Result.success(lineageQueryService.listLineageColumnsByTable(tableName));
    }
}
