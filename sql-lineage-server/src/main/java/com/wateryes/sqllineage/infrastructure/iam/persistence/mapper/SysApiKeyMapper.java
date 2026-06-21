package com.wateryes.sqllineage.infrastructure.iam.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysApiKeyEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * SysApiKeyEntity Mapper
 */
@Mapper
public interface SysApiKeyMapper extends BaseMapper<SysApiKeyEntity> {
}
