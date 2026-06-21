package com.wateryes.sqllineage.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.ContextMemoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 上下文记忆 Mapper
 */
@Mapper
public interface ContextMemoryMapper extends BaseMapper<ContextMemoryEntity> {

    /**
     * 按记忆键查询
     */
    ContextMemoryEntity selectByMemoryKey(@Param("memoryKey") String memoryKey);

    /**
     * 按前缀查询（如 table: / lineage:）
     */
    List<ContextMemoryEntity> selectByKeyPrefix(@Param("prefix") String prefix);

    /**
     * 删除过期记录
     */
    int deleteExpired(@Param("nowEpochMs") long nowEpochMs);
}
