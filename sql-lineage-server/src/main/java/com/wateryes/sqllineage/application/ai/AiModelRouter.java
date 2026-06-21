package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.infrastructure.ai.AiApiKeyEncryptor;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelScenarioEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiModelMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiModelScenarioMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI 模型路由：按场景从数据库加载模型并缓存 ChatClient
 */
@Service
public class AiModelRouter {

    private static final Logger log = LoggerFactory.getLogger(AiModelRouter.class);

    @Autowired
    private AiModelMapper aiModelMapper;

    @Autowired
    private AiModelScenarioMapper aiModelScenarioMapper;

    @Autowired
    private AiApiKeyEncryptor apiKeyEncryptor;

    @Value("${spring.ai.openai.api-key:}")
    private String fallbackApiKey;

    @Value("${spring.ai.openai.base-url:https://api.deepseek.com}")
    private String fallbackBaseUrl;

    @Value("${spring.ai.openai.chat.options.model:deepseek-v4-flash}")
    private String fallbackModel;

    @Value("${spring.ai.openai.chat.options.temperature:0.1}")
    private double fallbackTemperature;

  private final Map<Long, ChatClient> clientCache = new ConcurrentHashMap<>();

    /**
     * 获取场景对应的 ChatClient
     */
    public ChatClient getChatClient(AiScenarioEnum scenario) {
        AiModelEntity model = resolveModel(scenario);
        if (model == null) {
            return buildFallbackClient();
        }
        return clientCache.computeIfAbsent(model.getId(), id -> ChatClient.create(buildChatModel(model)));
    }

    /**
     * 按模型 ID 获取 ChatClient
     */
    public ChatClient getChatClientByModelId(Long modelId) {
        if (modelId == null) {
            return getChatClient(AiScenarioEnum.CHAT);
        }
        AiModelEntity model = aiModelMapper.selectById(modelId);
        if (model == null || !CommonStatusEnum.ACTIVE.name().equals(model.getStatus())) {
            return getChatClient(AiScenarioEnum.CHAT);
        }
        return clientCache.computeIfAbsent(model.getId(), id -> ChatClient.create(buildChatModel(model)));
    }

    /**
     * 获取默认 ChatClient（对话场景）
     */
    public ChatClient getDefaultChatClient() {
        return getChatClient(AiScenarioEnum.CHAT);
    }

    /**
     * 测试模型连通性
     */
    public String testModel(AiModelEntity model) {
        ChatModel chatModel = buildChatModel(model);
        String reply = ChatClient.create(chatModel).prompt().user("ping").call().content();
        return reply != null ? reply.substring(0, Math.min(reply.length(), 100)) : "ok";
    }

    /**
     * 清除缓存
     */
    public void evict(Long modelId) {
        clientCache.remove(modelId);
    }

    /**
     * 清除全部缓存
     */
    public void evictAll() {
        clientCache.clear();
    }

    private AiModelEntity resolveModel(AiScenarioEnum scenario) {
        List<AiModelScenarioEntity> bindings = aiModelScenarioMapper.selectList(
                new LambdaQueryWrapper<AiModelScenarioEntity>()
                        .eq(AiModelScenarioEntity::getScenario, scenario.name())
                        .orderByAsc(AiModelScenarioEntity::getPriority));
        for (AiModelScenarioEntity binding : bindings) {
            AiModelEntity model = aiModelMapper.selectById(binding.getModelId());
            if (model != null && CommonStatusEnum.ACTIVE.name().equals(model.getStatus())) {
                return model;
            }
        }
        List<AiModelEntity> active = aiModelMapper.selectList(
                new LambdaQueryWrapper<AiModelEntity>().eq(AiModelEntity::getStatus, CommonStatusEnum.ACTIVE.name()));
        return active.stream().min(Comparator.comparing(AiModelEntity::getId)).orElse(null);
    }

    private ChatModel buildChatModel(AiModelEntity model) {
        String apiKey = apiKeyEncryptor.decrypt(model.getApiKeyEnc());
        OpenAiApi openAiApi = OpenAiApi.builder()
                .baseUrl(model.getBaseUrl())
                .apiKey(apiKey)
                .build();
        double temp = model.getTemperature() != null ? model.getTemperature().doubleValue() : 0.1;
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model.getModelCode())
                .temperature(temp)
                .maxTokens(model.getMaxTokens())
                .build();
        return OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(options)
                .build();
    }

    private ChatClient buildFallbackClient() {
        if (fallbackApiKey == null || fallbackApiKey.isBlank()) {
            log.warn("无可用 DB 模型且未配置 spring.ai.openai.api-key");
            return null;
        }
        OpenAiApi openAiApi = OpenAiApi.builder()
                .baseUrl(fallbackBaseUrl)
                .apiKey(fallbackApiKey)
                .build();
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(fallbackModel)
                .temperature(fallbackTemperature)
                .build();
        return ChatClient.create(OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(options)
                .build());
    }
}
