package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysUserEntity Mapper
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUserEntity> {
}
