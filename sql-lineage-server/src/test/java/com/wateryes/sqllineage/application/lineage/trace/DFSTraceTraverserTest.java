package com.wateryes.sqllineage.application.lineage.trace;

import com.wateryes.sqllineage.domain.lineage.model.TraceResult;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * DFS 上游遍历算法单元测试
 */
@ExtendWith(MockitoExtension.class)
class DFSTraceTraverserTest {

    @Mock
    private LineageRelationMapper relationMapper;

    @InjectMocks
    private DFSTraceTraverser traverser;

    private LineageRelationEntity relation1;
    private LineageRelationEntity relation2;
    private LineageRelationEntity relation3;

    @BeforeEach
    void setUp() {
        relation1 = new LineageRelationEntity();
        relation1.setId(1L);
        relation1.setSourceTable("ods.orders");
        relation1.setTargetTable("dwd.fact_order");
        relation1.setRelationType("INSERT_SELECT");

        relation2 = new LineageRelationEntity();
        relation2.setId(2L);
        relation2.setSourceTable("dwd.fact_order");
        relation2.setTargetTable("dws.ws_order_daily");
        relation2.setRelationType("INSERT_SELECT");

        relation3 = new LineageRelationEntity();
        relation3.setId(3L);
        relation3.setSourceTable("dws.ws_order_daily");
        relation3.setTargetTable("ads.rpt_trade_analysis");
        relation3.setRelationType("INSERT_SELECT");
    }

    @Test
    void shouldFindDirectUpstream() {
        when(relationMapper.selectByTargetTable("dwd.fact_order")).thenReturn(List.of(relation1));

        List<TraceResult.UpstreamTable> result = traverser.traverse("dwd.fact_order", 10);

        assertEquals(1, result.size());
        assertEquals("ods.orders", result.get(0).getTableName());
        assertEquals(1, result.get(0).getDepth());
    }

    @Test
    void shouldFindMultiHopUpstream() {
        when(relationMapper.selectByTargetTable("ads.rpt_trade_analysis"))
                .thenReturn(List.of(relation3));
        when(relationMapper.selectByTargetTable("dws.ws_order_daily"))
                .thenReturn(List.of(relation2));
        when(relationMapper.selectByTargetTable("dwd.fact_order"))
                .thenReturn(List.of(relation1));

        List<TraceResult.UpstreamTable> result = traverser.traverse("ads.rpt_trade_analysis", 10);

        assertEquals(3, result.size());
    }

    @Test
    void shouldReturnEmptyWhenNoUpstream() {
        when(relationMapper.selectByTargetTable("nonexistent_table"))
                .thenReturn(List.of());

        List<TraceResult.UpstreamTable> result = traverser.traverse("nonexistent_table", 10);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldRespectMaxDepth() {
        when(relationMapper.selectByTargetTable("ads.rpt_trade_analysis"))
                .thenReturn(List.of(relation3));

        List<TraceResult.UpstreamTable> result = traverser.traverse("ads.rpt_trade_analysis", 1);

        assertEquals(1, result.size());
        assertEquals("dws.ws_order_daily", result.get(0).getTableName());
    }

    @Test
    void shouldDetectCycle() {
        LineageRelationEntity cycleRel1 = new LineageRelationEntity();
        cycleRel1.setId(10L);
        cycleRel1.setSourceTable("table_a");
        cycleRel1.setTargetTable("table_b");

        LineageRelationEntity cycleRel2 = new LineageRelationEntity();
        cycleRel2.setId(11L);
        cycleRel2.setSourceTable("table_b");
        cycleRel2.setTargetTable("table_c");

        LineageRelationEntity cycleRel3 = new LineageRelationEntity();
        cycleRel3.setId(12L);
        cycleRel3.setSourceTable("table_c");
        cycleRel3.setTargetTable("table_a");

        when(relationMapper.selectByTargetTable("table_a")).thenReturn(List.of(cycleRel3));
        when(relationMapper.selectByTargetTable("table_b")).thenReturn(List.of(cycleRel1));
        when(relationMapper.selectByTargetTable("table_c")).thenReturn(List.of(cycleRel2));

        List<TraceResult.UpstreamTable> result = traverser.traverse("table_a", 10);

        // DFS traverses: table_a → table_c → table_b → table_a (cycle)
        // which produces table_c (depth 1), table_b (depth 2), table_a (depth 3)
        assertEquals(3, result.size());
    }

    @Test
    void shouldHaveCorrectDepth() {
        when(relationMapper.selectByTargetTable("ads.rpt_trade_analysis"))
                .thenReturn(List.of(relation3));
        when(relationMapper.selectByTargetTable("dws.ws_order_daily"))
                .thenReturn(List.of(relation2));
        when(relationMapper.selectByTargetTable("dwd.fact_order"))
                .thenReturn(List.of(relation1));

        List<TraceResult.UpstreamTable> result = traverser.traverse("ads.rpt_trade_analysis", 10);

        for (TraceResult.UpstreamTable ut : result) {
            if (ut.getTableName().equals("dws.ws_order_daily")) {
                assertEquals(1, ut.getDepth());
            } else if (ut.getTableName().equals("dwd.fact_order")) {
                assertEquals(2, ut.getDepth());
            } else if (ut.getTableName().equals("ods.orders")) {
                assertEquals(3, ut.getDepth());
            }
        }
    }

    @Test
    void shouldReturnEmptyForBlankInput() {
        assertTrue(traverser.traverse("", 10).isEmpty());
        assertTrue(traverser.traverse("table", 0).isEmpty());
    }
}
