package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ConflictDetector 单元测试
 * <p>
 * 覆盖：Parser 独有、AI 独有、两者不同映射、完全一致、全部 null
 */
@DisplayName("ConflictDetector 冲突检测器测试")
class ConflictDetectorTest {

    private ConflictDetector detector;

    @BeforeEach
    void setUp() {
        detector = new ConflictDetector();
    }

    private LineageRelation rel(String src, String srcCol, String tgt, String tgtCol) {
        return LineageRelation.builder()
                .sourceTable(src).sourceColumn(srcCol)
                .targetTable(tgt).targetColumn(tgtCol)
                .build();
    }

    @Test
    @DisplayName("Parser 独有关系应标记为冲突")
    void parserOnlyShouldBeConflict() {
        List<String> conflicts = detector.detect(
                List.of(rel("t1", "a", null, "a")),
                null
        );
        assertEquals(1, conflicts.size());
        assertTrue(conflicts.get(0).contains("仅传统解析器识别"));
    }

    @Test
    @DisplayName("AI 独有关系应标记为冲突")
    void aiOnlyShouldBeConflict() {
        List<String> conflicts = detector.detect(
                null,
                List.of(rel("t1", "a", null, "a"))
        );
        assertEquals(1, conflicts.size());
        assertTrue(conflicts.get(0).contains("仅 AI 识别"));
    }

    @Test
    @DisplayName("两者完全一致应无冲突")
    void identicalNoConflict() {
        List<String> conflicts = detector.detect(
                List.of(rel("t1", "a", null, "a")),
                List.of(rel("t1", "a", null, "a"))
        );
        assertTrue(conflicts.isEmpty());
    }

    @Test
    @DisplayName("不同 key 应分别标记为各自独有")
    void differentKeysSeparateConflicts() {
        // parser: t1.a→.x, AI: t1.b→.y → 两个不同的关系
        List<String> conflicts = detector.detect(
                List.of(rel("t1", "a", null, "x")),
                List.of(rel("t1", "b", null, "y"))
        );
        assertEquals(2, conflicts.size(), "双方各有独有关系");
        assertTrue(conflicts.get(0).contains("仅传统解析器识别"));
        assertTrue(conflicts.get(1).contains("仅 AI 识别"));
    }

    @Test
    @DisplayName("完全相同的 key 不会被标记为不一致（key 已包含全部映射信息）")
    void identicalKeyNotConflict() {
        List<String> conflicts = detector.detect(
                List.of(rel("t1", "a", null, "x")),
                List.of(rel("t1", "a", null, "x"))
        );
        assertTrue(conflicts.isEmpty());
    }

    @Test
    @DisplayName("全部 null 应返回空列表")
    void allNull() {
        assertTrue(detector.detect(null, null).isEmpty());
    }
}
