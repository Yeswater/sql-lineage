package com.wateryes.sqllineage.controller;

import com.wateryes.sqllineage.entity.LineageAnalysis;
import com.wateryes.sqllineage.entity.LineageRelationEntity;
import com.wateryes.sqllineage.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.model.SqlLineageRequest;
import com.wateryes.sqllineage.model.SqlLineageResult;
import com.wateryes.sqllineage.repository.LineageAnalysisRepository;
import com.wateryes.sqllineage.repository.LineageRelationRepository;
import com.wateryes.sqllineage.repository.LineageTableNodeRepository;
import com.wateryes.sqllineage.service.SqlLineageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/sqllineage")
public class SqlLineageController {

    @Autowired
    private SqlLineageService sqlLineageService;

    @Autowired(required = false)
    private LineageAnalysisRepository analysisRepository;

    @Autowired(required = false)
    private LineageTableNodeRepository tableNodeRepository;

    @Autowired(required = false)
    private LineageRelationRepository relationRepository;

    // ---------- 分析 API ----------

    @PostMapping("/analyze")
    public ResponseEntity<SqlLineageResult> analyze(@RequestBody SqlLineageRequest request) {
        SqlLineageResult result = sqlLineageService.analyzeLineage(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/analyze/sql")
    public ResponseEntity<SqlLineageResult> analyzeSql(@RequestBody String sqlText) {
        SqlLineageResult result = sqlLineageService.analyzeLineage(sqlText);
        return ResponseEntity.ok(result);
    }

    // ---------- 查询 API（供前端调用） ----------

    @GetMapping("/analyses")
    public ResponseEntity<List<LineageAnalysis>> listAnalyses() {
        if (analysisRepository == null) {
            return ResponseEntity.ok(Collections.emptyList());
        }
        return ResponseEntity.ok(analysisRepository.findAllByOrderByCreatedAtDesc());
    }

    @GetMapping("/analyses/{id}")
    public ResponseEntity<Map<String, Object>> getAnalysisDetail(@PathVariable Long id) {
        if (analysisRepository == null) {
            return ResponseEntity.notFound().build();
        }

        Optional<LineageAnalysis> analysisOpt = analysisRepository.findById(id);
        if (analysisOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<LineageTableNodeEntity> nodes = tableNodeRepository.findByAnalysisId(id);
        List<LineageRelationEntity> relations = relationRepository.findByAnalysisId(id);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("analysis", analysisOpt.get());
        detail.put("nodes", nodes);
        detail.put("relations", relations);
        return ResponseEntity.ok(detail);
    }

    @DeleteMapping("/analyses/{id}")
    @Transactional
    public ResponseEntity<Void> deleteAnalysis(@PathVariable Long id) {
        if (analysisRepository == null) {
            return ResponseEntity.notFound().build();
        }
        if (!analysisRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        relationRepository.deleteByAnalysisId(id);
        tableNodeRepository.deleteByAnalysisId(id);
        analysisRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
