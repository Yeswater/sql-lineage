package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.LineageRelation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TableLineageFuser 单元测试
 * <p>
 * 覆盖：仅 Parser、仅 AI、两者都有（含去重）、两者都 null
 */
@DisplayName("TableLineageFuser 表级融合器测试")
class TableLineageFuserTest {

    private TableLineageFuser fuser;

    @BeforeEach
    void setUp() {
        fuser = new TableLineageFuser();
    }

    @Test
    @DisplayName("仅 Parser 表返回 Parser 结果")
    void onlyParser() {
        var tables = fuser.fuse(
                List.of(createTable("t1", "SOURCE")),
                null
        );
        assertEquals(1, tables.size());
        assertEquals("t1", tables.get(0).getTableName());
    }

    @Test
    @DisplayName("仅 AI 表返回 AI 结果")
    void onlyAi() {
        var tables = fuser.fuse(
                null,
                List.of(createTable("t1", "SOURCE"))
        );
        assertEquals(1, tables.size());
        assertEquals("t1", tables.get(0).getTableName());
    }

    @Test
    @DisplayName("两者都 null 返回空列表")
    void bothNull() {
        var tables = fuser.fuse(null, null);
        assertTrue(tables.isEmpty());
    }

    @Test
    @DisplayName("两表相同应去重")
    void dedup() {
        var tables = fuser.fuse(
                List.of(createTable("t1", "SOURCE")),
                List.of(createTable("t1", "SOURCE"))
        );
        assertEquals(1, tables.size());
    }

    @Test
    @DisplayName("AI 应补充 Parser 没有的表")
    void aiSupplements() {
        var tables = fuser.fuse(
                List.of(createTable("t1", "SOURCE")),
                List.of(createTable("t2", "SOURCE"))
        );
        assertEquals(2, tables.size());
    }

    private static com.wateryes.sqllineage.domain.lineage.model.LineageTableNode createTable(String name, String type) {
        return com.wateryes.sqllineage.domain.lineage.model.LineageTableNode.builder()
                .tableName(name).type(type).build();
    }
}
