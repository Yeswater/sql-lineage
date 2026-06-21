package com.wateryes.sqllineage.interfaces.rest.iam;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.iam.SysMenuUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysMenuEntity;
import com.wateryes.sqllineage.interfaces.rest.iam.dto.SysMenuTreeVO;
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
 * 系统菜单控制器
 */
@RestController
@RequestMapping("/api/v1/system/menu")
public class SysMenuController {

    private final SysMenuUseCase sysMenuUseCase;

    public SysMenuController(SysMenuUseCase sysMenuUseCase) {
        this.sysMenuUseCase = sysMenuUseCase;
    }

    /**
     * 分页查询菜单树（根节点分页）
     */
    @GetMapping
    public Result<IPage<SysMenuTreeVO>> pageTree(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) String menuName,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String menuType) {
        return Result.success(sysMenuUseCase.pageTree(pageNum, pageSize, menuName, status, menuType));
    }

    /**
     * 查询完整菜单树（上级菜单选择等）
     */
    @GetMapping("/tree")
    public Result<List<SysMenuTreeVO>> listTreeAll() {
        return Result.success(sysMenuUseCase.listTreeAll());
    }

    /**
     * 按 ID 查询菜单
     */
    @GetMapping("/{id}")
    public Result<SysMenuEntity> getById(@PathVariable Long id) {
        return Result.success(sysMenuUseCase.getById(id));
    }

    /**
     * 创建菜单
     */
    @PostMapping
    public Result<SysMenuEntity> create(@RequestBody SysMenuEntity entity) {
        return Result.success(sysMenuUseCase.create(entity));
    }

    /**
     * 更新菜单
     */
    @PutMapping("/{id}")
    public Result<SysMenuEntity> update(@PathVariable Long id, @RequestBody SysMenuEntity entity) {
        return Result.success(sysMenuUseCase.update(id, entity));
    }

    /**
     * 删除菜单
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        sysMenuUseCase.delete(id);
        return Result.success();
    }
}
