package com.wateryes.sqllineage.interfaces.rest.ai;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.wateryes.sqllineage.application.ai.AiModelUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.AiModelEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * AI 模型管理控制器
 */
@RestController
@RequestMapping("/api/v1/ai/models")
public class AiModelController {

    private final AiModelUseCase aiModelUseCase;

    public AiModelController(AiModelUseCase aiModelUseCase) {
        this.aiModelUseCase = aiModelUseCase;
    }

  /**
     * 分页查询模型
     */
    @GetMapping
    @PreAuthorize("hasAuthority('system:aimodel:query') or hasAuthority('system:aimodel:list')")
    public Result<IPage<AiModelEntity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String status) {
        return Result.success(aiModelUseCase.page(pageNum, pageSize, keyword, status));
    }

    /**
     * 可用模型列表（下拉）
     */
    @GetMapping("/active")
    public Result<List<AiModelEntity>> listActive() {
        return Result.success(aiModelUseCase.listActive());
    }

    /**
     * 模型详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('system:aimodel:query')")
    public Result<AiModelEntity> get(@PathVariable Long id) {
        return Result.success(aiModelUseCase.getById(id));
    }

    /**
     * 创建模型
     */
    @PostMapping
    @PreAuthorize("hasAuthority('system:aimodel:add')")
    public Result<AiModelEntity> create(@RequestBody Map<String, Object> body) {
        AiModelEntity entity = mapEntity(body);
        String apiKey = body.get("apiKey") != null ? body.get("apiKey").toString() : null;
        return Result.success(aiModelUseCase.create(entity, apiKey));
    }

    /**
     * 更新模型
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('system:aimodel:edit')")
    public Result<AiModelEntity> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        AiModelEntity entity = mapEntity(body);
        entity.setId(id);
        String apiKey = body.get("apiKey") != null ? body.get("apiKey").toString() : null;
        return Result.success(aiModelUseCase.update(entity, apiKey));
    }

    /**
     * 删除模型
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('system:aimodel:remove')")
    public Result<String> delete(@PathVariable Long id) {
        aiModelUseCase.delete(id);
        return Result.success("已删除");
    }

    /**
     * 绑定场景
     */
    @PutMapping("/{id}/scenarios")
    @PreAuthorize("hasAuthority('system:aimodel:edit')")
    public Result<String> bindScenarios(@PathVariable Long id, @RequestBody List<String> scenarios) {
        aiModelUseCase.bindScenarios(id, scenarios);
        return Result.success("场景绑定已更新");
    }

    /**
     * 查询场景绑定
     */
    @GetMapping("/{id}/scenarios")
    @PreAuthorize("hasAuthority('system:aimodel:query')")
    public Result<List<String>> getScenarios(@PathVariable Long id) {
        return Result.success(aiModelUseCase.getScenarios(id));
    }

    /**
     * 连通性测试
     */
    @PostMapping("/{id}/test")
    @PreAuthorize("hasAuthority('system:aimodel:edit')")
    public Result<String> test(@PathVariable Long id) {
        return Result.success(aiModelUseCase.testConnection(id));
    }

    private AiModelEntity mapEntity(Map<String, Object> body) {
        AiModelEntity entity = new AiModelEntity();
        if (body.get("modelName") != null) {
            entity.setModelName(body.get("modelName").toString());
        }
        if (body.get("provider") != null) {
            entity.setProvider(body.get("provider").toString());
        }
        if (body.get("baseUrl") != null) {
            entity.setBaseUrl(body.get("baseUrl").toString());
        }
        if (body.get("modelCode") != null) {
            entity.setModelCode(body.get("modelCode").toString());
        }
        if (body.get("temperature") != null) {
            entity.setTemperature(new java.math.BigDecimal(body.get("temperature").toString()));
        }
        if (body.get("maxTokens") != null) {
            entity.setMaxTokens(Integer.parseInt(body.get("maxTokens").toString()));
        }
        if (body.get("status") != null) {
            entity.setStatus(body.get("status").toString());
        }
        if (body.get("remark") != null) {
            entity.setRemark(body.get("remark").toString());
        }
        return entity;
    }
}
