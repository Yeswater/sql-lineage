package com.wateryes.sqllineage.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * IAM 表主键序列同步：种子数据显式插入 ID 后，将 BIGSERIAL 序列校正到 MAX(id)
 */
@Component
@org.springframework.context.annotation.Profile("!test")
public class IamSequenceSynchronizer {

    private static final Logger log = LoggerFactory.getLogger(IamSequenceSynchronizer.class);

    private static final String[] IAM_ID_TABLES = {
            "sys_dept", "sys_post", "sys_user", "sys_role", "sys_menu",
            "sys_dict_type", "sys_dict_data"
    };

    private final JdbcTemplate jdbcTemplate;

    public IamSequenceSynchronizer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 将 lineage 下 IAM 表序列同步为当前最大 ID，避免新增时主键冲突
     */
    public void syncAll() {
        for (String table : IAM_ID_TABLES) {
            syncTable(table);
        }
        log.info("IAM 主键序列同步完成，共 {} 张表", IAM_ID_TABLES.length);
    }

    private void syncTable(String tableName) {
        String sql = String.format(
                "SELECT setval(pg_get_serial_sequence('lineage.%s', 'id'), "
                        + "GREATEST((SELECT COALESCE(MAX(id), 0) FROM lineage.%s), 1))",
                tableName, tableName);
        try {
            jdbcTemplate.execute(sql);
        } catch (Exception ex) {
            log.warn("同步表 {} 序列失败: {}", tableName, ex.getMessage());
        }
    }
}
