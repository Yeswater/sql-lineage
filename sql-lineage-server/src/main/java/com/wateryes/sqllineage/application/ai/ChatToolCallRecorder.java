package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.interfaces.rest.dto.ChatToolCallVO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Chat Tool 调用 ThreadLocal 录制器（供 US905 Tool 卡片展示）
 */
@Component
public class ChatToolCallRecorder {

    private static final int RESULT_SUMMARY_MAX = 280;

    private static final Map<String, String> TOOL_LABELS = Map.of(
            "impactAnalysis", "下游影响分析",
            "traceAnalysis", "上游溯源",
            "queryLineageByTable", "表血缘查询"
    );

    private final ThreadLocal<List<ChatToolCallVO>> calls = ThreadLocal.withInitial(ArrayList::new);

    /**
     * 清空当前线程录制
     */
    public void clear() {
        calls.remove();
    }

    /**
     * 记录一次 Tool 调用
     *
     * @param toolName   工具名
     * @param parameters 参数摘要
     * @param result     原始结果 JSON
     */
    public void record(String toolName, String parameters, String result) {
        calls.get().add(ChatToolCallVO.builder()
                .toolName(toolName)
                .toolLabel(TOOL_LABELS.getOrDefault(toolName, toolName))
                .parametersSummary(parameters)
                .resultSummary(summarize(result))
                .linkPath(buildLinkPath(toolName, parameters))
                .build());
    }

    /**
     * 获取并清空当前线程录制
     *
     * @return Tool 调用列表
     */
    public List<ChatToolCallVO> getAndClear() {
        List<ChatToolCallVO> list = calls.get();
        if (list == null || list.isEmpty()) {
            clear();
            return Collections.emptyList();
        }
        List<ChatToolCallVO> copy = List.copyOf(list);
        clear();
        return copy;
    }

    private String summarize(String result) {
        if (result == null) {
            return "";
        }
        String trimmed = result.replaceAll("\\s+", " ").trim();
        if (trimmed.length() <= RESULT_SUMMARY_MAX) {
            return trimmed;
        }
        return trimmed.substring(0, RESULT_SUMMARY_MAX) + "…";
    }

    private String buildLinkPath(String toolName, String parameters) {
        String tableName = extractTableName(parameters);
        if (tableName == null || tableName.isBlank()) {
            if ("queryLineageByTable".equals(toolName)) {
                return "/lineage";
            }
            return null;
        }
        return "/data-browser?table=" + tableName;
    }

    private String extractTableName(String parameters) {
        if (parameters == null) {
            return null;
        }
        int idx = parameters.indexOf("tableName=");
        if (idx < 0) {
            return null;
        }
        String rest = parameters.substring(idx + "tableName=".length());
        int comma = rest.indexOf(',');
        if (comma >= 0) {
            return rest.substring(0, comma).trim();
        }
        return rest.trim();
    }
}
