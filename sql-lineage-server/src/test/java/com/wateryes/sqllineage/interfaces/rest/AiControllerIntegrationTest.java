package com.wateryes.sqllineage.interfaces.rest;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.ai.application.autofix.AutoFixUseCase;
import com.wateryes.sqllineage.ai.application.mcp.McpStatusService;
import com.wateryes.sqllineage.ai.application.realtime.RealtimeLineageService;
import com.wateryes.sqllineage.ai.application.suggestion.SchemaSuggestionUseCase;
import com.wateryes.sqllineage.ai.domain.model.AutoFixProposal;
import com.wateryes.sqllineage.ai.domain.model.McpToolDefinition;
import com.wateryes.sqllineage.ai.domain.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.ai.domain.model.SchemaSuggestion;
import com.wateryes.sqllineage.ai.domain.model.UnknownTableResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * AiController 集成测试
 * <p>
 * 使用 @SpringBootTest + @AutoConfigureMockMvc 切片测试，
 * Mock 掉所有 Service 依赖，验证 REST 接口的请求映射、参数绑定、
 * 响应格式和错误处理。使用 H2 内存数据库替代 PostgreSQL。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("AiController REST 接口集成测试")
class AiControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SchemaSuggestionUseCase schemaSuggestionUseCase;

    @MockBean
    private AutoFixUseCase autoFixUseCase;

    @MockBean
    private RealtimeLineageService realtimeLineageService;

    @MockBean
    private McpStatusService mcpStatusService;

    // ========== 智能表识别 ==========

    @Test
    @DisplayName("GET /api/v1/ai/analyses/{id}/suggest-schema 应返回 UnknownTableResult")
    void suggestSchema() throws Exception {
        UnknownTableResult mockResult = new UnknownTableResult(
                List.of("known_table"),
                List.of("unknown_table"),
                List.of(new SchemaSuggestion("unknown_table", "测试表",
                        List.of(new SchemaSuggestion.SuggestedColumn("id", "BIGINT", true, null))))
        );
        when(schemaSuggestionUseCase.suggestSchema(1L)).thenReturn(mockResult);

        mockMvc.perform(get("/api/v1/ai/analyses/1/suggest-schema"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.knownTables[0]").value("known_table"))
                .andExpect(jsonPath("$.data.unknownTables[0]").value("unknown_table"))
                .andExpect(jsonPath("$.data.suggestions[0].tableName").value("unknown_table"));
    }

    @Test
    @DisplayName("POST /api/v1/ai/metadata/confirm-schema 应返回成功")
    void confirmSchema() throws Exception {
        doNothing().when(schemaSuggestionUseCase)
                .confirmSchema(anyLong(), anyString(), anyString());

        mockMvc.perform(post("/api/v1/ai/metadata/confirm-schema")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"analysisId\":1,\"tableName\":\"target\",\"schemaJson\":\"{}\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value("Schema 已确认并创建基线元数据"));
    }

    @Test
    @DisplayName("POST /api/v1/ai/metadata/ignore-schema 应返回成功")
    void ignoreSchema() throws Exception {
        doNothing().when(schemaSuggestionUseCase)
                .ignoreSchema(anyLong(), anyString());

        mockMvc.perform(post("/api/v1/ai/metadata/ignore-schema")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"analysisId\":1,\"tableName\":\"target\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value("已忽略"));
    }

    // ========== MCP 管理 ==========

    @Test
    @DisplayName("GET /api/v1/ai/mcp/status 应返回 MCP 状态")
    void getMcpStatus() throws Exception {
        when(mcpStatusService.getStatus()).thenReturn(Map.of(
                "running", true,
                "tools", List.of(new McpToolDefinition("analyze_lineage", "测试", true, 0))
        ));

        mockMvc.perform(get("/api/v1/ai/mcp/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.running").value(true))
                .andExpect(jsonPath("$.data.tools[0].toolName").value("analyze_lineage"));
    }

    @Test
    @DisplayName("PUT /api/v1/ai/mcp/config 应返回成功")
    void updateMcpConfig() throws Exception {
        doNothing().when(mcpStatusService)
                .updateToolConfig(anyString(), anyBoolean());

        mockMvc.perform(put("/api/v1/ai/mcp/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toolName\":\"analyze_lineage\",\"enabled\":\"false\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value("MCP 配置已更新"));
    }

    // ========== 实时血缘追踪 ==========

    @Test
    @DisplayName("GET /api/v1/ai/realtime/stats 应返回统计信息")
    void getRealtimeStats() throws Exception {
        when(realtimeLineageService.getStats()).thenReturn(Map.of(
                "connected", true,
                "todayProcessed", 42,
                "pendingQueueSize", 0
        ));

        mockMvc.perform(get("/api/v1/ai/realtime/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.connected").value(true))
                .andExpect(jsonPath("$.data.todayProcessed").value(42));
    }

    @Test
    @DisplayName("GET /api/v1/ai/realtime/sql-stream 应返回 SQL 流列表")
    void getRealtimeSqlStream() throws Exception {
        RealtimeLineageEvent event = new RealtimeLineageEvent();
        event.setEventId("1");
        event.setSource("test-pg");
        event.setDialect("postgres");
        when(realtimeLineageService.getSqlStream(1, 20)).thenReturn(List.of(event));

        mockMvc.perform(get("/api/v1/ai/realtime/sql-stream")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].source").value("test-pg"));
    }

    // ========== AI 自动修复 ==========

    @Test
    @DisplayName("GET /api/v1/ai/conflicts 应返回分页 CONFLICT 列表")
    void listConflicts() throws Exception {
        Page<LineageAnalysisEntity> page = new Page<>(1, 20);
        page.setTotal(1);
        page.setRecords(List.of(LineageAnalysisEntity.builder()
                .id(1L).summary("测试冲突").build()));
        when(autoFixUseCase.listConflicts(1, 20)).thenReturn(page);

        mockMvc.perform(get("/api/v1/ai/conflicts")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("POST /api/v1/ai/conflicts/{id}/analyze 应返回修复建议")
    void analyzeConflict() throws Exception {
        AutoFixProposal proposal = new AutoFixProposal();
        proposal.setConflictAnalysisId(1L);
        proposal.setRootCause("AI 发现了遗漏");
        proposal.setConfidence(85);
        proposal.setProposedRelations(List.of(
                new AutoFixProposal.ProposedRelation("t1", "id", "t2", "id", "join")
        ));
        when(autoFixUseCase.analyze(1L)).thenReturn(proposal);

        mockMvc.perform(post("/api/v1/ai/conflicts/1/analyze"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.rootCause").value("AI 发现了遗漏"))
                .andExpect(jsonPath("$.data.confidence").value(85));
    }

    @Test
    @DisplayName("POST /api/v1/ai/conflicts/{id}/apply 应返回成功")
    void applyFix() throws Exception {
        doNothing().when(autoFixUseCase).applyFix(1L);

        mockMvc.perform(post("/api/v1/ai/conflicts/1/apply"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value("修复已应用"));
    }

    @Test
    @DisplayName("POST /api/v1/ai/conflicts/{id}/reject 应返回成功")
    void rejectFix() throws Exception {
        doNothing().when(autoFixUseCase).rejectFix(1L);

        mockMvc.perform(post("/api/v1/ai/conflicts/1/reject"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value("已拒绝"));
    }
}
