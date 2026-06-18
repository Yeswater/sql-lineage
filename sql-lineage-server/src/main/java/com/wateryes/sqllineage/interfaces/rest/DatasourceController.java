package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.datasource.DatasourceUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.persistence.entity.DatasourceEntity;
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

    public DatasourceController(DatasourceUseCase datasourceUseCase) {
        this.datasourceUseCase = datasourceUseCase;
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
}
