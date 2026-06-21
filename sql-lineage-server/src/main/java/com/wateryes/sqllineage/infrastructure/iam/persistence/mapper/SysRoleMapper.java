package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysRoleEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysRoleEntity Mapper
 */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRoleEntity> {
}
