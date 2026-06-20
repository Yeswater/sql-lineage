package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.datasource.DatasourceMetadataSyncUseCase;
import com.wateryes.sqllineage.application.datasource.DatasourceUseCase;
import com.wateryes.sqllineage.application.datasource.MetadataBrowseFilterUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
import com.wateryes.sqllineage.interfaces.rest.dto.DatasourceSyncResultVO;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 数据源管理控制器
 * <p>
 * RESTful CRUD + 元数据同步
 *
 * @author wateryes
 */
@RestController
@RequestMapping("/api/v1/datasources")
public class DatasourceController {

    private final DatasourceUseCase datasourceUseCase;
    private final DatasourceMetadataSyncUseCase metadataSyncUseCase;
    private final MetadataBrowseFilterUseCase browseFilterUseCase;

    public DatasourceController(DatasourceUseCase datasourceUseCase,
                                DatasourceMetadataSyncUseCase metadataSyncUseCase,
                                MetadataBrowseFilterUseCase browseFilterUseCase) {
        this.datasourceUseCase = datasourceUseCase;
        this.metadataSyncUseCase = metadataSyncUseCase;
        this.browseFilterUseCase = browseFilterUseCase;
    }

    /** 查询数据源列表 */
    @GetMapping
    public Result<List<DatasourceEntity>> list() {
        return Result.success(datasourceUseCase.listAll());
    }

    /** 查询单个数据源 */
    @GetMapping("/{id}")
    public Result<DatasourceEntity> getById(@PathVariable Long id) {
        return Result.success(datasourceUseCase.getById(id));
    }

    /** 创建数据源 */
    @PostMapping
    public Result<DatasourceEntity> create(@RequestBody DatasourceEntity entity) {
        return Result.success(datasourceUseCase.create(entity));
    }

    /** 更新数据源 */
    @PutMapping("/{id}")
    public Result<DatasourceEntity> update(@PathVariable Long id, @RequestBody DatasourceEntity entity) {
        return Result.success(datasourceUseCase.update(id, entity));
    }

    /** 删除数据源 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        datasourceUseCase.delete(id);
        return Result.success();
    }

    /**
     * 手动同步数据源元数据
     *
     * @param id 数据源 ID
     * @return 同步摘要
     */
    @PostMapping("/{id}/sync")
    public Result<DatasourceSyncResultVO> syncMetadata(@PathVariable Long id) {
        return Result.success(metadataSyncUseCase.syncMetadata(id));
    }

    /** 列出数据源下已同步的 schema */
    @GetMapping("/{id}/schemas")
    public Result<List<String>> listSchemas(@PathVariable Long id) {
        return Result.success(browseFilterUseCase.listSchemas(id));
    }

    /** 列出数据源下的表（可选 schema） */
    @GetMapping("/{id}/tables")
    public Result<List<String>> listTables(@PathVariable Long id,
                                          @RequestParam(required = false) String schema) {
        return Result.success(browseFilterUseCase.listTables(id, schema));
    }

    /** 列出表的列名 */
    @GetMapping("/{id}/columns")
    public Result<List<String>> listColumns(@PathVariable Long id,
                                           @RequestParam(required = false) String schema,
                                           @RequestParam String table) {
        return Result.success(browseFilterUseCase.listColumns(id, schema, table));
    }
}
