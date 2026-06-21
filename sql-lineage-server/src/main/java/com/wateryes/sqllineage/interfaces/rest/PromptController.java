package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.ai.PromptTemplateUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptTemplateUpdateDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptTemplateVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Prompt 模板读写 API
 */
@RestController
@RequestMapping("/api/v1/prompts")
public class PromptController {

    private final PromptTemplateUseCase promptTemplateUseCase;

    public PromptController(PromptTemplateUseCase promptTemplateUseCase) {
        this.promptTemplateUseCase = promptTemplateUseCase;
    }

    /**
     * 列出全部 Prompt 模板
     */
    @GetMapping
    public Result<PromptTemplateVO.ListResponse> listPrompts() {
        return Result.success(promptTemplateUseCase.listAll());
    }

    /**
     * 获取指定 Prompt 模板
     */
    @GetMapping("/{key}")
    public Result<PromptTemplateVO> getPrompt(@PathVariable("key") String key) {
        return Result.success(promptTemplateUseCase.getByKey(key));
    }

    /**
     * 更新 Prompt 模板（管理员）
     */
    @PutMapping("/{key}")
    @PreAuthorize("hasRole('admin')")
    public Result<PromptTemplateVO> updatePrompt(@PathVariable("key") String key,
                                                 @Valid @RequestBody PromptTemplateUpdateDTO body) {
        return Result.success(promptTemplateUseCase.update(key, body));
    }
}
