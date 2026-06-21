package com.wateryes.sqllineage.interfaces.rest.iam.dto;

import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 用户详情 VO（含角色、岗位、部门）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysUserDetailVO {

    /** 用户基本信息 */
    private SysUserEntity user;

    /** 所属部门 ID */
    private Long deptId;

    /** 部门名称（展示用） */
    private String deptName;

    /** 已分配角色 ID 列表 */
    private List<Long> roleIds;

    /** 已分配岗位 ID 列表 */
    private List<Long> postIds;
}
