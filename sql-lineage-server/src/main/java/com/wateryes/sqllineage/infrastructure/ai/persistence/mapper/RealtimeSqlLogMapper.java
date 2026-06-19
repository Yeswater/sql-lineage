package com.wateryes.sqllineage.infrastructure.ai.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.RealtimeSqlLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 实时 SQL 流日志 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface RealtimeSqlLogMapper extends BaseMapper<RealtimeSqlLogEntity> {

    @Select("SELECT COUNT(*) FROM lineage.realtime_sql_log WHERE capture_time >= CURRENT_DATE")
    int countTodayProcessed();
}
