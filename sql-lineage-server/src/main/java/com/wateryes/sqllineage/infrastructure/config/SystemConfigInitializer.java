package com.wateryes.sqllineage.infrastructure.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SystemConfigEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.SystemConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 系统配置种子数据初始化——首次启动写入默认配置项
 */
@Component
public class SystemConfigInitializer {

    private static final Logger log = LoggerFactory.getLogger(SystemConfigInitializer.class);

    private final SystemConfigMapper systemConfigMapper;

    public SystemConfigInitializer(SystemConfigMapper systemConfigMapper) {
        this.systemConfigMapper = systemConfigMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seedDefaults() {
        seedIfAbsent("analyze_mode", "HYBRID", "ENUM", "分析模式",
                "控制血缘分析主路径：HYBRID=解析器与 AI 融合；PARSER_ONLY=仅规则/Sidecar；AI_ONLY=仅大模型。",
                "parser");
        seedIfAbsent("enable_ai_enhance", "true", "BOOLEAN", "AI 增强",
                "是否在混合模式下启用 AI 节点。关闭后跳过 ai_analyze，仅保留解析器结果。",
                "parser");
        seedIfAbsent("parse_engine", "auto", "ENUM", "解析引擎",
                "首选 SQL 解析引擎：jSqlParser=内置；sqlGlot=Sidecar；auto=按方言自动选择。",
                "parser");
        seedIfAbsent("flow_tracking_auto_refresh", "false", "BOOLEAN", "流程跟踪自动刷新",
                "开启后流程跟踪页每 10 秒自动拉取任务列表；关闭时需手动刷新。默认关闭。",
                "appearance");
        seedIfAbsent("lineage_graph_wheel_zoom", "false", "BOOLEAN", "血缘图谱滚轮缩放",
                "开启后可在血缘图谱上使用鼠标滚轮缩放；关闭时仅能通过工具栏 +/- 按钮缩放。默认关闭。",
                "appearance");
        seedIfAbsent("lineage_graph_wheel_sensitivity", "1.0", "STRING", "血缘图谱缩放灵敏度",
                "控制滚轮与工具栏放大/缩小按钮的缩放幅度，范围 0.3～3.0，默认 1.0；数值越大缩放越快。",
                "appearance");
        seedIfAbsent("lineage_graph_show_edge_type", "true", "BOOLEAN", "血缘图谱展示边类型",
                "开启后在图谱边上显示关系类型（如 insert、select）；关闭后仅保留边线与置信度颜色。",
                "appearance");
        seedIfAbsent("lineage_graph_node_full_name", "false", "BOOLEAN", "血缘图谱节点全名",
                "开启后节点默认显示 schema.table 全名（如 ods.fees）；关闭时默认仅显示表名（fees）。",
                "appearance");
    }

    private void seedIfAbsent(String key, String value, String valueType, String label,
                              String description, String category) {
        Long count = systemConfigMapper.selectCount(
                new LambdaQueryWrapper<SystemConfigEntity>().eq(SystemConfigEntity::getConfigKey, key));
        if (count != null && count > 0) {
            return;
        }
        systemConfigMapper.insert(SystemConfigEntity.builder()
                .configKey(key)
                .configValue(value)
                .valueType(valueType)
                .label(label)
                .description(description)
                .category(category)
                .build());
        log.info("已初始化系统配置: {}", key);
    }
}
