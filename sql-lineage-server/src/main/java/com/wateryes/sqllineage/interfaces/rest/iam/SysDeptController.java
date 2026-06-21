package com.wateryes.sqllineage.interfaces.rest.iam;

import com.wateryes.sqllineage.application.iam.SysDeptUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDeptEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统部门控制器
 */
@RestController
@RequestMapping("/api/v1/system/dept")
public class SysDeptController {

    private final SysDeptUseCase sysDeptUseCase;

    public SysDeptController(SysDeptUseCase sysDeptUseCase) {
        this.sysDeptUseCase = sysDeptUseCase;
    }

    /**
     * 查询部门列表
     */
    @GetMapping
    public Result<List<SysDeptEntity>> listAll() {
        return Result.success(sysDeptUseCase.listAll());
    }

    /**
     * 按 ID 查询部门
     */
    @GetMapping("/{id}")
    public Result<SysDeptEntity> getById(@PathVariable Long id) {
        return Result.success(sysDeptUseCase.getById(id));
    }

    /**
     * 创建部门
     */
    @PostMapping
    public Result<SysDeptEntity> create(@RequestBody SysDeptEntity entity) {
        return Result.success(sysDeptUseCase.create(entity));
    }

    /**
     * 更新部门
     */
    @PutMapping("/{id}")
    public Result<SysDeptEntity> update(@PathVariable Long id, @RequestBody SysDeptEntity entity) {
        return Result.success(sysDeptUseCase.update(id, entity));
    }

    /**
     * 删除部门
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysDeptUseCase.delete(id);
        return Result.success();
    }
}
