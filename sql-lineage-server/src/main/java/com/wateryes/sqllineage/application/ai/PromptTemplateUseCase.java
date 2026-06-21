package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.ai.model.PromptTemplateStatus;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.PromptTemplateEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.PromptTemplateMapper;
import com.wateryes.sqllineage.infrastructure.security.SecurityUtils;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptTemplateUpdateDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptTemplateVO;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Prompt 模板读写用例
 */
@Service
public class PromptTemplateUseCase {

    private static final Logger log = LoggerFactory.getLogger(PromptTemplateUseCase.class);

    private final PromptTemplateMapper promptTemplateMapper;
    private final PromptRegistryService promptRegistryService;

    public PromptTemplateUseCase(PromptTemplateMapper promptTemplateMapper,
                                 PromptRegistryService promptRegistryService) {
        this.promptTemplateMapper = promptTemplateMapper;
        this.promptRegistryService = promptRegistryService;
    }

    /**
     * 启动时确保 classpath 默认 Prompt 已入库
     */
    @PostConstruct
    public void ensureSeedTemplates() {
        for (PromptKey key : PromptKey.values()) {
            PromptTemplateEntity existing = findByKey(key.getConfigKey());
            if (existing != null) {
                continue;
            }
            String content = loadClasspathDefault(key);
            PromptTemplateEntity entity = PromptTemplateEntity.builder()
                    .promptKey(key.getConfigKey())
                    .content(content)
                    .version(key.getDefaultVersion())
                    .status(PromptTemplateStatus.ACTIVE.name())
                    .updatedBy("system")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            promptTemplateMapper.insert(entity);
            log.info("已种子 Prompt 模板: {}", key.getConfigKey());
        }
        promptRegistryService.invalidateCache();
    }

    /**
     * 列出全部 Prompt 模板
     */
    public PromptTemplateVO.ListResponse listAll() {
        List<PromptTemplateVO> items = new ArrayList<>();
        for (PromptKey key : PromptKey.values()) {
            items.add(toVo(key, findByKey(key.getConfigKey())));
        }
        return PromptTemplateVO.ListResponse.builder().templates(items).build();
    }

    /**
     * 按 key 获取 Prompt 模板
     */
    public PromptTemplateVO getByKey(String configKey) {
        PromptKey key = resolveKey(configKey);
        PromptTemplateEntity entity = requireEntity(key);
        return toVo(key, entity);
    }

    /**
     * 读取启用中的 Prompt 正文（供 Registry 使用）
     */
    public String getActiveContent(PromptKey key) {
        PromptTemplateEntity entity = findByKey(key.getConfigKey());
        if (entity == null) {
            return null;
        }
        if (!PromptTemplateStatus.ACTIVE.name().equals(entity.getStatus())) {
            return null;
        }
        return entity.getContent();
    }

    /**
     * 更新 Prompt 模板
     */
    @Transactional
    public PromptTemplateVO update(String configKey, PromptTemplateUpdateDTO dto) {
        PromptKey key = resolveKey(configKey);
        PromptTemplateEntity entity = requireEntity(key);

        entity.setContent(dto.getContent().trim());
        if (dto.getVersion() != null && !dto.getVersion().isBlank()) {
            entity.setVersion(dto.getVersion().trim());
        }
        if (dto.getStatus() != null && !dto.getStatus().isBlank()) {
            validateStatus(dto.getStatus());
            entity.setStatus(dto.getStatus().trim().toUpperCase());
        }
        entity.setUpdatedBy(resolveOperator());
        entity.setUpdatedAt(LocalDateTime.now());
        promptTemplateMapper.updateById(entity);

        promptRegistryService.invalidateCache();
        return toVo(key, entity);
    }

    private PromptTemplateEntity requireEntity(PromptKey key) {
        PromptTemplateEntity entity = findByKey(key.getConfigKey());
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "Prompt 模板不存在: " + key.getConfigKey());
        }
        return entity;
    }

    private PromptTemplateEntity findByKey(String configKey) {
        return promptTemplateMapper.selectOne(
                new LambdaQueryWrapper<PromptTemplateEntity>()
                        .eq(PromptTemplateEntity::getPromptKey, configKey));
    }

    private PromptKey resolveKey(String configKey) {
        try {
            return PromptKey.fromConfigKey(configKey);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(BizCode.PARAM_ERROR, ex.getMessage());
        }
    }

    private void validateStatus(String status) {
        try {
            PromptTemplateStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(BizCode.PARAM_ERROR, "无效 status: " + status);
        }
    }

    private String resolveOperator() {
        if (SecurityUtils.getLoginUser() != null) {
            return SecurityUtils.getLoginUser().getUsername();
        }
        return "system";
    }

    private PromptTemplateVO toVo(PromptKey key, PromptTemplateEntity entity) {
        String content = entity != null ? entity.getContent() : promptRegistryService.getPrompt(key);
        String version = entity != null ? entity.getVersion() : promptRegistryService.getVersion(key);
        String status = entity != null ? entity.getStatus() : PromptTemplateStatus.ACTIVE.name();
        String updatedBy = entity != null ? entity.getUpdatedBy() : null;
        LocalDateTime updatedAt = entity != null ? entity.getUpdatedAt() : null;
        return PromptTemplateVO.builder()
                .promptKey(key.getConfigKey())
                .label(key.name())
                .content(content)
                .version(version)
                .status(status)
                .updatedBy(updatedBy)
                .updatedAt(updatedAt)
                .build();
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
        return promptRegistryService.getPrompt(key);
    }
}
