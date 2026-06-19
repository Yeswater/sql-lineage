package com.wateryes.sqllineage.ai.domain.model;

/**
 * MCP Tool 定义——描述一个 MCP 工具的基本信息
 *
 * @author wateryes
 */
public class McpToolDefinition {

    /** Tool 名称（如 analyze_lineage） */
    private String toolName;

    /** Tool 描述 */
    private String description;

    /** 是否启用 */
    private boolean enabled;

    /** 今日调用次数 */
    private int todayCallCount;

    public McpToolDefinition() {}

    public McpToolDefinition(String toolName, String description, boolean enabled, int todayCallCount) {
        this.toolName = toolName;
        this.description = description;
        this.enabled = enabled;
        this.todayCallCount = todayCallCount;
    }

    public String getToolName() { return toolName; }
    public void setToolName(String toolName) { this.toolName = toolName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public int getTodayCallCount() { return todayCallCount; }
    public void setTodayCallCount(int todayCallCount) { this.todayCallCount = todayCallCount; }
}
