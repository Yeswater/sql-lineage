package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 角色详情 VO（含菜单与数据权限部门）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysRoleDetailVO {

    /** 角色基本信息 */
    private SysRoleEntity role;

    /** 已授权菜单 ID 列表 */
    private List<Long> menuIds;

    /** 自定义数据权限部门 ID 列表 */
    private List<Long> deptIds;
}
