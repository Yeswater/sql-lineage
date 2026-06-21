package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysPostUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysPostEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 系统岗位控制器
 */
@RestController
@RequestMapping("/api/v1/system/post")
public class SysPostController {

    private final SysPostUseCase sysPostUseCase;

    public SysPostController(SysPostUseCase sysPostUseCase) {
        this.sysPostUseCase = sysPostUseCase;
    }

    /**
     * 分页查询岗位
     */
    @GetMapping
    public Result<IPage<SysPostEntity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword) {
        return Result.success(sysPostUseCase.page(pageNum, pageSize, keyword));
    }

    /**
     * 查询全部岗位
     */
    @GetMapping("/all")
    public Result<List<SysPostEntity>> listAll() {
        return Result.success(sysPostUseCase.listAll());
    }

    /**
     * 按 ID 查询岗位
     */
    @GetMapping("/{id}")
    public Result<SysPostEntity> getById(@PathVariable Long id) {
        return Result.success(sysPostUseCase.getById(id));
    }

    /**
     * 创建岗位
     */
    @PostMapping
    public Result<SysPostEntity> create(@RequestBody SysPostEntity entity) {
        return Result.success(sysPostUseCase.create(entity));
    }

    /**
     * 更新岗位
     */
    @PutMapping("/{id}")
    public Result<SysPostEntity> update(@PathVariable Long id, @RequestBody SysPostEntity entity) {
        return Result.success(sysPostUseCase.update(id, entity));
    }

    /**
     * 删除岗位
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysPostUseCase.delete(id);
        return Result.success();
    }
}
