package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ColumnLineageFuser 单元测试
 * <p>
 * 覆盖：Parser 为主、AI 补充、冲突标记、全 null
 */
@DisplayName("ColumnLineageFuser 字段级融合器测试")
class ColumnLineageFuserTest {

    private ColumnLineageFuser fuser;

    @BeforeEach
    void setUp() {
        fuser = new ColumnLineageFuser();
    }

    private LineageRelation rel(String src, String srcCol, String tgt, String tgtCol) {
        return LineageRelation.builder()
                .sourceTable(src).sourceColumn(srcCol)
                .targetTable(tgt).targetColumn(tgtCol)
                .build();
    }

    @Test
    @DisplayName("Parser 为主，AI 补充新增的关系")
    void parserDominantAiSupplements() {
        var result = fuser.fuse(
                List.of(rel("t1", "a", null, "a")),
                List.of(rel("t2", "b", null, "b"))
        );
        assertEquals(2, result.get(0).size(), "应合并 parser(1条) + ai(1条) = 2条");
        assertTrue(result.get(1).isEmpty(), "不应有冲突");
    }

    @Test
    @DisplayName("两者同映射不应冲突")
    void sameMappingNoConflict() {
        var result = fuser.fuse(
                List.of(rel("t1", "a", null, "a")),
                List.of(rel("t1", "a", null, "a"))
        );
        assertEquals(1, result.get(0).size());
        assertTrue(result.get(1).isEmpty());
    }

    @Test
    @DisplayName("同 key（源列和目标列均相同）的重复映射不应冲突")
    void sameKeyMappingShouldNotConflict() {
        var result = fuser.fuse(
                List.of(rel("t1", "a", null, "x")),
                List.of(rel("t1", "a", null, "x")) // 完全相同的映射
        );
        assertEquals(1, result.get(0).size());
        assertTrue(result.get(1).isEmpty());
    }

    @Test
    @DisplayName("不同 key 的映射应合并（AI 补充 parser 没有的新关系）")
    void differentKeyShouldSupplement() {
        // t1.a→.x 与 t1.b→.y 的 key 不同，AI 补充
        var result = fuser.fuse(
                List.of(rel("t1", "a", null, "x")),
                List.of(rel("t1", "b", null, "y"))
        );
        assertEquals(2, result.get(0).size(), "不同 key 应合并");
        assertTrue(result.get(1).isEmpty());
    }

    @Test
    @DisplayName("两者都 null 返回空")
    void bothNull() {
        var result = fuser.fuse(null, null);
        assertTrue(result.get(0).isEmpty());
        assertTrue(result.get(1).isEmpty());
    }

    @Test
    @DisplayName("仅 Parser 返回 Parser 结果")
    void onlyParser() {
        var result = fuser.fuse(
                List.of(rel("t1", "a", null, "a")),
                null
        );
        assertEquals(1, result.get(0).size());
        assertTrue(result.get(1).isEmpty());
    }
}
