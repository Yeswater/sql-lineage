package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysUserPostEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysUserPostEntity Mapper
 */
@Mapper
public interface SysUserPostMapper extends BaseMapper<SysUserPostEntity> {
}
