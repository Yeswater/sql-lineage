package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysUserUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统用户控制器
 */
@RestController
@RequestMapping("/api/v1/system/user")
public class SysUserController {

    private final SysUserUseCase sysUserUseCase;

    public SysUserController(SysUserUseCase sysUserUseCase) {
        this.sysUserUseCase = sysUserUseCase;
    }

    /**
     * 分页查询用户
     */
    @GetMapping
    public Result<IPage<SysUserEntity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword) {
        return Result.success(sysUserUseCase.page(pageNum, pageSize, keyword));
    }

    /**
     * 按 ID 查询用户
     */
    @GetMapping("/{id}")
    public Result<SysUserEntity> getById(@PathVariable Long id) {
        return Result.success(sysUserUseCase.getById(id));
    }

    /**
     * 创建用户
     */
    @PostMapping
    public Result<SysUserEntity> create(@RequestBody SysUserEntity entity) {
        return Result.success(sysUserUseCase.create(entity));
    }

    /**
     * 更新用户
     */
    @PutMapping("/{id}")
    public Result<SysUserEntity> update(@PathVariable Long id, @RequestBody SysUserEntity entity) {
        return Result.success(sysUserUseCase.update(id, entity));
    }

    /**
     * 删除用户
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysUserUseCase.delete(id);
        return Result.success();
    }
}
