package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysMenuEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysMenuEntity Mapper
 */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenuEntity> {
}
