package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysRoleUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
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
 * 系统角色控制器
 */
@RestController
@RequestMapping("/api/v1/system/role")
public class SysRoleController {

    private final SysRoleUseCase sysRoleUseCase;

    public SysRoleController(SysRoleUseCase sysRoleUseCase) {
        this.sysRoleUseCase = sysRoleUseCase;
    }

    /**
     * 分页查询角色
     */
    @GetMapping
    public Result<IPage<SysRoleEntity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword) {
        return Result.success(sysRoleUseCase.page(pageNum, pageSize, keyword));
    }

    /**
     * 查询全部角色
     */
    @GetMapping("/all")
    public Result<List<SysRoleEntity>> listAll() {
        return Result.success(sysRoleUseCase.listAll());
    }

    /**
     * 按 ID 查询角色
     */
    @GetMapping("/{id}")
    public Result<SysRoleEntity> getById(@PathVariable Long id) {
        return Result.success(sysRoleUseCase.getById(id));
    }

    /**
     * 创建角色
     */
    @PostMapping
    public Result<SysRoleEntity> create(@RequestBody SysRoleEntity entity) {
        return Result.success(sysRoleUseCase.create(entity));
    }

    /**
     * 更新角色
     */
    @PutMapping("/{id}")
    public Result<SysRoleEntity> update(@PathVariable Long id, @RequestBody SysRoleEntity entity) {
        return Result.success(sysRoleUseCase.update(id, entity));
    }

    /**
     * 删除角色
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysRoleUseCase.delete(id);
        return Result.success();
    }
}
