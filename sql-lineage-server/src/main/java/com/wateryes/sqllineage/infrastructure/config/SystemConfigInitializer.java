package com.wateryes.sqllineage.infrastructure.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SystemConfigEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.SystemConfigMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 系统配置种子数据初始化——首次启动写入默认配置项
 */
@Component
@Profile("!test")
public class SystemConfigInitializer {

    private static final Logger log = LoggerFactory.getLogger(SystemConfigInitializer.class);

    private final SystemConfigMapper systemConfigMapper;

    public SystemConfigInitializer(SystemConfigMapper systemConfigMapper) {
        this.systemConfigMapper = systemConfigMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seedDefaults() {
        seedIfAbsent("analyze_mode", "HYBRID", "ENUM", "分析模式",
                "控制血缘分析主路径：HYBRID=解析器与 AI 融合；PARSER_ONLY=仅规则/Sidecar；AI_ONLY=仅大模型；AUTO=按 SQL 复杂度自动路由。",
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
        seedIfAbsent("ui_table_header_align", "CENTER", "ENUM", "表格表头对齐",
                "全站 el-table 表头默认文本对齐：LEFT / CENTER / RIGHT。单列仍可用 class-name 覆盖。",
                "appearance");
        seedIfAbsent("ui_table_body_align", "LEFT", "ENUM", "表格表体对齐",
                "全站 el-table 表体默认文本对齐：LEFT / CENTER / RIGHT。数值列仍建议 class-name=text-right。",
                "appearance");
        seedIfAbsent("ui_table_behavior", "{}", "JSON", "表格行为配置",
                "各列表页列顺序、列宽、表格尺寸、搜索框行为等 JSON 配置，由设置中心「表格行为」页维护。",
                "appearance");
        seedIfAbsent("ai_max_input_sql_length", "20000", "INT", "AI 输入 SQL 最大长度",
                "发送给大模型的 SQL 文本字符上限，超出部分截断并追加省略注释。默认 20000；可增至 65536，需兼顾模型上下文窗口。",
                "ai");
        seedIfAbsent("workspace_composer_enter_submit", "false", "BOOLEAN", "Enter 键发送消息",
                "开启后 AI 工作区输入框按 Enter 发送消息（Shift+Enter 换行）；关闭时 Enter 仅换行，需点击发送按钮。默认关闭。",
                "ai");
        seedPromptDefaults();
    }

    private void seedPromptDefaults() {
        seedIfAbsent("prompt_ai_analyze", defaultAiAnalyzePrompt(), "TEXT", "AI 血缘分析 Prompt",
                "StateGraph ai_analyze 节点 system prompt；修改后重启生效。", "ai");
        seedIfAbsent("prompt_ai_analyze_version", "v1", "STRING", "AI 血缘 Prompt 版本", "评测脚本可指定对照版本。", "ai");
        seedIfAbsent("prompt_auto_fix", defaultAutoFixPrompt(), "TEXT", "自动修复 Prompt",
                "CONFLICT 诊断 system prompt。", "ai");
        seedIfAbsent("prompt_auto_fix_version", "v1", "STRING", "自动修复 Prompt 版本", "版本号。", "ai");
        seedIfAbsent("prompt_schema_suggest", defaultSchemaSuggestPrompt(), "TEXT", "Schema 推断 Prompt",
                "未知表 schema 推断 system prompt。", "ai");
        seedIfAbsent("prompt_schema_suggest_version", "v1", "STRING", "Schema Prompt 版本", "版本号。", "ai");
        seedIfAbsent("prompt_lineage_chat", defaultLineageChatPrompt(), "TEXT", "智能对话 Prompt",
                "Chat 悬浮框 system prompt。", "ai");
        seedIfAbsent("prompt_lineage_chat_version", "v1", "STRING", "对话 Prompt 版本", "版本号。", "ai");
        seedIfAbsent("prompt_rag_fewshot", "以下是相似 SQL 的历史分析案例，供参考（勿照搬）：", "TEXT", "RAG Few-shot 模板",
                "BuildContext 注入段前缀。", "ai");
        seedIfAbsent("prompt_rag_fewshot_version", "v1", "STRING", "RAG 模板版本", "版本号。", "ai");
        seedIfAbsent("prompt_schema_rag_fewshot", "以下是相似表的历史建模案例，供参考（勿照搬）：", "TEXT", "Schema RAG Few-shot 模板",
                "智能建模时注入的历史 schema 案例前缀。", "ai");
        seedIfAbsent("prompt_schema_rag_fewshot_version", "v1", "STRING", "Schema RAG 模板版本", "版本号。", "ai");
    }

    private String defaultAiAnalyzePrompt() {
        return """
                你是一个专业的 SQL 血缘分析专家。请分析用户提供的 SQL 语句，输出结构化 JSON，
                字段说明：sqlType、summary、sourceTables、targetTables、relations。
                只输出 JSON，不要包含任何其他文字。
                """;
    }

    private String defaultAutoFixPrompt() {
        return "你是一个专业的 SQL 血缘分析修复专家。分析冲突根因并只输出 JSON。";
    }

    private String defaultSchemaSuggestPrompt() {
        return "你是一个专业的 SQL 数据建模专家。根据 SQL 上下文推断未知表 schema，只输出 JSON。";
    }

    private String defaultLineageChatPrompt() {
        return """
                你是一个专业的 SQL 血缘分析助手。可调用工具查询影响/溯源/表血缘，并用中文简洁回答。
                """;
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
