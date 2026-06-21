package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.domain.ai.model.ChatSceneMode;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageRelationEntity;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageTableNodeEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageRelationMapper;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageTableNodeMapper;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.ChatReplyVO;
import com.wateryes.sqllineage.interfaces.rest.dto.ChatToolCallVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * 血缘分析智能对话服务（支持 Tool Calling）
 */
@Service
public class LineageChatService {

    private static final Logger log = LoggerFactory.getLogger(LineageChatService.class);
    private static final long STREAM_TIMEOUT_SECONDS = 120L;

    @Autowired
    private AiModelRouter aiModelRouter;

    @Autowired
    private AiChatSessionUseCase aiChatSessionUseCase;

    @Autowired
    private AiApiCallHelper aiApiCallHelper;

    @Autowired
    private PromptRegistryService promptRegistryService;

    @Autowired
    private LineageChatToolService lineageChatToolService;

    @Autowired
    private ChatToolCallRecorder chatToolCallRecorder;

    @Autowired
    private LineageAnalysisMapper analysisMapper;

    @Autowired
    private LineageTableNodeMapper tableNodeMapper;

    @Autowired
    private LineageRelationMapper relationMapper;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 基于分析上下文进行智能对话（可调用平台 Tool）
     */
    public String chat(Long analysisId, String message, String history) {
        return chat(analysisId, null, null, message, history);
    }

    /**
     * 带会话与模型选择的对话
     */
    public String chat(Long analysisId, Long sessionId, Long modelId, String message, String history) {
        return chatDetailed(analysisId, sessionId, modelId, message, history, ChatSceneMode.CHAT).getReply();
    }

    /**
     * 带 Tool 调用元数据的对话
     */
    public ChatReplyVO chatDetailed(Long analysisId, Long sessionId, Long modelId, String message, String history,
                                    ChatSceneMode sceneMode) {
        ChatSceneMode mode = sceneMode != null ? sceneMode : ChatSceneMode.CHAT;
        chatToolCallRecorder.clear();
        ChatClient client = resolveClient(modelId);
        if (client == null) {
            throw new com.wateryes.sqllineage.domain.shared.BusinessException(
                    com.wateryes.sqllineage.domain.shared.BizCode.SERVICE_UNAVAILABLE, "AI 模型未配置");
        }
        if (sessionId != null) {
            aiChatSessionUseCase.appendMessage(sessionId, "user", message);
        }
        String userContent = buildUserContent(analysisId, message);
        String systemPrompt = buildSystemPrompt(mode);

        String reply = aiApiCallHelper.executeWithRetry(
                () -> client.prompt()
                        .system(systemPrompt)
                        .tools(lineageChatToolService)
                        .user(userContent)
                        .call()
                        .content(),
                "LineageChatService.chat",
                userContent.length());

        List<ChatToolCallVO> toolCalls = chatToolCallRecorder.getAndClear();
        if (sessionId != null && reply != null) {
            aiChatSessionUseCase.appendMessage(sessionId, "assistant", reply, serializeToolCalls(toolCalls), null);
        }
        return ChatReplyVO.builder()
                .reply(reply)
                .toolCalls(toolCalls)
                .build();
    }

    /**
     * SSE 流式对话：逐 chunk 回调，完成后返回完整 ChatReplyVO
     *
     * @param onChunk 文本增量回调
     */
    public ChatReplyVO streamChat(Long analysisId, Long sessionId, Long modelId, String message,
                                  String history, ChatSceneMode sceneMode, Consumer<String> onChunk) {
        ChatSceneMode mode = sceneMode != null ? sceneMode : ChatSceneMode.CHAT;
        chatToolCallRecorder.clear();
        ChatClient client = resolveClient(modelId);
        if (client == null) {
            throw new com.wateryes.sqllineage.domain.shared.BusinessException(
                    com.wateryes.sqllineage.domain.shared.BizCode.SERVICE_UNAVAILABLE, "AI 模型未配置");
        }
        if (sessionId != null) {
            aiChatSessionUseCase.appendMessage(sessionId, "user", message);
        }
        String userContent = buildUserContent(analysisId, message);
        String systemPrompt = buildSystemPrompt(mode);
        StringBuilder full = new StringBuilder();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> errorRef = new AtomicReference<>();

        Flux<String> flux = client.prompt()
                .system(systemPrompt)
                .tools(lineageChatToolService)
                .user(userContent)
                .stream()
                .content();

        flux.subscribe(
                chunk -> {
                    full.append(chunk);
                    if (onChunk != null) {
                        onChunk.accept(chunk);
                    }
                },
                ex -> {
                    errorRef.set(ex);
                    latch.countDown();
                },
                latch::countDown
        );

        try {
            if (!latch.await(STREAM_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new com.wateryes.sqllineage.domain.shared.BusinessException(
                        com.wateryes.sqllineage.domain.shared.BizCode.SERVICE_UNAVAILABLE, "AI 流式响应超时");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new com.wateryes.sqllineage.domain.shared.BusinessException(
                    com.wateryes.sqllineage.domain.shared.BizCode.SERVICE_UNAVAILABLE, "AI 流式响应被中断");
        }

        if (errorRef.get() != null) {
            Throwable ex = errorRef.get();
            log.warn("LineageChatService.streamChat failed: {}", ex.getMessage());
            throw new com.wateryes.sqllineage.domain.shared.BusinessException(
                    com.wateryes.sqllineage.domain.shared.BizCode.SERVICE_UNAVAILABLE,
                    ex.getMessage() != null ? ex.getMessage() : "AI 流式响应失败");
        }

        String reply = full.toString();
        List<ChatToolCallVO> toolCalls = chatToolCallRecorder.getAndClear();
        if (sessionId != null && !reply.isBlank()) {
            aiChatSessionUseCase.appendMessage(sessionId, "assistant", reply, serializeToolCalls(toolCalls), null);
        }
        return ChatReplyVO.builder()
                .reply(reply)
                .toolCalls(toolCalls)
                .build();
    }

    private String serializeToolCalls(List<ChatToolCallVO> toolCalls) {
        if (toolCalls == null || toolCalls.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(toolCalls);
        } catch (JsonProcessingException e) {
            log.warn("序列化 toolCalls 失败: {}", e.getMessage());
            return null;
        }
    }

    private ChatClient resolveClient(Long modelId) {
        if (modelId != null) {
            return aiModelRouter.getChatClientByModelId(modelId);
        }
        return aiModelRouter.getChatClient(AiScenarioEnum.CHAT);
    }

    /**
     * 基于多个分析记录进行综合对话
     */
    public String chatWithMultipleAnalyses(List<Long> analysisIds, String message) {
        StringBuilder contextBuilder = new StringBuilder();
        for (Long id : analysisIds) {
            contextBuilder.append("\n--- 分析 ").append(id).append(" ---\n");
            contextBuilder.append(buildContext(id));
        }
        String systemPrompt = promptRegistryService.getPrompt(PromptKey.LINEAGE_CHAT);

        return aiApiCallHelper.executeWithRetry(
                () -> resolveClient(null).prompt()
                        .system(systemPrompt)
                        .tools(lineageChatToolService)
                        .user("""
                                以下是多次分析的综合上下文：
                                %s
                                
                                用户问题：%s
                                """.formatted(contextBuilder, message))
                        .call()
                        .content(),
                "LineageChatService.chatWithMultipleAnalyses",
                contextBuilder.length() + message.length());
    }

    private String buildSystemPrompt(ChatSceneMode sceneMode) {
        return promptRegistryService.getPrompt(PromptKey.LINEAGE_CHAT) + sceneMode.systemSuffix();
    }

    private String buildUserContent(Long analysisId, String message) {
        String context = buildContext(analysisId);
        return """
                分析上下文：
                %s
                
                用户问题：%s
                
                如需查询影响/溯源/表血缘，请调用可用工具后再用中文汇总回答。
                """.formatted(context != null ? context : "无特定分析上下文", message);
    }

    private String buildContext(Long analysisId) {
        if (analysisId == null) {
            return null;
        }

        LineageAnalysisEntity analysis = analysisMapper.selectById(analysisId);
        if (analysis == null) {
            return null;
        }

        List<LineageTableNodeEntity> nodes = tableNodeMapper.selectByAnalysisId(analysisId);
        List<LineageRelationEntity> relations = relationMapper.selectByAnalysisId(analysisId);

        StringBuilder sb = new StringBuilder();
        sb.append("SQL 语句：\n").append(analysis.getOriginalSql()).append("\n\n");
        sb.append("摘要：").append(analysis.getSummary()).append("\n\n");
        sb.append("涉及的表（").append(nodes.size()).append(" 张）：\n");
        for (LineageTableNodeEntity node : nodes) {
            sb.append("  - ").append(node.getTableName())
                    .append(" (").append(node.getNodeType()).append(")\n");
        }
        sb.append("\n字段级关系（").append(relations.size()).append(" 条）\n");
        return sb.toString();
    }
}
