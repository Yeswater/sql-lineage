package com.wateryes.sqllineage.ai.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.ai.infrastructure.persistence.entity.RealtimeSqlLogEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 实时 SQL 流日志 Mapper
 *
 * @author wateryes
 */
@Mapper
public interface RealtimeSqlLogMapper extends BaseMapper<RealtimeSqlLogEntity> {

    /** 统计今日已处理的 SQL 数量 */
    @Select("SELECT COUNT(*) FROM lineage.realtime_sql_log WHERE gmt_create >= CURRENT_DATE")
    int countTodayProcessed();
}
