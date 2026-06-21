package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import lombok.Data;

import java.util.List;

/**
 * 角色数据权限配置请求
 */
@Data
public class SysRoleDataScopeRequest {

    /** 数据范围：ALL / CUSTOM / DEPT / DEPT_AND_CHILD / SELF */
    private String dataScope;

    /** CUSTOM 时的部门 ID 列表 */
    private List<Long> deptIds;
}
