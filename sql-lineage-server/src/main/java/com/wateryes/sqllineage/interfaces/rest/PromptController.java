package com.wateryes.sqllineage.interfaces.rest;

import com.wateryes.sqllineage.application.ai.PromptEvalUseCase;
import com.wateryes.sqllineage.application.ai.PromptTemplateUseCase;
import com.wateryes.sqllineage.domain.shared.Result;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalCaseDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalCaseVO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalRunVO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptTemplateUpdateDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptTemplateVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Prompt 模板读写 API
 */
@RestController
@RequestMapping("/api/v1/prompts")
public class PromptController {

    private final PromptTemplateUseCase promptTemplateUseCase;
    private final PromptEvalUseCase promptEvalUseCase;

    public PromptController(PromptTemplateUseCase promptTemplateUseCase,
                            PromptEvalUseCase promptEvalUseCase) {
        this.promptTemplateUseCase = promptTemplateUseCase;
        this.promptEvalUseCase = promptEvalUseCase;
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

    /**
     * 列出 Prompt 评测用例
     */
    @GetMapping("/{key}/eval/cases")
    @PreAuthorize("hasRole('admin')")
    public Result<List<PromptEvalCaseVO>> listEvalCases(@PathVariable("key") String key) {
        return Result.success(promptEvalUseCase.listCases(key));
    }

    /**
     * 新增评测用例
     */
    @PostMapping("/{key}/eval/cases")
    @PreAuthorize("hasRole('admin')")
    public Result<PromptEvalCaseVO> createEvalCase(@PathVariable("key") String key,
                                                   @Valid @RequestBody PromptEvalCaseDTO body) {
        return Result.success(promptEvalUseCase.createCase(key, body));
    }

    /**
     * 更新评测用例
     */
    @PutMapping("/{key}/eval/cases/{caseId}")
    @PreAuthorize("hasRole('admin')")
    public Result<PromptEvalCaseVO> updateEvalCase(@PathVariable("key") String key,
                                                   @PathVariable Long caseId,
                                                   @Valid @RequestBody PromptEvalCaseDTO body) {
        return Result.success(promptEvalUseCase.updateCase(key, caseId, body));
    }

    /**
     * 删除评测用例
     */
    @DeleteMapping("/{key}/eval/cases/{caseId}")
    @PreAuthorize("hasRole('admin')")
    public Result<String> deleteEvalCase(@PathVariable("key") String key,
                                         @PathVariable Long caseId) {
        promptEvalUseCase.deleteCase(key, caseId);
        return Result.success("已删除");
    }

    /**
     * 触发 Prompt 评测
     */
    @PostMapping("/{key}/eval/run")
    @PreAuthorize("hasRole('admin')")
    public Result<PromptEvalRunVO> runEval(@PathVariable("key") String key) {
        return Result.success(promptEvalUseCase.runEval(key));
    }

    /**
     * 评测运行历史
     */
    @GetMapping("/{key}/eval/runs")
    @PreAuthorize("hasRole('admin')")
    public Result<List<PromptEvalRunVO>> listEvalRuns(@PathVariable("key") String key) {
        return Result.success(promptEvalUseCase.listRuns(key));
    }
}
