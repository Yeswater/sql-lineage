package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.application.lineage.AnalysisErrorLogService;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.wateryes.sqllineage.infrastructure.persistence.entity.AnalysisErrorLogEntity;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsDiagnoseVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 运维/流程 AI 诊断用例
 */
@Service
public class OpsDiagnoseUseCase {

    private static final Logger log = LoggerFactory.getLogger(OpsDiagnoseUseCase.class);
    private static final Pattern SECRET_PATTERN = Pattern.compile(
            "(password|passwd|secret|token|api[_-]?key)\\s*[=:]\\s*\\S+", Pattern.CASE_INSENSITIVE);

    private final AnalysisErrorLogService errorLogService;
    private final AiModelRouter aiModelRouter;
    private final PromptRegistryService promptRegistryService;
    private final AiApiCallHelper aiApiCallHelper;
    private final ObjectMapper objectMapper;

    public OpsDiagnoseUseCase(AnalysisErrorLogService errorLogService,
                              AiModelRouter aiModelRouter,
                              PromptRegistryService promptRegistryService,
                              AiApiCallHelper aiApiCallHelper,
                              ObjectMapper objectMapper) {
        this.errorLogService = errorLogService;
        this.aiModelRouter = aiModelRouter;
        this.promptRegistryService = promptRegistryService;
        this.aiApiCallHelper = aiApiCallHelper;
        this.objectMapper = objectMapper;
    }

    /**
     * 对错误日志或任务执行 AI 诊断
     *
     * @param errorLogId 错误日志 ID（可选）
     * @param taskId     任务 ID（可选）
     * @return 诊断结果
     */
    public OpsDiagnoseVO diagnose(Long errorLogId, String taskId) {
        AnalysisErrorLogEntity entity = resolveErrorLog(errorLogId, taskId);
        String context = buildContext(entity);

        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.AUTO_FIX);
        if (chatClient == null) {
            return ruleBasedDiagnose(entity);
        }

        String userPrompt = """
                任务 ID：%s
                错误类型：%s
                错误信息：
                %s
                堆栈摘要：
                %s

                请输出 JSON：
                {"rootCauseGuess":"...","steps":["步骤1"],"relatedMetrics":["标签1"]}
                """.formatted(
                sanitize(entity.getTaskId()),
                sanitize(entity.getErrorType()),
                sanitize(entity.getErrorMessage()),
                sanitize(stackTop(entity.getStackTrace())));

        try {
            String response = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(promptRegistryService.getPrompt(PromptKey.OPS_DIAGNOSE))
                            .user(userPrompt)
                            .call()
                            .content(),
                    "OpsDiagnoseUseCase.diagnose",
                    userPrompt.length());
            return parseResponse(response, entity);
        } catch (Exception e) {
            log.warn("运维诊断 AI 失败: {}", e.getMessage());
            return ruleBasedDiagnose(entity);
        }
    }

    private AnalysisErrorLogEntity resolveErrorLog(Long errorLogId, String taskId) {
        if (errorLogId != null) {
            return errorLogService.findById(errorLogId)
                    .orElseThrow(() -> new BusinessException(BizCode.NOT_FOUND, "错误日志不存在"));
        }
        if (StringUtils.hasText(taskId)) {
            List<AnalysisErrorLogEntity> logs = errorLogService.findByTaskId(taskId);
            if (logs.isEmpty()) {
                throw new BusinessException(BizCode.NOT_FOUND, "任务无错误日志: " + taskId);
            }
            return logs.get(0);
        }
        throw new BusinessException(BizCode.BAD_REQUEST, "errorLogId 或 taskId 至少提供一个");
    }

    private OpsDiagnoseVO ruleBasedDiagnose(AnalysisErrorLogEntity entity) {
        List<String> steps = new ArrayList<>();
        String type = entity.getErrorType() != null ? entity.getErrorType() : "UNKNOWN";
        String msg = entity.getErrorMessage() != null ? entity.getErrorMessage().toLowerCase() : "";

        if (msg.contains("sidecar") || msg.contains("9323") || msg.contains("sqlglot")) {
            steps.add("检查 sqlglot-sidecar 容器是否运行，端口 9323 是否可达");
            steps.add("执行 docker compose ps sqlglot-parser 并查看日志");
        } else if (type.contains("TIMEOUT") || msg.contains("timeout")) {
            steps.add("检查 AI 上游配额与网络延迟");
            steps.add("在设置中心调低并发或增大超时配置");
        } else {
            steps.add("在运维中心查看完整堆栈并重试失败 SQL");
            steps.add("到流程跟踪查看对应 taskId 的 StateGraph 节点状态");
        }

        return OpsDiagnoseVO.builder()
                .rootCauseGuess("[" + type + "] " + truncate(sanitize(entity.getErrorMessage()), 200))
                .steps(steps)
                .relatedMetrics(List.of("taskId=" + sanitize(entity.getTaskId()), "errorType=" + type))
                .build();
    }

    private OpsDiagnoseVO parseResponse(String response, AnalysisErrorLogEntity entity) {
        try {
            String json = extractJson(response);
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(json, Map.class);
            return OpsDiagnoseVO.builder()
                    .rootCauseGuess(stringVal(parsed.get("rootCauseGuess")))
                    .steps(toStringList(parsed.get("steps")))
                    .relatedMetrics(toStringList(parsed.get("relatedMetrics")))
                    .build();
        } catch (Exception e) {
            return ruleBasedDiagnose(entity);
        }
    }

    private String buildContext(AnalysisErrorLogEntity entity) {
        return sanitize(entity.getErrorMessage()) + "\n" + stackTop(entity.getStackTrace());
    }

    private String sanitize(String text) {
        if (!StringUtils.hasText(text)) {
            return "";
        }
        return SECRET_PATTERN.matcher(text).replaceAll("$1=***");
    }

    private String stackTop(String stack) {
        if (!StringUtils.hasText(stack)) {
            return "";
        }
        String[] lines = stack.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(5, lines.length); i++) {
            sb.append(lines[i]).append('\n');
        }
        return sanitize(sb.toString());
    }

    private String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max) + "...";
    }

    private String stringVal(Object o) {
        return o != null ? o.toString() : "";
    }

    private List<String> toStringList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                result.add(item.toString());
            }
        }
        return result;
    }

    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text.trim();
    }
}
