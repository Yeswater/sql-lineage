package com.wateryes.sqllineage.application.ai.suggestion;

import com.wateryes.sqllineage.application.ai.suggestion.SchemaSuggestionUseCase;
import com.wateryes.sqllineage.application.ai.rag.SchemaModelingRagService;
import com.wateryes.sqllineage.application.metadata.KnownTableResolver;
import com.wateryes.sqllineage.application.metadata.MetadataUseCase;
import com.wateryes.sqllineage.domain.ai.model.SchemaSuggestion;
import com.wateryes.sqllineage.domain.ai.model.UnknownTableResult;
import com.wateryes.sqllineage.domain.ai.port.AiSuggestionPort;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiSuggestionLogEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiSuggestionLogMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.IngestedTableEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.IngestedTableMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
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
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SchemaSuggestionUseCase 智能表识别用例测试")
class SchemaSuggestionUseCaseTest {

    @Mock
    private LineageAnalysisMapper analysisMapper;

    @Mock
    private IngestedTableMapper ingestedTableMapper;

    @Mock
    private AiSuggestionLogMapper suggestionLogMapper;

    @Mock
    private AiSuggestionPort aiSuggestionPort;

    @Mock
    private MetadataUseCase metadataUseCase;

    @Mock
    private KnownTableResolver knownTableResolver;

    @Mock
    private SchemaSuggestionValidator schemaSuggestionValidator;

    @Mock
    private SchemaModelingRagService schemaModelingRagService;

    @InjectMocks
    private SchemaSuggestionUseCase useCase;

    @Captor
    private ArgumentCaptor<AiSuggestionLogEntity> logCaptor;

    private LineageAnalysisEntity analysis;

    @BeforeEach
    void setUp() {
        analysis = LineageAnalysisEntity.builder()
                .id(1L)
                .originalSql("INSERT INTO target SELECT a.id, a.name FROM source a JOIN ref b ON a.id = b.id")
                .summary("测试分析")
                .build();
    }

    @Test
    @DisplayName("发现未知表应返回 AI schema 建议并持久化日志")
    void suggestSchemaWithUnknownTables() {
        when(analysisMapper.selectById(1L)).thenReturn(analysis);
        when(metadataUseCase.extractTableNames(anyString()))
                .thenReturn(Set.of("source", "ref", "target"));
        when(knownTableResolver.isKnownTable("source")).thenReturn(true);
        when(knownTableResolver.isKnownTable("ref")).thenReturn(true);
        when(knownTableResolver.isKnownTable("target")).thenReturn(false);

        SchemaSuggestion suggested = new SchemaSuggestion("target", "目标表",
                List.of(new SchemaSuggestion.SuggestedColumn("id", "BIGINT", true, null)));
        when(aiSuggestionPort.suggestSchema(eq("target"), anyString(), anyString(), anyString())).thenReturn(suggested);
        when(schemaModelingRagService.buildFewShotSection(eq("target"), anyString(), any())).thenReturn("");

        UnknownTableResult result = useCase.suggestSchema(1L, true);

        assertNotNull(result);
        assertEquals(2, result.getKnownTables().size());
        assertTrue(result.getKnownTables().containsAll(List.of("source", "ref")));
        assertEquals(List.of("target"), result.getUnknownTables());
        assertEquals(1, result.getSuggestions().size());
        assertEquals("target", result.getSuggestions().get(0).getTableName());

        verify(suggestionLogMapper).insert(logCaptor.capture());
        AiSuggestionLogEntity logEntity = logCaptor.getValue();
        assertEquals(1L, logEntity.getAnalysisId());
        assertEquals("target", logEntity.getTableName());
        assertEquals("PENDING", logEntity.getStatus());
    }

    @Test
    @DisplayName("所有表均已知时应返回空未知表列表")
    void suggestSchemaAllKnown() {
        when(analysisMapper.selectById(1L)).thenReturn(analysis);
        when(metadataUseCase.extractTableNames(anyString()))
                .thenReturn(Set.of("source", "ref", "target"));
        when(knownTableResolver.isKnownTable(anyString())).thenReturn(true);

        UnknownTableResult result = useCase.suggestSchema(1L, false);

        assertNotNull(result);
        assertEquals(3, result.getKnownTables().size());
        assertTrue(result.getUnknownTables().isEmpty());
        assertTrue(result.getSuggestions().isEmpty());
        verify(aiSuggestionPort, never()).suggestSchema(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("分析记录不存在应抛出异常")
    void suggestSchemaAnalysisNotFound() {
        when(analysisMapper.selectById(999L)).thenReturn(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> useCase.suggestSchema(999L, false));
        assertTrue(ex.getMessage().contains("不存在"));
    }

    @Test
    @DisplayName("确认 schema 应创建 ingested_table 并更新日志状态")
    void confirmSchema() {
        when(analysisMapper.selectById(1L)).thenReturn(analysis);
        when(metadataUseCase.extractTableNames(anyString())).thenReturn(Set.of("target"));
        AiSuggestionLogEntity logEntity = AiSuggestionLogEntity.builder()
                .id(1L).analysisId(1L).tableName("target").status("PENDING").build();
        when(suggestionLogMapper.selectList(any())).thenReturn(List.of(logEntity));

        useCase.confirmSchema(1L, "target", "[{\"columnName\":\"id\",\"inferredType\":\"BIGINT\"}]");

        verify(ingestedTableMapper).insert(any(IngestedTableEntity.class));
        assertEquals("CONFIRMED", logEntity.getStatus());
        verify(suggestionLogMapper).updateById(logEntity);
    }

    @Test
    @DisplayName("忽略 schema 应更新日志状态为 IGNORED")
    void ignoreSchema() {
        when(analysisMapper.selectById(1L)).thenReturn(analysis);
        when(metadataUseCase.extractTableNames(anyString())).thenReturn(Set.of("target"));
        AiSuggestionLogEntity logEntity = AiSuggestionLogEntity.builder()
                .id(1L).analysisId(1L).tableName("target").status("PENDING").build();
        when(suggestionLogMapper.selectList(any())).thenReturn(List.of(logEntity));

        useCase.ignoreSchema(1L, "target");

        assertEquals("IGNORED", logEntity.getStatus());
        verify(suggestionLogMapper).updateById(logEntity);
    }
}
