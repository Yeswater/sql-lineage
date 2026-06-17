package com.wateryes.sqllineage.controller;

import com.wateryes.easyexcel.common.BizCode;
import com.wateryes.easyexcel.common.BusinessException;
import com.wateryes.easyexcel.common.Result;
import com.wateryes.sqllineage.entity.IngestedTable;
import com.wateryes.sqllineage.model.TableSchema;
import com.wateryes.sqllineage.service.MetadataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 基线元数据管理控制器
 * <p>
 * 提供元数据导入、查询、删除 API，供前端管理存量表/视图结构。
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/sqllineage/metadata")
public class MetadataController {

    @Autowired
    private MetadataService metadataService;

    /**
     * 列出所有基线元数据
     */
    @GetMapping
    public Result<List<IngestedTable>> listAll() {
        return Result.success(metadataService.listAll());
    }

    /**
     * 单条添加或更新基线元数据
     */
    @PostMapping
    public Result<IngestedTable> saveOrUpdate(@RequestBody IngestedTable table) {
        if (table.getTableName() == null || table.getTableName().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "表名不能为空");
        }
        if (table.getColumns() == null || table.getColumns().isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "列定义不能为空");
        }
        IngestedTable saved = metadataService.saveOrUpdate(table);
        return Result.success(saved);
    }

    /**
     * 批量添加基线元数据
     */
    @PostMapping("/batch")
    public Result<List<IngestedTable>> batchSave(@RequestBody List<IngestedTable> tables) {
        if (tables == null || tables.isEmpty()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "元数据列表不能为空");
        }
        List<IngestedTable> saved = tables.stream()
                .peek(t -> {
                    if (t.getTableName() == null || t.getTableName().isBlank()) {
                        throw new BusinessException(BizCode.BAD_REQUEST, "表名不能为空");
                    }
                })
                .map(metadataService::saveOrUpdate)
                .toList();
        return Result.success(saved);
    }

    /**
     * 删除基线元数据
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        metadataService.deleteById(id);
        return Result.success();
    }

    /**
     * 从 SQL 文本提取表名（调试/预览用）
     */
    @PostMapping("/extract-tables")
    public Result<List<String>> extractTables(@RequestBody String sqlText) {
        if (sqlText == null || sqlText.isBlank()) {
            throw new BusinessException(BizCode.SQL_EMPTY);
        }
        var tableNames = metadataService.extractTableNames(sqlText);
        return Result.success(List.copyOf(tableNames));
    }

    /**
     * 为指定表名构建 TableSchema（预览用）
     */
    @PostMapping("/context")
    public Result<List<TableSchema>> buildContext(@RequestBody List<String> tableNames) {
        if (tableNames == null || tableNames.isEmpty()) {
            return Result.success(List.of());
        }
        List<TableSchema> schemas = metadataService.buildContextForTables(
                new java.util.LinkedHashSet<>(tableNames));
        return Result.success(schemas);
    }
}
