package com.wateryes.sqllineage.infrastructure.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.application.ai.AiModelUseCase;
import com.wateryes.sqllineage.domain.ai.model.AiProviderEnum;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.infrastructure.ai.AiApiKeyEncryptor;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiModelMapper;
import com.wateryes.sqllineage.infrastructure.iam.persistence.entity.SysApiKeyEntity;
import com.wateryes.sqllineage.infrastructure.iam.persistence.mapper.SysApiKeyMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * IAM / AI 启动引导：默认模型与集成测试 API Key
 */
@Component
@org.springframework.context.annotation.Profile("!test")
public class IamBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IamBootstrapRunner.class);

    private static final String INTEGRATION_API_KEY = "integration-test-key";

    private final AiModelMapper aiModelMapper;
    private final AiModelUseCase aiModelUseCase;
    private final AiApiKeyEncryptor apiKeyEncryptor;
    private final SysApiKeyMapper sysApiKeyMapper;
    private final IamSequenceSynchronizer iamSequenceSynchronizer;

    @Value("${spring.ai.openai.api-key:}")
    private String fallbackApiKey;

    @Value("${spring.ai.openai.base-url:https://api.deepseek.com}")
    private String fallbackBaseUrl;

    @Value("${spring.ai.openai.chat.options.model:deepseek-v4-flash}")
    private String fallbackModel;

    public IamBootstrapRunner(AiModelMapper aiModelMapper,
                                AiModelUseCase aiModelUseCase,
                                AiApiKeyEncryptor apiKeyEncryptor,
                                SysApiKeyMapper sysApiKeyMapper,
                                IamSequenceSynchronizer iamSequenceSynchronizer) {
        this.aiModelMapper = aiModelMapper;
        this.aiModelUseCase = aiModelUseCase;
        this.apiKeyEncryptor = apiKeyEncryptor;
        this.sysApiKeyMapper = sysApiKeyMapper;
        this.iamSequenceSynchronizer = iamSequenceSynchronizer;
    }

    @Override
    public void run(ApplicationArguments args) {
        iamSequenceSynchronizer.syncAll();
        seedDefaultAiModel();
        seedIntegrationApiKey();
    }

    private void seedDefaultAiModel() {
        long count = aiModelMapper.selectCount(null);
        if (count > 0 || fallbackApiKey == null || fallbackApiKey.isBlank()) {
            return;
        }
        AiModelEntity model = AiModelEntity.builder()
                .modelName("DeepSeek 默认")
                .provider(AiProviderEnum.OPENAI_COMPAT.name())
                .baseUrl(fallbackBaseUrl)
                .modelCode(fallbackModel)
                .temperature(new BigDecimal("0.10"))
                .maxTokens(4096)
                .status(CommonStatusEnum.ACTIVE.name())
                .remark("从 application.yml 自动导入")
                .build();
        AiModelEntity created = aiModelUseCase.create(model, fallbackApiKey);
        aiModelUseCase.bindScenarios(created.getId(),
                List.of(AiScenarioEnum.ANALYZE.name(), AiScenarioEnum.CHAT.name(),
                        AiScenarioEnum.SCHEMA_SUGGEST.name(), AiScenarioEnum.AUTO_FIX.name()));
        log.info("已自动创建默认 AI 模型配置 id={}", created.getId());
    }

    private void seedIntegrationApiKey() {
        String hash = sha256Hex(INTEGRATION_API_KEY);
        long exists = sysApiKeyMapper.selectCount(
                new LambdaQueryWrapper<SysApiKeyEntity>().eq(SysApiKeyEntity::getApiKeyHash, hash));
        if (exists > 0) {
            return;
        }
        SysApiKeyEntity key = SysApiKeyEntity.builder()
                .keyName("integration-test")
                .apiKeyHash(hash)
                .status(CommonStatusEnum.ACTIVE.name())
                .remark("集成测试默认 Key: " + INTEGRATION_API_KEY)
                .build();
        sysApiKeyMapper.insert(key);
        log.info("已创建集成测试 API Key");
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
