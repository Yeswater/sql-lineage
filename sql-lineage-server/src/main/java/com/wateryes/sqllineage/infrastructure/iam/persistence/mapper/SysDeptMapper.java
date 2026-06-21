package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysDeptEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysDeptEntity Mapper
 */
@Mapper
public interface SysDeptMapper extends BaseMapper<SysDeptEntity> {
}
