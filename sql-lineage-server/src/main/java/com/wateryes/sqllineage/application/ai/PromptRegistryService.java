package com.wateryes.sqllineage.application.ai;

import com.wateryes.sqllineage.application.system.SystemConfigUseCase;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.ai.model.PromptTemplateStatus;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.PromptTemplateEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.PromptTemplateMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/**
 * Prompt 外置注册表——从 system_config 加载，classpath 默认值作 fallback
 */
@Service
public class PromptRegistryService {

    private static final Logger log = LoggerFactory.getLogger(PromptRegistryService.class);

    private final SystemConfigUseCase systemConfigUseCase;
    private final PromptTemplateMapper promptTemplateMapper;

    /** 内存缓存：PromptKey → 内容 */
    private final Map<PromptKey, String> cache = new EnumMap<>(PromptKey.class);

    public PromptRegistryService(SystemConfigUseCase systemConfigUseCase,
                                 PromptTemplateMapper promptTemplateMapper) {
        this.systemConfigUseCase = systemConfigUseCase;
        this.promptTemplateMapper = promptTemplateMapper;
    }

    /**
     * 获取指定 Prompt 正文（优先 DB，其次 classpath）
     *
     * @param key Prompt 键
     * @return Prompt 文本
     */
    public String getPrompt(PromptKey key) {
        return cache.computeIfAbsent(key, this::loadPrompt);
    }

    /**
     * 获取 Prompt 当前版本号
     */
    public String getVersion(PromptKey key) {
        PromptTemplateEntity entity = promptTemplateMapper.selectOne(
                new LambdaQueryWrapper<PromptTemplateEntity>()
                        .eq(PromptTemplateEntity::getPromptKey, key.getConfigKey()));
        if (entity != null && entity.getVersion() != null && !entity.getVersion().isBlank()) {
            return entity.getVersion();
        }
        return systemConfigUseCase.getValue(key.versionConfigKey(), key.getDefaultVersion());
    }

    /**
     * 清除缓存（配置热更新后可调用）
     */
    public void invalidateCache() {
        cache.clear();
        log.info("Prompt 缓存已清除");
    }

    private String loadPrompt(PromptKey key) {
        String fromTemplate = loadFromPromptTemplate(key);
        if (fromTemplate != null && !fromTemplate.isBlank()) {
            return fromTemplate;
        }
        String fromDb = systemConfigUseCase.getValue(key.getConfigKey(), null);
        if (fromDb != null && !fromDb.isBlank()) {
            return fromDb;
        }
        return loadClasspathDefault(key);
    }

    private String loadFromPromptTemplate(PromptKey key) {
        PromptTemplateEntity entity = promptTemplateMapper.selectOne(
                new LambdaQueryWrapper<PromptTemplateEntity>()
                        .eq(PromptTemplateEntity::getPromptKey, key.getConfigKey()));
        if (entity == null) {
            return null;
        }
        if (!PromptTemplateStatus.ACTIVE.name().equals(entity.getStatus())) {
            return null;
        }
        return entity.getContent();
    }

    private String loadClasspathDefault(PromptKey key) {
        String path = "prompts/" + key.name().toLowerCase() + ".md";
        try {
            ClassPathResource resource = new ClassPathResource(path);
            if (resource.exists()) {
                return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            log.warn("加载 classpath Prompt 失败: {}", path, e);
        }
        return fallbackContent(key);
    }

    private String fallbackContent(PromptKey key) {
        return switch (key) {
            case AI_ANALYZE -> """
                    你是一个专业的 SQL 血缘分析专家。请分析用户提供的 SQL 语句，输出结构化 JSON，
                    字段说明：
                    - sqlType: SQL 类型，DDL/DML/DQL
                    - summary: 血缘分析摘要
                    - sourceTables: 源表列表
                    - targetTables: 目标表列表
                    - relations: 字段级关系列表
                    只输出 JSON，不要包含任何其他文字。
                    """;
            case AUTO_FIX -> """
                    你是一个专业的 SQL 血缘分析修复专家。分析传统引擎与 AI 的冲突根因并给出修复建议 JSON。
                    """;
            case SCHEMA_SUGGEST -> """
                    你是数据建模专家，根据 SQL 上下文推断未知表的列结构，输出 JSON。
                    """;
            case LINEAGE_CHAT -> """
                    你是一个专业的 SQL 血缘分析助手。可调用平台工具查询影响/溯源/表血缘，并用中文简洁回答。
                    """;
            case RAG_FEWSHOT -> """
                    以下是相似 SQL 的历史分析案例，供参考（勿照搬）：
                    """;
            case SCHEMA_RAG_FEWSHOT -> """
                    以下是相似表的历史建模案例，供参考（勿照搬）：
                    """;
            case AUDIT_COPILOT -> """
                    你是血缘审核 Copilot。根据 parser 与 AI 解析差异，给出审核建议 JSON，只输出 JSON。
                    """;
            case LINEAGE_NARRATIVE -> """
                    你是数据血缘叙事专家。根据结构化上下游表清单，用中文生成业务可读的影响/溯源报告，段落清晰。
                    """;
            case COMPARE_INTERPRET -> """
                    你是血缘分析对比专家。根据两次分析的结构化 diff，用中文解读新增/删除血缘及潜在误报风险，只输出 JSON。
                    """;
            case OPS_DIAGNOSE -> """
                    你是运维诊断专家。根据错误日志与堆栈摘要，归纳根因并给出可执行的排查步骤 JSON，不要包含敏感凭证。
                    """;
        };
    }
}
