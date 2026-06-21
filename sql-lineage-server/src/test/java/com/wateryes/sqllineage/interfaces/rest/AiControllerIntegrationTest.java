package com.wateryes.sqllineage.interfaces.rest;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.application.ai.autofix.AutoFixUseCase;
import com.wateryes.sqllineage.application.ai.mcp.McpStatusService;
import com.wateryes.sqllineage.application.ai.realtime.RealtimeLineageService;
import com.wateryes.sqllineage.application.ai.suggestion.SchemaSuggestionUseCase;
import com.wateryes.sqllineage.domain.ai.model.AutoFixProposal;
import com.wateryes.sqllineage.domain.ai.model.McpToolDefinition;
import com.wateryes.sqllineage.domain.ai.model.RealtimeLineageEvent;
import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;
import com.wateryes.sqllineage.domain.ai.model.UnknownTableResult;
import com.wateryes.sqllineage.interfaces.rest.dto.RealtimeSqlStreamPageVO;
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

    @Test
    @DisplayName("GET /api/v1/ai/analyses/{id}/suggest-schema 应返回 UnknownTableResult")
    void suggestSchema() throws Exception {
        UnknownTableResult mockResult = new UnknownTableResult(
                List.of("known_table"),
                List.of("unknown_table"),
                List.of(new SchemaSuggestion("unknown_table", "测试表",
                        List.of(new SchemaSuggestion.SuggestedColumn("id", "BIGINT", true, null))))
        );
        when(schemaSuggestionUseCase.suggestSchema(1L, false)).thenReturn(mockResult);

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
    @DisplayName("GET /api/v1/ai/realtime/sql-stream 应返回 SQL 流分页")
    void getRealtimeSqlStream() throws Exception {
        RealtimeLineageEvent event = new RealtimeLineageEvent();
        event.setEventId("1");
        event.setSource("test-pg");
        event.setDialect("postgres");
        RealtimeSqlStreamPageVO page = RealtimeSqlStreamPageVO.builder()
                .records(List.of(event))
                .total(1)
                .page(1)
                .size(20)
                .build();
        when(realtimeLineageService.getSqlStreamPage(1, 20)).thenReturn(page);

        mockMvc.perform(get("/api/v1/ai/realtime/sql-stream")
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.records[0].source").value("test-pg"));
    }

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
