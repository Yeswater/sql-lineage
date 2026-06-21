package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysPostEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysPostEntity Mapper
 */
@Mapper
public interface SysPostMapper extends BaseMapper<SysPostEntity> {
}
