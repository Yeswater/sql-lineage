package com.wateryes.sqllineage.interfaces.rest;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageRequest;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.AnalysisErrorLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * SQL 血缘分析控制器
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/sqllineage")
public class LineageController {

    private static final Logger log = LoggerFactory.getLogger(LineageController.class);

    @Autowired
    private LineageAnalysisPort sqlLineageService;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    @Autowired
    private IngestedTableMapper ingestedTableMapper;

    @Autowired(required = false)
    private AnalysisErrorLogMapper errorLogMapper;

    // ---------- 分析 API ----------

    /**
     * 分析血缘（请求体方式）
     */
    @PostMapping("/analyze")
    public Result<SqlLineageResult> analyze(@RequestBody SqlLineageRequest request) {
        if (request.getSqlText() == null || request.getSqlText().isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY);
        }
        SqlLineageResult result = sqlLineageService.analyzeLineage(request);
        return Result.success(result);
    }

    /**
     * 分析血缘（直接传 SQL 文本）
     */
    @PostMapping("/analyze/sql")
    public Result<SqlLineageResult> analyzeSql(@RequestBody String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY);
        }
        SqlLineageResult result = sqlLineageService.analyzeLineage(sqlText);
        return Result.success(result);
    }

    // ---------- 查询 API（供前端调用） ----------

    /**
     * 工作台统计数据
     */
    @GetMapping("/dashboard/stats")
    public Result<Map<String, Object>> dashboardStats() {
        long totalAnalyses = analysisMapper.selectCount(null);

        LambdaQueryWrapper<LineageAnalysisEntity> todayQw = new LambdaQueryWrapper<>();
        todayQw.ge(LineageAnalysisEntity::getCreatedAt, LocalDateTime.of(LocalDate.now(), LocalTime.MIN));
        long todayAnalyses = analysisMapper.selectCount(todayQw);

        long tableCount = tableNodeMapper.selectCount(null);

        long errorCount = 0;
        if (errorLogMapper != null) {
            errorCount = errorLogMapper.selectCount(null);
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalAnalyses", totalAnalyses);
        stats.put("todayAnalyses", todayAnalyses);
        stats.put("tableCount", tableCount);
        stats.put("errorCount", errorCount);
        return Result.success(stats);
    }

    /**
     * 分页查询分析历史列表（page 为 1-indexed，前端 1 表示第一页）
     */
    @GetMapping("/analyses")
    public Result<IPage<LineageAnalysisEntity>> listAnalyses(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<LineageAnalysisEntity> pageParam = new Page<>(page, size);
        IPage<LineageAnalysisEntity> result = analysisMapper.selectPageByOrderByCreatedAtDesc(pageParam);
        return Result.success(result);
    }

    /**
     * 查询分析详情（含与本次分析相关的基线元数据）
     */
    @GetMapping("/analyses/{id}")
    public Result<Map<String, Object>> getAnalysisDetail(@PathVariable Long id) {
        LineageAnalysisEntity analysis = analysisMapper.selectById(id);
        if (analysis == null) {
            return Result.notFound("分析记录不存在，id=" + id);
        }

        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(id);
        List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(id);

        // 收集所有涉及的表名，查询对应的基线元数据
        Set<String> tableNames = new LinkedHashSet<>();
        for (LineageTableNodeEntity node : nodes) {
            if (node.getTableName() != null) {
                tableNames.add(node.getTableName());
            }
        }
        List<IngestedTableEntity> ingestedTables = new ArrayList<>();
        if (!tableNames.isEmpty()) {
            ingestedTables = tableNames.stream()
                    .flatMap(name -> ingestedTableMapper.selectByTableName(name).stream())
                    .toList();
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("analysis", analysis);
        detail.put("nodes", nodes);
        detail.put("relations", relations);
        detail.put("ingestedTables", ingestedTables);
        return Result.success(detail);
    }

    /**
     * 删除分析记录
     */
    @DeleteMapping("/analyses/{id}")
    @Transactional
    public Result<Void> deleteAnalysis(@PathVariable Long id) {
        if (analysisMapper.selectById(id) == null) {
            return Result.notFound("分析记录不存在，id=" + id);
        }
        relationMapper.deleteByAnalysisId(id);
        tableNodeMapper.deleteByAnalysisId(id);
        analysisMapper.deleteById(id);
        return Result.success();
    }
}
