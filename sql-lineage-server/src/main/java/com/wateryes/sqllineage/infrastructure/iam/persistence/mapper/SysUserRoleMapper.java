package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserRoleEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysUserRoleEntity Mapper
 */
@Mapper
public interface SysUserRoleMapper extends BaseMapper<SysUserRoleEntity> {
}
