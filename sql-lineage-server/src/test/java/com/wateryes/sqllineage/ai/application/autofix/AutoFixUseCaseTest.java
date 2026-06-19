package com.wateryes.sqllineage.ai.application.autofix;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.ai.domain.model.AutoFixProposal;
import com.wateryes.sqllineage.ai.domain.port.AutoFixPort;
import com.wateryes.sqllineage.ai.infrastructure.persistence.entity.AutoFixLogEntity;
import com.wateryes.sqllineage.ai.infrastructure.persistence.mapper.AutoFixLogMapper;
import com.wateryes.sqllineage.domain.lineage.model.ConfidenceLevel;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * AutoFixUseCase 单元测试
 * <p>
 * 覆盖：CONFLICT 列表查询、AI 分析、采纳修复、拒绝修复、分析记录不存在
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AutoFixUseCase AI 自动修复用例测试")
class AutoFixUseCaseTest {

    @Mock
    private LineageAnalysisMapper analysisMapper;

    @Mock
    private LineageRelationMapper relationMapper;

    @Mock
    private AutoFixLogMapper autoFixLogMapper;

    @Mock
    private AutoFixPort autoFixPort;

    @InjectMocks
    private AutoFixUseCase useCase;

    @Captor
    private ArgumentCaptor<AutoFixLogEntity> logCaptor;

    private LineageAnalysisEntity conflictAnalysis;

    @BeforeEach
    void setUp() {
        conflictAnalysis = LineageAnalysisEntity.builder()
                .id(1L)
                .originalSql("SELECT a.id FROM t1 a JOIN t2 b ON a.id = b.id")
                .confidence(ConfidenceLevel.CONFLICT.name())
                .parserRawJson("{\"sourceTables\":[{\"tableName\":\"t1\"}]}")
                .aiRawResponse("{\"sourceTables\":[{\"tableName\":\"t1\"},{\"tableName\":\"t2\"}]}")
                .build();
    }

    @Test
    @DisplayName("listConflicts 应查询 CONFLICT 状态的记录")
    void listConflicts() {
        Page<LineageAnalysisEntity> pageResult = new Page<>(1, 20);
        pageResult.setRecords(List.of(conflictAnalysis));
        when(analysisMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(pageResult);

        IPage<LineageAnalysisEntity> result = useCase.listConflicts(1, 20);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        assertEquals(ConfidenceLevel.CONFLICT.name(), result.getRecords().get(0).getConfidence());
    }

    @Test
    @DisplayName("AI 分析 CONFLICT 应生成修复建议并持久化日志")
    void analyze() {
        when(analysisMapper.selectById(1L)).thenReturn(conflictAnalysis);

        AutoFixProposal mockProposal = new AutoFixProposal();
        mockProposal.setConflictAnalysisId(1L);
        mockProposal.setRootCause("AI 发现了 t2 表");
        mockProposal.setConfidence(85);
        mockProposal.setProposedRelations(List.of(
                new AutoFixProposal.ProposedRelation("t1", "id", "t2", "id", "join")
        ));
        when(autoFixPort.analyzeConflict(eq(1L), anyString(), anyString(), anyString()))
                .thenReturn(mockProposal);

        AutoFixProposal result = useCase.analyze(1L);

        assertNotNull(result);
        assertEquals(1L, result.getConflictAnalysisId());
        assertEquals("AI 发现了 t2 表", result.getRootCause());
        assertEquals(85, result.getConfidence());

        verify(autoFixLogMapper).insert(logCaptor.capture());
        AutoFixLogEntity logEntity = logCaptor.getValue();
        assertEquals(1L, logEntity.getConflictAnalysisId());
        assertEquals("PENDING", logEntity.getFixAction());
    }

    @Test
    @DisplayName("分析不存在的 CONFLICT 记录应抛出异常")
    void analyzeNotFound() {
        when(analysisMapper.selectById(999L)).thenReturn(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> useCase.analyze(999L));
        assertTrue(ex.getMessage().contains("不存在"));
    }

    @Test
    @DisplayName("applyFix 应写入 lineage_relation 并更新日志为 APPLIED")
    void applyFix() {
        AutoFixLogEntity logEntity = AutoFixLogEntity.builder()
                .id(1L).conflictAnalysisId(1L)
                .proposedFixJson("[{\"sourceTable\":\"t1\",\"sourceColumn\":\"id\",\"targetTable\":\"t2\",\"targetColumn\":\"id\",\"relationType\":\"join\"}]")
                .fixAction("PENDING")
                .build();
        when(autoFixLogMapper.selectList(any())).thenReturn(List.of(logEntity));

        useCase.applyFix(1L);

        verify(relationMapper).insert(any(LineageRelationEntity.class));
        assertEquals("APPLIED", logEntity.getFixAction());
        verify(autoFixLogMapper).updateById(logEntity);
    }

    @Test
    @DisplayName("rejectFix 应更新日志为 REJECTED")
    void rejectFix() {
        AutoFixLogEntity logEntity = AutoFixLogEntity.builder()
                .id(1L).conflictAnalysisId(1L).fixAction("PENDING").build();
        when(autoFixLogMapper.selectList(any())).thenReturn(List.of(logEntity));

        useCase.rejectFix(1L);

        assertEquals("REJECTED", logEntity.getFixAction());
        verify(autoFixLogMapper).updateById(logEntity);
    }
}
