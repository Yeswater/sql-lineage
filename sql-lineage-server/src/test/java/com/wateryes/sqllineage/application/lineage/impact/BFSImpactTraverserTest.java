package com.wateryes.sqllineage.application.lineage.impact;

import com.wateryes.sqllineage.domain.lineage.model.ImpactResult;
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
 * BFS 下游遍历算法单元测试
 */
@ExtendWith(MockitoExtension.class)
class BFSImpactTraverserTest {

    @Mock
    private LineageRelationMapper relationMapper;

    @InjectMocks
    private BFSImpactTraverser traverser;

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
    void shouldFindDirectDownstream() {
        when(relationMapper.selectBySourceTable("ods.orders")).thenReturn(List.of(relation1));

        List<ImpactResult.DownstreamTable> result = traverser.traverse("ods.orders", 10);

        assertEquals(1, result.size());
        assertEquals("dwd.fact_order", result.get(0).getTableName());
        assertEquals(1, result.get(0).getDepth());
    }

    @Test
    void shouldFindMultiHopDownstream() {
        when(relationMapper.selectBySourceTable("ods.orders"))
                .thenReturn(List.of(relation1));
        when(relationMapper.selectBySourceTable("dwd.fact_order"))
                .thenReturn(List.of(relation2));
        when(relationMapper.selectBySourceTable("dws.ws_order_daily"))
                .thenReturn(List.of(relation3));

        List<ImpactResult.DownstreamTable> result = traverser.traverse("ods.orders", 10);

        assertEquals(3, result.size());
    }

    @Test
    void shouldReturnEmptyWhenNoDownstream() {
        when(relationMapper.selectBySourceTable("nonexistent_table"))
                .thenReturn(List.of());

        List<ImpactResult.DownstreamTable> result = traverser.traverse("nonexistent_table", 10);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldRespectMaxDepth() {
        when(relationMapper.selectBySourceTable("ods.orders"))
                .thenReturn(List.of(relation1));

        List<ImpactResult.DownstreamTable> result = traverser.traverse("ods.orders", 1);

        assertEquals(1, result.size());
        assertEquals("dwd.fact_order", result.get(0).getTableName());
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

        when(relationMapper.selectBySourceTable("table_a")).thenReturn(List.of(cycleRel1));
        when(relationMapper.selectBySourceTable("table_b")).thenReturn(List.of(cycleRel2));
        when(relationMapper.selectBySourceTable("table_c")).thenReturn(List.of(cycleRel3));

        List<ImpactResult.DownstreamTable> result = traverser.traverse("table_a", 10);

        // 由于循环检测，table_a 被跳过
        assertEquals(2, result.size());
    }

    @Test
    void shouldHaveCorrectDepth() {
        when(relationMapper.selectBySourceTable("ods.orders"))
                .thenReturn(List.of(relation1));
        when(relationMapper.selectBySourceTable("dwd.fact_order"))
                .thenReturn(List.of(relation2));
        when(relationMapper.selectBySourceTable("dws.ws_order_daily"))
                .thenReturn(List.of(relation3));

        List<ImpactResult.DownstreamTable> result = traverser.traverse("ods.orders", 10);

        for (ImpactResult.DownstreamTable dt : result) {
            if (dt.getTableName().equals("dwd.fact_order")) {
                assertEquals(1, dt.getDepth());
            } else if (dt.getTableName().equals("dws.ws_order_daily")) {
                assertEquals(2, dt.getDepth());
            } else if (dt.getTableName().equals("ads.rpt_trade_analysis")) {
                assertEquals(3, dt.getDepth());
            }
        }
    }

    @Test
    void shouldReturnEmptyForBlankInput() {
        assertTrue(traverser.traverse("", 10).isEmpty());
        assertTrue(traverser.traverse(null, 10).isEmpty());
    }
}
