package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.iam.model.CommonStatusEnum;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiKeyEncryptor;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelScenarioEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiModelMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.AiModelScenarioMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI 模型管理用例
 */
@Service
public class AiModelUseCase {

    @Autowired
    private AiModelMapper aiModelMapper;

    @Autowired
    private AiModelScenarioMapper aiModelScenarioMapper;

    @Autowired
    private AiApiKeyEncryptor apiKeyEncryptor;

    @Autowired
    private AiModelRouter aiModelRouter;

    /**
     * 分页查询模型
     *
     * @param pageNum    页码
     * @param pageSize   每页条数
     * @param keyword    名称/编码关键字
     * @param status     状态筛选：ACTIVE / DISABLED
     */
    public IPage<AiModelEntity> page(int pageNum, int pageSize, String keyword, String status) {
        LambdaQueryWrapper<AiModelEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(AiModelEntity::getModelName, keyword)
                    .or().like(AiModelEntity::getModelCode, keyword));
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(AiModelEntity::getStatus, status.trim());
        }
        wrapper.orderByDesc(AiModelEntity::getId);
        IPage<AiModelEntity> page = aiModelMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        page.getRecords().forEach(this::maskEntity);
        return page;
    }

    /**
     * 查询全部可用模型（下拉）
     */
    public List<AiModelEntity> listActive() {
        List<AiModelEntity> list = aiModelMapper.selectList(
                new LambdaQueryWrapper<AiModelEntity>().eq(AiModelEntity::getStatus, CommonStatusEnum.ACTIVE.name()));
        list.forEach(this::maskEntity);
        return list;
    }

    /**
     * 按 ID 查询
     */
    public AiModelEntity getById(Long id) {
        AiModelEntity entity = aiModelMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "模型不存在");
        }
        maskEntity(entity);
        return entity;
    }

    /**
     * 创建模型
     */
    @Transactional
    public AiModelEntity create(AiModelEntity entity, String plainApiKey) {
        if (plainApiKey != null && !plainApiKey.isBlank()) {
            entity.setApiKeyEnc(apiKeyEncryptor.encrypt(plainApiKey));
        }
        if (entity.getStatus() == null) {
            entity.setStatus(CommonStatusEnum.ACTIVE.name());
        }
        aiModelMapper.insert(entity);
        aiModelRouter.evict(entity.getId());
        maskEntity(entity);
        return entity;
    }

    /**
     * 更新模型
     */
    @Transactional
    public AiModelEntity update(AiModelEntity entity, String plainApiKey) {
        AiModelEntity existing = aiModelMapper.selectById(entity.getId());
        if (existing == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "模型不存在");
        }
        if (plainApiKey != null && !plainApiKey.isBlank()) {
            entity.setApiKeyEnc(apiKeyEncryptor.encrypt(plainApiKey));
        } else {
            entity.setApiKeyEnc(existing.getApiKeyEnc());
        }
        aiModelMapper.updateById(entity);
        aiModelRouter.evict(entity.getId());
        maskEntity(entity);
        return entity;
    }

    /**
     * 删除模型
     */
    @Transactional
    public void delete(Long id) {
        aiModelScenarioMapper.delete(new LambdaQueryWrapper<AiModelScenarioEntity>()
                .eq(AiModelScenarioEntity::getModelId, id));
        aiModelMapper.deleteById(id);
        aiModelRouter.evict(id);
    }

    /**
     * 绑定场景
     */
    @Transactional
    public void bindScenarios(Long modelId, List<String> scenarios) {
        if (aiModelMapper.selectById(modelId) == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "模型不存在");
        }
        aiModelScenarioMapper.delete(new LambdaQueryWrapper<AiModelScenarioEntity>()
                .eq(AiModelScenarioEntity::getModelId, modelId));
        if (scenarios != null) {
            int priority = 0;
            for (String scenario : scenarios) {
                AiModelScenarioEntity bind = new AiModelScenarioEntity();
                bind.setModelId(modelId);
                bind.setScenario(scenario);
                bind.setPriority(priority++);
                aiModelScenarioMapper.insert(bind);
            }
        }
        aiModelRouter.evictAll();
    }

    /**
     * 查询模型的场景绑定
     */
    public List<String> getScenarios(Long modelId) {
        return aiModelScenarioMapper.selectList(
                new LambdaQueryWrapper<AiModelScenarioEntity>()
                        .eq(AiModelScenarioEntity::getModelId, modelId)
                        .orderByAsc(AiModelScenarioEntity::getPriority))
                .stream().map(AiModelScenarioEntity::getScenario).collect(Collectors.toList());
    }

    /**
     * 查询全部场景绑定映射
     */
    public Map<Long, List<String>> scenarioMap() {
        return aiModelScenarioMapper.selectList(null).stream()
                .collect(Collectors.groupingBy(
                        AiModelScenarioEntity::getModelId,
                        Collectors.mapping(AiModelScenarioEntity::getScenario, Collectors.toList())));
    }

    /**
     * 连通性测试
     */
    public String testConnection(Long modelId) {
        AiModelEntity entity = aiModelMapper.selectById(modelId);
        if (entity == null) {
            throw new BusinessException(BizCode.NOT_FOUND, "模型不存在");
        }
        return aiModelRouter.testModel(entity);
    }

    private void maskEntity(AiModelEntity entity) {
        if (entity.getApiKeyEnc() != null && !entity.getApiKeyEnc().isBlank()) {
            try {
                entity.setApiKeyEnc(apiKeyEncryptor.mask(apiKeyEncryptor.decrypt(entity.getApiKeyEnc())));
            } catch (Exception e) {
                entity.setApiKeyEnc("****");
            }
        }
    }
}
