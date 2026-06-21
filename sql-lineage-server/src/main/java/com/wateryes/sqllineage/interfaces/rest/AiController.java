package com.wateryes.sqllineage.interfaces.rest;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.ai.AiChatSessionUseCase;
import com.wateryes.sqllineage.application.ai.AiModelUseCase;
import com.wateryes.sqllineage.application.ai.autofix.AutoFixUseCase;
import com.wateryes.sqllineage.application.ai.mcp.McpStatusService;
import com.wateryes.sqllineage.application.ai.realtime.RealtimeLineageService;
import com.wateryes.sqllineage.application.ai.suggestion.SchemaSuggestionUseCase;
import com.wateryes.sqllineage.application.ai.AiQualityMetricsService;
import com.wateryes.sqllineage.application.ai.PromptRegistryService;
import com.wateryes.sqllineage.domain.ai.model.ChatSceneMode;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.interfaces.rest.dto.AiQualityMetricsVO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptVersionVO;
import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;
import com.wateryes.sqllineage.domain.ai.model.UnknownTableResult;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeFlowGraphVO;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeSqlStreamPageVO;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.config.RealtimeProperties;
import com.wateryes.sqllineage.application.ai.LineageChatService;
import com.wateryes.sqllineage.interfaces.rest.dto.ConflictReviewVO;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiChatMessageEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiChatSessionEntity;
import com.wateryes.sqllineage.interfaces.rest.dto.ManualConflictResolveRequest;
import com.wateryes.sqllineage.interfaces.rest.dto.ChatReplyVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 智能化功能控制器
 * <p>
 * 提供智能表识别、MCP 管理、实时血缘追踪、AI 自动修复、AI 智能对话等 API。
 * 路径统一前缀 /api/v1/ai。
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    @Autowired
    private SchemaSuggestionUseCase schemaSuggestionUseCase;

    @Autowired
    private AutoFixUseCase autoFixUseCase;

    @Autowired
    private RealtimeLineageService realtimeLineageService;

    @Autowired
    private RealtimeProperties realtimeProperties;

    @Autowired
    private McpStatusService mcpStatusService;

    @Autowired
    private AiChatSessionUseCase aiChatSessionUseCase;

    @Autowired
    private AiModelUseCase aiModelUseCase;

    @Autowired(required = false)
    private LineageChatService aiChatService;

    @Autowired
    private AiQualityMetricsService aiQualityMetricsService;

    @Autowired
    private PromptRegistryService promptRegistryService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ========== 智能表识别 ==========

    /**
     * 对指定分析记录执行智能表识别——发现未知表并生成 AI schema 建议
     *
     * @param analysisId 分析记录 ID
     * @param force      false 时读 PENDING 缓存不调 AI；true 时强制重新建模
     * @return 包含已知表、未知表及 AI schema 建议的结果
     */
    @GetMapping("/analyses/{analysisId}/suggest-schema")
    public Result<UnknownTableResult> suggestSchema(@PathVariable Long analysisId,
                                                    @RequestParam(defaultValue = "false") boolean force) {
        UnknownTableResult result = schemaSuggestionUseCase.suggestSchema(analysisId, force);
        return Result.success(result);
    }

    /**
     * 确认某个未知表的 schema 建议——创建 ingested_table 记录
     *
     * @param request 包含 analysisId、tableName、schemaJson
     * @return 操作结果
     */
    @PostMapping("/metadata/confirm-schema")
    public Result<String> confirmSchema(@RequestBody Map<String, Object> request) {
        Long analysisId = Long.valueOf(request.get("analysisId").toString());
        String tableName = request.get("tableName").toString();
        String schemaJson = request.get("schemaJson") != null ? request.get("schemaJson").toString() : "{}";
        schemaSuggestionUseCase.confirmSchema(analysisId, tableName, schemaJson);
        return Result.success("Schema 已确认并创建基线元数据");
    }

    /**
     * 忽略某个未知表的 schema 建议
     *
     * @param request 包含 analysisId、tableName
     * @return 操作结果
     */
    @PostMapping("/metadata/ignore-schema")
    public Result<String> ignoreSchema(@RequestBody Map<String, Object> request) {
        Long analysisId = Long.valueOf(request.get("analysisId").toString());
        String tableName = request.get("tableName").toString();
        schemaSuggestionUseCase.ignoreSchema(analysisId, tableName);
        return Result.success("已忽略");
    }

    // ========== MCP 管理 ==========

    /**
     * 获取 MCP Server 运行状态及 Tool 列表
     *
     * @return MCP 状态信息
     */
    @GetMapping("/mcp/status")
    public Result<Map<String, Object>> getMcpStatus() {
        return Result.success(mcpStatusService.getStatus());
    }

    /**
     * 更新 MCP Tool 的启用/禁用配置
     *
     * @param request 包含 toolName、enabled
     * @return 操作结果
     */
    @PutMapping("/mcp/config")
    public Result<String> updateMcpConfig(@RequestBody Map<String, Object> request) {
        String toolName = request.get("toolName").toString();
        boolean enabled = Boolean.parseBoolean(request.get("enabled").toString());
        mcpStatusService.updateToolConfig(toolName, enabled);
        return Result.success("MCP 配置已更新");
    }

    // ========== 实时血缘追踪 ==========

    /**
     * 获取实时血缘追踪统计（连接状态、今日处理数）
     *
     * @return 实时追踪统计
     */
    @GetMapping("/realtime/stats")
    public Result<Map<String, Object>> getRealtimeStats() {
        return Result.success(realtimeLineageService.getStats());
    }

    /**
     * 分页查询实时 SQL 流记录
     *
     * @param page 页码
     * @param size 每页条数
     * @return SQL 流记录列表
     */
    @GetMapping("/realtime/sql-stream")
    public Result<RealtimeSqlStreamPageVO> getRealtimeSqlStream(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer size) {
        int pageSize = size != null ? size : realtimeProperties.getSqlStreamDefaultPageSize();
        return Result.success(realtimeLineageService.getSqlStreamPage(page, pageSize));
    }

    /**
     * 获取实时数据流图（聚合最近事件的表节点与字段关系）
     *
     * @param limit 参与聚合的最近事件条数上限
     * @return 流图数据
     */
    @GetMapping("/realtime/flow-graph")
    public Result<RealtimeFlowGraphVO> getRealtimeFlowGraph(
            @RequestParam(defaultValue = "50") int limit) {
        return Result.success(realtimeLineageService.buildFlowGraph(limit));
    }

    // ========== AI 自动修复 ==========

    /**
     * 分页查询 CONFLICT 状态的分析记录
     *
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    @GetMapping("/conflicts")
    public Result<IPage<ConflictReviewVO>> listConflicts(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "ALL") String fixAction) {
        return Result.success(autoFixUseCase.listConflictReviews(page, size, fixAction));
    }

    /**
     * AI 分析指定 CONFLICT 记录并生成修复建议
     *
     * @param id CONFLICT 分析记录 ID
     * @return AI 生成的修复建议
     */
    @PostMapping("/conflicts/{id}/analyze")
    public Result<AutoFixProposal> analyzeConflict(@PathVariable Long id) {
        return Result.success(autoFixUseCase.analyze(id));
    }

    /**
     * 采纳修复建议
     *
     * @param id CONFLICT 分析记录 ID
     * @return 操作结果
     */
    @PostMapping("/conflicts/{id}/apply")
    public Result<String> applyFix(@PathVariable Long id) {
        autoFixUseCase.applyFix(id);
        return Result.success("修复已应用");
    }

    /**
     * 拒绝修复建议
     *
     * @param id CONFLICT 分析记录 ID
     * @return 操作结果
     */
    @PostMapping("/conflicts/{id}/reject")
    public Result<String> rejectFix(@PathVariable Long id) {
        autoFixUseCase.rejectFix(id);
        return Result.success("已拒绝");
    }

    /**
     * 人工诊断冲突——采纳解析器 / 采纳 AI / 忽略
     *
     * @param id      CONFLICT 分析记录 ID
     * @param request 人工裁决请求
     * @return 操作结果
     */
    @PostMapping("/conflicts/{id}/manual-resolve")
    public Result<String> manualResolveConflict(@PathVariable Long id,
                                                @RequestBody ManualConflictResolveRequest request) {
        autoFixUseCase.manualResolve(id, request);
        return Result.success("人工诊断已提交");
    }

    // ========== AI 智能对话 ==========

    /**
     * AI 智能对话
     * <p>
     * 替换原 SystemController 中的 /api/v1/system/chat 端点。
     * 基于当前分析上下文进行智能问答。
     *
     * @param request 包含 analysisId、message、history（可选）
     * @return AI 回复内容
     */
    @PostMapping("/chat")
    public Result<ChatReplyVO> chat(@RequestBody Map<String, Object> request) {
        if (aiChatService == null) {
            return Result.error(503, "AI 聊天服务未启用");
        }

        Long analysisId = request.get("analysisId") != null
                ? Long.valueOf(request.get("analysisId").toString()) : null;
        Long sessionId = request.get("sessionId") != null
                ? Long.valueOf(request.get("sessionId").toString()) : null;
        Long modelId = request.get("modelId") != null
                ? Long.valueOf(request.get("modelId").toString()) : null;
        String message = request.get("message") != null
                ? request.get("message").toString() : "";
        String history = request.get("history") != null
                ? request.get("history").toString() : "[]";

        if (message.isBlank()) {
            return Result.badRequest("消息不能为空");
        }

        return Result.success(aiChatService.chatDetailed(
                analysisId, sessionId, modelId, message, history, parseSceneMode(request)));
    }

    /**
     * AI 智能对话 SSE 流式输出
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody Map<String, Object> request) {
        if (aiChatService == null) {
            SseEmitter emitter = new SseEmitter(0L);
            emitter.completeWithError(new IllegalStateException("AI 聊天服务未启用"));
            return emitter;
        }

        Long analysisId = request.get("analysisId") != null
                ? Long.valueOf(request.get("analysisId").toString()) : null;
        Long sessionId = request.get("sessionId") != null
                ? Long.valueOf(request.get("sessionId").toString()) : null;
        Long modelId = request.get("modelId") != null
                ? Long.valueOf(request.get("modelId").toString()) : null;
        String message = request.get("message") != null
                ? request.get("message").toString() : "";
        String history = request.get("history") != null
                ? request.get("history").toString() : "[]";

        SseEmitter emitter = new SseEmitter(180_000L);
        if (message.isBlank()) {
            try {
                emitter.send(SseEmitter.event().name("error").data("消息不能为空"));
            } catch (IOException ignored) {
                /* ignore */
            }
            emitter.complete();
            return emitter;
        }

        CompletableFuture.runAsync(() -> {
            try {
                ChatReplyVO result = aiChatService.streamChat(
                        analysisId, sessionId, modelId, message, history,
                        parseSceneMode(request),
                        chunk -> {
                            try {
                                emitter.send(SseEmitter.event().data(chunk));
                            } catch (IOException e) {
                                throw new RuntimeException(e);
                            }
                        });
                emitter.send(SseEmitter.event()
                        .name("done")
                        .data(objectMapper.writeValueAsString(result)));
                emitter.complete();
            } catch (Exception e) {
                try {
                    emitter.send(SseEmitter.event().name("error").data(
                            e.getMessage() != null ? e.getMessage() : "流式对话失败"));
                } catch (IOException ignored) {
                    /* ignore */
                }
                emitter.completeWithError(e);
            }
        });
        return emitter;
    }

    // ========== AI 对话会话 ==========

    /**
     * 当前用户的会话列表
     */
    @GetMapping("/chat/sessions")
    public Result<List<AiChatSessionEntity>> listChatSessions() {
        return Result.success(aiChatSessionUseCase.listMySessions());
    }

    /**
     * 创建对话会话
     */
    @PostMapping("/chat/sessions")
    public Result<AiChatSessionEntity> createChatSession(@RequestBody Map<String, Object> body) {
        String title = body.get("title") != null ? body.get("title").toString() : null;
        Long analysisId = body.get("analysisId") != null ? Long.valueOf(body.get("analysisId").toString()) : null;
        Long modelId = body.get("modelId") != null ? Long.valueOf(body.get("modelId").toString()) : null;
        return Result.success(aiChatSessionUseCase.createSession(title, analysisId, modelId));
    }

    /**
     * 会话消息列表
     */
    @GetMapping("/chat/sessions/{sessionId}/messages")
    public Result<List<AiChatMessageEntity>> listChatMessages(@PathVariable Long sessionId) {
        return Result.success(aiChatSessionUseCase.listMessages(sessionId));
    }

    /**
     * 删除会话
     */
    @DeleteMapping("/chat/sessions/{sessionId}")
    public Result<String> deleteChatSession(@PathVariable Long sessionId) {
        aiChatSessionUseCase.deleteSession(sessionId);
        return Result.success("已删除");
    }

    // ========== AI 质量看板 ==========

    /**
     * AI 质量指标聚合（看板只读）
     */
    @GetMapping("/quality/metrics")
    public Result<AiQualityMetricsVO> getQualityMetrics() {
        return Result.success(aiQualityMetricsService.getMetrics());
    }

    /**
     * 当前 Prompt 版本列表（只读）
     */
    @GetMapping("/prompts/versions")
    public Result<PromptVersionVO.ListResponse> listPromptVersions() {
        List<PromptVersionVO> items = new ArrayList<>();
        for (PromptKey key : PromptKey.values()) {
            String content = promptRegistryService.getPrompt(key);
            String preview = content != null && content.length() > 120
                    ? content.substring(0, 120) + "..." : content;
            items.add(PromptVersionVO.builder()
                    .promptKey(key.getConfigKey())
                    .label(key.name())
                    .version(promptRegistryService.getVersion(key))
                    .contentPreview(preview)
                    .build());
        }
        return Result.success(PromptVersionVO.ListResponse.builder().prompts(items).build());
    }

    private ChatSceneMode parseSceneMode(Map<String, Object> request) {
        if (request.get("sceneMode") == null) {
            return ChatSceneMode.CHAT;
        }
        return ChatSceneMode.fromCode(request.get("sceneMode").toString());
    }
}
