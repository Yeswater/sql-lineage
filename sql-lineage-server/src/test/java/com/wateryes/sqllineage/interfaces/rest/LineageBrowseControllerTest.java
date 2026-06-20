package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.lineage.LineageQueryService;
import com.wateryes.sqllineage.interfaces.rest.dto.LineageBrowseVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * LineageBrowseController REST 接口集成测试
 * <p>
 * 覆盖：双向浏览（T-005）、仅上游（T-006）、表不存在（T-007）。
 *
 * @author wateryes
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("LineageBrowseController REST 接口测试")
class LineageBrowseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LineageQueryService lineageQueryService;

    @Test
    @DisplayName("T-005: 浏览正向（both 方向）应返回完整上下游")
    void browse_shouldReturnCompleteStructure() throws Exception {
        var vo = LineageBrowseVO.builder()
                .upstream(List.of(
                        LineageBrowseVO.TableNode.builder().tableName("src.orders").relationType("SELECT").depth(1).build(),
                        LineageBrowseVO.TableNode.builder().tableName("src.users").relationType("SELECT").depth(1).build(),
                        LineageBrowseVO.TableNode.builder().tableName("src.products").relationType("SELECT").depth(2).build()
                ))
                .downstream(List.of(
                        LineageBrowseVO.TableNode.builder().tableName("dw.fact_order").relationType("INSERT").depth(1).build(),
                        LineageBrowseVO.TableNode.builder().tableName("dw.rpt_daily").relationType("INSERT").depth(2).build()
                ))
                .upstreamSummary("涉及 3 层、5 张上游表")
                .downstreamSummary("涉及 2 层、3 张下游表")
                .build();

        when(lineageQueryService.browse("ods.orders", "both", 10, null)).thenReturn(vo);

        mockMvc.perform(get("/api/v1/sqllineage/browse")
                        .param("tableName", "ods.orders")
                        .param("direction", "both")
                        .param("depth", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.upstream").isArray())
                .andExpect(jsonPath("$.data.upstream.length()").value(3))
                .andExpect(jsonPath("$.data.upstream[0].tableName").value("src.orders"))
                .andExpect(jsonPath("$.data.downstream").isArray())
                .andExpect(jsonPath("$.data.downstream.length()").value(2))
                .andExpect(jsonPath("$.data.upstreamSummary").value("涉及 3 层、5 张上游表"))
                .andExpect(jsonPath("$.data.downstreamSummary").value("涉及 2 层、3 张下游表"));
    }

    @Test
    @DisplayName("T-006: 仅上游方向应只返回上游数据")
    void browse_upstreamOnly_shouldReturnUpstream() throws Exception {
        var vo = LineageBrowseVO.builder()
                .upstream(List.of(
                        LineageBrowseVO.TableNode.builder().tableName("src.orders").relationType("SELECT").depth(1).build(),
                        LineageBrowseVO.TableNode.builder().tableName("src.users").relationType("SELECT").depth(1).build()
                ))
                .downstream(List.of())
                .upstreamSummary("涉及 5 层、2 张上游表")
                .downstreamSummary("无下游依赖")
                .build();

        when(lineageQueryService.browse("ods.orders", "upstream", 5, null)).thenReturn(vo);

        mockMvc.perform(get("/api/v1/sqllineage/browse")
                        .param("tableName", "ods.orders")
                        .param("direction", "upstream")
                        .param("depth", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.upstream.length()").value(2))
                .andExpect(jsonPath("$.data.downstream").isArray())
                .andExpect(jsonPath("$.data.downstream.length()").value(0))
                .andExpect(jsonPath("$.data.upstreamSummary").value("涉及 5 层、2 张上游表"))
                .andExpect(jsonPath("$.data.downstreamSummary").value("无下游依赖"));
    }

    @Test
    @DisplayName("T-007: 表不存在应返回空上下游")
    void browse_unknownTable_shouldReturnEmpty() throws Exception {
        var vo = LineageBrowseVO.builder()
                .upstream(List.of())
                .downstream(List.of())
                .upstreamSummary("未找到上游血缘关系")
                .downstreamSummary("未找到下游血缘关系")
                .build();

        when(lineageQueryService.browse("not_exist", "both", 5, null)).thenReturn(vo);

        mockMvc.perform(get("/api/v1/sqllineage/browse")
                        .param("tableName", "not_exist")
                        .param("direction", "both")
                        .param("depth", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.upstream").isArray())
                .andExpect(jsonPath("$.data.upstream.length()").value(0))
                .andExpect(jsonPath("$.data.downstream").isArray())
                .andExpect(jsonPath("$.data.downstream.length()").value(0))
                .andExpect(jsonPath("$.data.upstreamSummary").value("未找到上游血缘关系"))
                .andExpect(jsonPath("$.data.downstreamSummary").value("未找到下游血缘关系"));
    }

    @Test
    @DisplayName("T-008: CORS 预检应返回正确的跨域头")
    void corsPreflight_shouldReturnAllowOrigin() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options("/api/v1/sqllineage/browse")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("GET")));
    }
}
