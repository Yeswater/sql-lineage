package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageRequest;
import com.wateryes.sqllineage.domain.lineage.model.SqlLineageResult;
import com.wateryes.sqllineage.infrastructure.persistence.repository.IngestedTableRepository;
import com.wateryes.sqllineage.infrastructure.persistence.repository.LineageAnalysisRepository;
import com.wateryes.sqllineage.infrastructure.persistence.repository.LineageRelationRepository;
import com.wateryes.sqllineage.infrastructure.persistence.repository.LineageTableNodeRepository;
import com.wateryes.sqllineage.application.lineage.port.LineageAnalysisPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * SQL 血缘分析控制器
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/sqllineage")
public class LineageController {

    @Autowired
    private LineageAnalysisPort sqlLineageService;

    @Autowired
    private LineageAnalysisRepository analysisRepository;

    @Autowired
    private LineageTableNodeRepository tableNodeRepository;

    @Autowired
    private LineageRelationRepository relationRepository;

    @Autowired
    private IngestedTableRepository ingestedTableRepository;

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
     * 分页查询分析历史列表
     */
    @GetMapping("/analyses")
    public Result<Page<LineageAnalysisEntity>> listAnalyses(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return Result.success(analysisRepository.findAllByOrderByCreatedAtDesc(pageable));
    }

    /**
     * 查询分析详情（含与本次分析相关的基线元数据）
     */
    @GetMapping("/analyses/{id}")
    public Result<Map<String, Object>> getAnalysisDetail(@PathVariable Long id) {
        Optional<LineageAnalysisEntity> analysisOpt = analysisRepository.findById(id);
        if (analysisOpt.isEmpty()) {
            return Result.notFound("分析记录不存在，id=" + id);
        }

        List<LineageTableNodeEntity> nodes = tableNodeRepository.findByAnalysisId(id);
        List<LineageRelationEntity> relations = relationRepository.findByAnalysisId(id);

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
                    .flatMap(name -> ingestedTableRepository.findByTableName(name).stream())
                    .toList();
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("analysis", analysisOpt.get());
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
        if (!analysisRepository.existsById(id)) {
            return Result.notFound("分析记录不存在，id=" + id);
        }
        relationRepository.deleteByAnalysisId(id);
        tableNodeRepository.deleteByAnalysisId(id);
        analysisRepository.deleteById(id);
        return Result.success();
    }
}
