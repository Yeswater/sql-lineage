package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysRoleUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysRoleDataScopeRequest;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysRoleDetailVO;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysRoleMenuAssignRequest;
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
    @PreAuthorize("hasAuthority('system:role:list')")
    public Result<IPage<SysRoleEntity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword) {
        return Result.success(sysRoleUseCase.page(pageNum, pageSize, keyword));
    }

    /**
     * 查询全部角色
     */
    @GetMapping("/all")
    @PreAuthorize("hasAuthority('system:role:list')")
    public Result<List<SysRoleEntity>> listAll() {
        return Result.success(sysRoleUseCase.listAll());
    }

    /**
     * 查询角色详情（含菜单与数据权限部门）
     */
    @GetMapping("/{id}/detail")
    @PreAuthorize("hasAuthority('system:role:query')")
    public Result<SysRoleDetailVO> getDetail(@PathVariable Long id) {
        return Result.success(sysRoleUseCase.getDetail(id));
    }

    /**
     * 按 ID 查询角色
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:query')")
    public Result<SysRoleEntity> getById(@PathVariable Long id) {
        return Result.success(sysRoleUseCase.getById(id));
    }

    /**
     * 创建角色
     */
    @PostMapping
    @PreAuthorize("hasAuthority('system:role:add')")
    public Result<SysRoleEntity> create(@RequestBody SysRoleEntity entity) {
        return Result.success(sysRoleUseCase.create(entity));
    }

    /**
     * 更新角色
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:edit')")
    public Result<SysRoleEntity> update(@PathVariable Long id, @RequestBody SysRoleEntity entity) {
        return Result.success(sysRoleUseCase.update(id, entity));
    }

    /**
     * 分配角色菜单权限
     */
    @PutMapping("/{id}/menus")
    @PreAuthorize("hasAuthority('system:role:edit')")
    public Result<Void> assignMenus(@PathVariable Long id, @RequestBody SysRoleMenuAssignRequest request) {
        sysRoleUseCase.assignMenus(id, request);
        return Result.success();
    }

    /**
     * 配置角色数据权限
     */
    @PutMapping("/{id}/data-scope")
    @PreAuthorize("hasAuthority('system:role:edit')")
    public Result<Void> assignDataScope(@PathVariable Long id, @RequestBody SysRoleDataScopeRequest request) {
        sysRoleUseCase.assignDataScope(id, request);
        return Result.success();
    }

    /**
     * 删除角色
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:role:remove')")
    public Result<Void> delete(@PathVariable Long id) {
        sysRoleUseCase.delete(id);
        return Result.success();
    }
}
