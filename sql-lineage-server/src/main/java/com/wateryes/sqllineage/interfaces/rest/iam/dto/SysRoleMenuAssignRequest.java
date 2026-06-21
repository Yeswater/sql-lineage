package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Data;

import java.util.List;

/**
 * 角色菜单授权请求
 */
@Data
public class SysRoleMenuAssignRequest {

    /** 菜单 ID 列表 */
    private List<Long> menuIds;

    /** 菜单树父子是否关联 */
    private Boolean menuCheckStrictly;
}
