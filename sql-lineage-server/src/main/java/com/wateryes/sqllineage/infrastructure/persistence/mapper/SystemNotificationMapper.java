package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SystemNotificationEntity;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统通知 Mapper
 */
@Mapper
public interface SystemNotificationMapper extends BaseMapper<SystemNotificationEntity> {
}
