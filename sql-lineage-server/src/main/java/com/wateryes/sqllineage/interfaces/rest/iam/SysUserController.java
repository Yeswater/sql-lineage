package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysUserUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysUserDetailVO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysUserResetPasswordRequest;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysUserSaveRequest;
import org.springframework.security.access.prepost.PreAuthorize;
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
    @PreAuthorize("hasAuthority('system:user:list')")
    public Result<IPage<SysUserEntity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword) {
        return Result.success(sysUserUseCase.page(pageNum, pageSize, keyword));
    }

    /**
     * 查询用户详情（含角色、岗位、部门）
     */
    @GetMapping("/{id}/detail")
    @PreAuthorize("hasAuthority('system:user:query')")
    public Result<SysUserDetailVO> getDetail(@PathVariable Long id) {
        return Result.success(sysUserUseCase.getDetail(id));
    }

    /**
     * 按 ID 查询用户
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:query')")
    public Result<SysUserEntity> getById(@PathVariable Long id) {
        return Result.success(sysUserUseCase.getById(id));
    }

    /**
     * 创建用户
     */
    @PostMapping
    @PreAuthorize("hasAuthority('system:user:add')")
    public Result<SysUserEntity> create(@RequestBody SysUserSaveRequest request) {
        return Result.success(sysUserUseCase.create(request));
    }

    /**
     * 更新用户
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:edit')")
    public Result<SysUserEntity> update(@PathVariable Long id, @RequestBody SysUserSaveRequest request) {
        return Result.success(sysUserUseCase.update(id, request));
    }

    /**
     * 重置用户密码
     */
    @PutMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('system:user:edit')")
    public Result<Void> resetPassword(@PathVariable Long id, @RequestBody SysUserResetPasswordRequest request) {
        sysUserUseCase.resetPassword(id, request.getPassword());
        return Result.success();
    }

    /**
     * 删除用户
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:user:remove')")
    public Result<Void> delete(@PathVariable Long id) {
        sysUserUseCase.delete(id);
        return Result.success();
    }
}
