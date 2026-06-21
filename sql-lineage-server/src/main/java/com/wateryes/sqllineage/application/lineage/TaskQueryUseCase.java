package com.wateryes.sqllineage.application.lineage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisFlowNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.util.SqlStatementValidator;
import com.wateryes.sqllineage.interfaces.rest.dto.AnalysisSubTaskVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 批处理任务查询用例——供 system/integration 等多 Controller 复用
 */
@Service
public class TaskQueryUseCase {

    private static final String NODE_PERSIST = "persist_result";
    private static final String NODE_END = "__end__";
    private static final String NODE_CHECK_DUP = "check_duplicate";
    private static final String NODE_EXTRACT = "extract_tables";
    private static final String NODE_NORMALIZE = "normalize_sql";

    @Autowired
    private AnalysisTaskService taskService;

    @Autowired
    private AnalysisErrorLogService errorLogService;

    @Autowired
    private AnalysisFlowNodeService flowNodeService;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    /**
     * 列出批次任务下的 SQL 子任务（优先从 analysis_flow_node 聚合）
     *
     * @param batchTaskId 批次任务 ID
     * @return 子任务列表
     */
    public List<AnalysisSubTaskVO> listSubTasks(String batchTaskId) {
        Map<String, AnalysisSubTaskVO> merged = new HashMap<>();

        List<AnalysisFlowNodeEntity> subNodes = flowNodeService.findSubTaskNodes(batchTaskId);
        Map<String, List<AnalysisFlowNodeEntity>> grouped = subNodes.stream()
                .collect(Collectors.groupingBy(AnalysisFlowNodeEntity::getTaskId));

        for (Map.Entry<String, List<AnalysisFlowNodeEntity>> entry : grouped.entrySet()) {
            String subTaskId = entry.getKey();
            List<AnalysisFlowNodeEntity> nodes = entry.getValue();
            Long analysisId = nodes.stream()
                    .map(AnalysisFlowNodeEntity::getAnalysisId)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);

            String sqlPreview = extractSqlPreview(nodes);
            if (!SqlStatementValidator.isLikelySql(sqlPreview)) {
                sqlPreview = "";
            }

            AnalysisSubTaskVO vo = AnalysisSubTaskVO.builder()
                    .batchTaskId(batchTaskId)
                    .subTaskId(subTaskId)
                    .sqlIndex(parseSqlIndex(subTaskId, batchTaskId))
                    .analysisId(analysisId)
                    .sqlPreview(sqlPreview)
                    .status(deriveSubTaskStatus(nodes))
                    .flowNodeCount(nodes.size())
                    .createdAt(nodes.stream()
                            .map(AnalysisFlowNodeEntity::getStartedAt)
                            .filter(Objects::nonNull)
                            .min(Comparator.naturalOrder())
                            .orElse(null))
                    .build();

            enrichFromAnalysis(vo);
            attachFailureMessageFromNodes(vo, nodes);
            if (shouldIncludeSubTask(vo)) {
                merged.put(subTaskId, vo);
            }
        }

        // 兼容：仅有 analysis 记录、尚无 flow 前缀节点的历史数据
        List<LineageAnalysisEntity> analyses = analysisMapper.selectList(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getTaskId, batchTaskId)
                        .orderByAsc(LineageAnalysisEntity::getId));
        int index = 0;
        for (LineageAnalysisEntity entity : analyses) {
            String subTaskId = AnalysisFlowNodeService.buildSubTaskId(batchTaskId, index);
            if (!merged.containsKey(subTaskId)) {
                AnalysisSubTaskVO vo = AnalysisSubTaskVO.builder()
                        .batchTaskId(batchTaskId)
                        .subTaskId(subTaskId)
                        .sqlIndex(index)
                        .analysisId(entity.getId())
                        .sqlPreview(truncate(entity.getOriginalSql(), 120))
                        .confidence(entity.getConfidence())
                        .status("COMPLETED")
                        .flowNodeCount(0)
                        .createdAt(entity.getCreatedAt())
                        .build();
                if (shouldIncludeSubTask(vo)) {
                    merged.put(subTaskId, vo);
                }
            }
            index++;
        }

        // 失败记录：合并到已有子任务，避免重复行
        List<AnalysisErrorLogEntity> errors = errorLogService.findByTaskId(batchTaskId);
        for (AnalysisErrorLogEntity error : errors) {
            if ("RESOLVED".equals(error.getRetryStatus())) {
                continue;
            }
            mergeErrorLog(merged, batchTaskId, error);
        }

        return merged.values().stream()
                .sorted(Comparator
                        .comparing(AnalysisSubTaskVO::getSqlIndex, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(AnalysisSubTaskVO::getSubTaskId, Comparator.nullsLast(String::compareTo)))
                .collect(Collectors.toList());
    }

    private void mergeErrorLog(Map<String, AnalysisSubTaskVO> merged, String batchTaskId,
                               AnalysisErrorLogEntity error) {
        String sqlText = error.getSqlText();
        if (!SqlStatementValidator.isLikelySql(sqlText)) {
            return;
        }
        Optional<AnalysisSubTaskVO> matched = merged.values().stream()
                .filter(vo -> sameSqlPreview(vo.getSqlPreview(), sqlText)
                        || sameSqlPreview(vo.getSqlPreview(), truncate(sqlText, 120)))
                .findFirst();
        if (matched.isPresent()) {
            AnalysisSubTaskVO vo = matched.get();
            vo.setStatus("FAILED");
            vo.setErrorMessage(truncate(error.getErrorMessage(), 200));
            if (!SqlStatementValidator.isLikelySql(vo.getSqlPreview())) {
                vo.setSqlPreview(truncate(sqlText, 120));
            }
            return;
        }
        String errSubTaskId = batchTaskId + "#err-" + error.getId();
        if (merged.containsKey(errSubTaskId)) {
            return;
        }
        merged.put(errSubTaskId, AnalysisSubTaskVO.builder()
                .batchTaskId(batchTaskId)
                .subTaskId(errSubTaskId)
                .analysisId(null)
                .sqlIndex(null)
                .sqlPreview(truncate(sqlText, 120))
                .errorMessage(truncate(error.getErrorMessage(), 200))
                .status("FAILED")
                .flowNodeCount(0)
                .createdAt(error.getCreatedAt())
                .build());
    }

    private boolean sameSqlPreview(String preview, String sql) {
        if (preview == null || sql == null) {
            return false;
        }
        String a = preview.trim();
        String b = sql.trim();
        if (a.equals(b)) {
            return true;
        }
        return b.startsWith(a.replace("...", "")) || a.startsWith(b.substring(0, Math.min(b.length(), a.length())));
    }

    private boolean shouldIncludeSubTask(AnalysisSubTaskVO vo) {
        if (SqlStatementValidator.isLikelySql(vo.getSqlPreview())) {
            return true;
        }
        return vo.getErrorMessage() != null && !vo.getErrorMessage().isBlank();
    }

    private void attachFailureMessageFromNodes(AnalysisSubTaskVO vo, List<AnalysisFlowNodeEntity> nodes) {
        if (!"FAILED".equals(vo.getStatus())) {
            return;
        }
        nodes.stream()
                .filter(n -> "FAILED".equals(n.getNodeStatus()))
                .map(AnalysisFlowNodeEntity::getErrorMessage)
                .filter(Objects::nonNull)
                .filter(msg -> !msg.isBlank())
                .findFirst()
                .ifPresent(msg -> vo.setErrorMessage(truncate(msg, 200)));
    }

    private void enrichFromAnalysis(AnalysisSubTaskVO vo) {
        if (vo.getAnalysisId() == null) {
            return;
        }
        LineageAnalysisEntity entity = analysisMapper.selectById(vo.getAnalysisId());
        if (entity == null) {
            return;
        }
        vo.setConfidence(entity.getConfidence());
        if (SqlStatementValidator.isLikelySql(entity.getOriginalSql())) {
            vo.setSqlPreview(truncate(entity.getOriginalSql(), 120));
        } else if (vo.getSqlPreview() == null || vo.getSqlPreview().isBlank()) {
            vo.setSqlPreview("");
        }
    }

    private String deriveSubTaskStatus(List<AnalysisFlowNodeEntity> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return "PENDING";
        }
        if (nodes.stream().anyMatch(n -> "FAILED".equals(n.getNodeStatus()))) {
            return "FAILED";
        }
        Optional<AnalysisFlowNodeEntity> endNode = nodes.stream()
                .filter(n -> NODE_END.equals(n.getNodeName()))
                .findFirst();
        if (endNode.isPresent()) {
            String endStatus = endNode.get().getNodeStatus();
            if ("FAILED".equals(endStatus)) {
                return "FAILED";
            }
            return "COMPLETED";
        }
        if (isInferredEndReached(nodes)) {
            return "COMPLETED";
        }
        if (nodes.stream().anyMatch(n -> "RUNNING".equals(n.getNodeStatus()))) {
            return "RUNNING";
        }
        if (nodes.stream().anyMatch(n -> n.getNodeStatus() != null && !"PENDING".equals(n.getNodeStatus()))) {
            return "RUNNING";
        }
        return "PENDING";
    }

    /**
     * 兼容历史数据：无 __end__ 记录时根据末节点推断是否已到达 END
     */
    private boolean isInferredEndReached(List<AnalysisFlowNodeEntity> nodes) {
        boolean persistDone = nodes.stream().anyMatch(n ->
                NODE_PERSIST.equals(n.getNodeName()) && "COMPLETED".equals(n.getNodeStatus()));
        if (persistDone) {
            return true;
        }
        boolean dupSkipped = nodes.stream().anyMatch(n ->
                NODE_CHECK_DUP.equals(n.getNodeName()) && "SKIPPED".equals(n.getNodeStatus()));
        boolean extractStarted = nodes.stream().anyMatch(n ->
                NODE_EXTRACT.equals(n.getNodeName())
                        && n.getNodeStatus() != null
                        && !"PENDING".equals(n.getNodeStatus()));
        return dupSkipped && !extractStarted;
    }

    private String extractSqlPreview(List<AnalysisFlowNodeEntity> nodes) {
        Optional<String> fromNormalize = nodes.stream()
                .filter(n -> NODE_NORMALIZE.equals(n.getNodeName()))
                .map(AnalysisFlowNodeEntity::getInputData)
                .map(FlowNodeLogHelper::extractSqlFromNodeInput)
                .filter(s -> !s.isBlank())
                .findFirst();
        if (fromNormalize.isPresent()) {
            return fromNormalize.get();
        }
        return nodes.stream()
                .filter(n -> !NODE_END.equals(n.getNodeName()))
                .map(AnalysisFlowNodeEntity::getInputData)
                .map(FlowNodeLogHelper::extractSqlFromNodeInput)
                .filter(s -> !s.isBlank())
                .filter(SqlStatementValidator::isLikelySql)
                .findFirst()
                .orElse("");
    }

    private Integer parseSqlIndex(String subTaskId, String batchTaskId) {
        if (subTaskId == null || batchTaskId == null || !subTaskId.startsWith(batchTaskId + "#")) {
            return null;
        }
        String suffix = subTaskId.substring(batchTaskId.length() + 1);
        if (suffix.startsWith("err-")) {
            return null;
        }
        try {
            return Integer.parseInt(suffix);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    /**
     * 查询任务详情（含错误日志与流程节点）
     *
     * @param taskId 任务 ID
     * @return 详情 Map，不存在时返回 empty
     */
    public Optional<Map<String, Object>> getTaskDetail(String taskId) {
        Optional<com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisTaskEntity> taskOpt =
                taskService.findByTaskId(taskId);
        if (taskOpt.isEmpty()) {
            return Optional.empty();
        }

        List<AnalysisErrorLogEntity> errors = errorLogService.findByTaskId(taskId);
        List<AnalysisFlowNodeEntity> flowNodes = flowNodeService.findByTaskId(taskId);

        Map<String, Object> detail = new HashMap<>();
        detail.put("task", taskOpt.get());
        detail.put("errors", errors);
        detail.put("flowNodes", flowNodes);
        return Optional.of(detail);
    }
}
