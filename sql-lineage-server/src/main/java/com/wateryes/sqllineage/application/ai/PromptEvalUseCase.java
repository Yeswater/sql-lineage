package com.wateryes.sqllineage.application.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wateryes.sqllineage.domain.ai.model.AiScenarioEnum;
import com.wateryes.sqllineage.domain.ai.model.PromptKey;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.ai.AiApiCallHelper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.PromptEvalCaseEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.entity.PromptEvalRunEntity;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.PromptEvalCaseMapper;
import com.wateryes.sqllineage.infrastructure.ai.persistence.mapper.PromptEvalRunMapper;
import com.wateryes.sqllineage.infrastructure.security.SecurityUtils;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalCaseDTO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalCaseResultVO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalCaseVO;
import com.wateryes.sqllineage.interfaces.rest.dto.PromptEvalRunVO;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Prompt 评测用例——固定用例集跑批并记录结果
 */
@Service
public class PromptEvalUseCase {

    private static final Logger log = LoggerFactory.getLogger(PromptEvalUseCase.class);

    private static final String DEFAULT_PROMPT_KEY = PromptKey.LINEAGE_CHAT.getConfigKey();

    private final PromptEvalCaseMapper caseMapper;
    private final PromptEvalRunMapper runMapper;
    private final PromptRegistryService promptRegistryService;
    private final AiModelRouter aiModelRouter;
    private final AiApiCallHelper aiApiCallHelper;
    private final ObjectMapper objectMapper;

    public PromptEvalUseCase(PromptEvalCaseMapper caseMapper,
                             PromptEvalRunMapper runMapper,
                             PromptRegistryService promptRegistryService,
                             AiModelRouter aiModelRouter,
                             AiApiCallHelper aiApiCallHelper,
                             ObjectMapper objectMapper) {
        this.caseMapper = caseMapper;
        this.runMapper = runMapper;
        this.promptRegistryService = promptRegistryService;
        this.aiModelRouter = aiModelRouter;
        this.aiApiCallHelper = aiApiCallHelper;
        this.objectMapper = objectMapper;
    }

    /**
     * 种子内置黄金用例
     */
    @PostConstruct
    public void ensureBuiltinCases() {
        seedCase("淘宝订单表影响", "查询 dwd_order_detail 表的下游影响有哪些？", "下游,影响,order");
        seedCase("用户维度溯源", "dws_user_profile 的数据来自哪些上游表？", "上游,溯源,user");
        seedCase("商品类目血缘", "dim_item_category 与 fact_item_sales 之间有什么血缘关系？", "item,category,血缘");
        seedCase("支付流水解析", "解释 ods_payment_log 到 dwd_payment 的血缘链路", "payment,ods,dwd");
        seedCase("店铺汇总说明", "ads_shop_daily_summary 依赖哪些中间层表？", "shop,summary,依赖");
    }

    /**
     * 列出指定 Prompt 的评测用例
     */
    public List<PromptEvalCaseVO> listCases(String promptKey) {
        String key = resolvePromptKey(promptKey);
        return caseMapper.selectList(new LambdaQueryWrapper<PromptEvalCaseEntity>()
                        .eq(PromptEvalCaseEntity::getPromptKey, key)
                        .orderByAsc(PromptEvalCaseEntity::getId))
                .stream()
                .map(this::toCaseVo)
                .toList();
    }

    /**
     * 新增评测用例
     */
    @Transactional
    public PromptEvalCaseVO createCase(String promptKey, PromptEvalCaseDTO dto) {
        String key = resolvePromptKey(promptKey);
        PromptEvalCaseEntity entity = PromptEvalCaseEntity.builder()
                .promptKey(key)
                .caseName(dto.getCaseName().trim())
                .inputText(dto.getInputText().trim())
                .expectKeywords(dto.getExpectKeywords())
                .builtin(false)
                .build();
        caseMapper.insert(entity);
        return toCaseVo(entity);
    }

    /**
     * 更新评测用例
     */
    @Transactional
    public PromptEvalCaseVO updateCase(String promptKey, Long caseId, PromptEvalCaseDTO dto) {
        PromptEvalCaseEntity entity = requireCase(caseId, resolvePromptKey(promptKey));
        if (Boolean.TRUE.equals(entity.getBuiltin())) {
            throw new BusinessException(BizCode.FORBIDDEN, "内置用例不可修改");
        }
        entity.setCaseName(dto.getCaseName().trim());
        entity.setInputText(dto.getInputText().trim());
        entity.setExpectKeywords(dto.getExpectKeywords());
        entity.setUpdatedAt(LocalDateTime.now());
        caseMapper.updateById(entity);
        return toCaseVo(entity);
    }

    /**
     * 删除评测用例
     */
    @Transactional
    public void deleteCase(String promptKey, Long caseId) {
        PromptEvalCaseEntity entity = requireCase(caseId, resolvePromptKey(promptKey));
        if (Boolean.TRUE.equals(entity.getBuiltin())) {
            throw new BusinessException(BizCode.FORBIDDEN, "内置用例不可删除");
        }
        caseMapper.deleteById(caseId);
    }

    /**
     * 运行评测
     */
    @Transactional
    public PromptEvalRunVO runEval(String promptKey) {
        String key = resolvePromptKey(promptKey);
        List<PromptEvalCaseEntity> cases = caseMapper.selectList(
                new LambdaQueryWrapper<PromptEvalCaseEntity>()
                        .eq(PromptEvalCaseEntity::getPromptKey, key)
                        .orderByAsc(PromptEvalCaseEntity::getId));

        if (cases.isEmpty()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "暂无评测用例");
        }

        PromptKey promptKeyEnum = PromptKey.fromConfigKey(key);
        String systemPrompt = promptRegistryService.getPrompt(promptKeyEnum);
        ChatClient chatClient = aiModelRouter.getChatClient(AiScenarioEnum.CHAT);

        long startMs = System.currentTimeMillis();
        List<PromptEvalCaseResultVO> results = new ArrayList<>();
        int passed = 0;

        for (PromptEvalCaseEntity evalCase : cases) {
            long caseStart = System.currentTimeMillis();
            PromptEvalCaseResultVO caseResult = runSingleCase(chatClient, systemPrompt, evalCase);
            caseResult.setDurationMs(System.currentTimeMillis() - caseStart);
            results.add(caseResult);
            if (Boolean.TRUE.equals(caseResult.getPassed())) {
                passed++;
            }
        }

        long durationMs = System.currentTimeMillis() - startMs;
        String resultJson;
        try {
            resultJson = objectMapper.writeValueAsString(results);
        } catch (JsonProcessingException e) {
            resultJson = "[]";
        }

        PromptEvalRunEntity runEntity = PromptEvalRunEntity.builder()
                .promptKey(key)
                .passedCount(passed)
                .totalCount(cases.size())
                .durationMs(durationMs)
                .modelLabel("CHAT")
                .resultJson(resultJson)
                .triggeredBy(resolveOperator())
                .build();
        runMapper.insert(runEntity);

        return toRunVo(runEntity, results);
    }

    /**
     * 评测运行历史
     */
    public List<PromptEvalRunVO> listRuns(String promptKey) {
        String key = resolvePromptKey(promptKey);
        return runMapper.selectList(new LambdaQueryWrapper<PromptEvalRunEntity>()
                        .eq(PromptEvalRunEntity::getPromptKey, key)
                        .orderByDesc(PromptEvalRunEntity::getId)
                        .last("LIMIT 20"))
                .stream()
                .map(run -> toRunVo(run, parseResults(run.getResultJson())))
                .toList();
    }

    private PromptEvalCaseResultVO runSingleCase(ChatClient chatClient, String systemPrompt,
                                                 PromptEvalCaseEntity evalCase) {
        if (chatClient == null) {
            return PromptEvalCaseResultVO.builder()
                    .caseId(evalCase.getId())
                    .caseName(evalCase.getCaseName())
                    .passed(false)
                    .outputPreview("")
                    .failReason("AI 服务未启用")
                    .build();
        }

        try {
            String output = aiApiCallHelper.executeWithRetry(
                    () -> chatClient.prompt()
                            .system(systemPrompt)
                            .user(evalCase.getInputText())
                            .call()
                            .content(),
                    "PromptEvalUseCase.runSingleCase",
                    evalCase.getInputText().length());

            boolean passed = matchKeywords(output, evalCase.getExpectKeywords());
            String preview = output != null && output.length() > 200 ? output.substring(0, 200) + "..." : output;
            return PromptEvalCaseResultVO.builder()
                    .caseId(evalCase.getId())
                    .caseName(evalCase.getCaseName())
                    .passed(passed)
                    .outputPreview(preview)
                    .failReason(passed ? null : "未命中期望关键词：" + evalCase.getExpectKeywords())
                    .build();
        } catch (Exception e) {
            return PromptEvalCaseResultVO.builder()
                    .caseId(evalCase.getId())
                    .caseName(evalCase.getCaseName())
                    .passed(false)
                    .failReason("调用失败：" + e.getMessage())
                    .build();
        }
    }

    private boolean matchKeywords(String output, String expectKeywords) {
        if (!StringUtils.hasText(expectKeywords)) {
            return StringUtils.hasText(output);
        }
        if (!StringUtils.hasText(output)) {
            return false;
        }
        String lowerOutput = output.toLowerCase(Locale.ROOT);
        return Arrays.stream(expectKeywords.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .allMatch(kw -> lowerOutput.contains(kw.toLowerCase(Locale.ROOT)));
    }

    private void seedCase(String name, String input, String keywords) {
        Long count = caseMapper.selectCount(new LambdaQueryWrapper<PromptEvalCaseEntity>()
                .eq(PromptEvalCaseEntity::getPromptKey, DEFAULT_PROMPT_KEY)
                .eq(PromptEvalCaseEntity::getCaseName, name));
        if (count != null && count > 0) {
            return;
        }
        caseMapper.insert(PromptEvalCaseEntity.builder()
                .promptKey(DEFAULT_PROMPT_KEY)
                .caseName(name)
                .inputText(input)
                .expectKeywords(keywords)
                .builtin(true)
                .build());
        log.info("已种子 Prompt 评测用例: {}", name);
    }

    private PromptEvalCaseEntity requireCase(Long caseId, String promptKey) {
        PromptEvalCaseEntity entity = caseMapper.selectById(caseId);
        if (entity == null || !promptKey.equals(entity.getPromptKey())) {
            throw new BusinessException(BizCode.NOT_FOUND, "评测用例不存在");
        }
        return entity;
    }

    private String resolvePromptKey(String promptKey) {
        if (!StringUtils.hasText(promptKey)) {
            return DEFAULT_PROMPT_KEY;
        }
        PromptKey.fromConfigKey(promptKey);
        return promptKey;
    }

    private PromptEvalCaseVO toCaseVo(PromptEvalCaseEntity entity) {
        return PromptEvalCaseVO.builder()
                .id(entity.getId())
                .promptKey(entity.getPromptKey())
                .caseName(entity.getCaseName())
                .inputText(entity.getInputText())
                .expectKeywords(entity.getExpectKeywords())
                .builtin(entity.getBuiltin())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private PromptEvalRunVO toRunVo(PromptEvalRunEntity entity, List<PromptEvalCaseResultVO> caseResults) {
        return PromptEvalRunVO.builder()
                .id(entity.getId())
                .promptKey(entity.getPromptKey())
                .passedCount(entity.getPassedCount())
                .totalCount(entity.getTotalCount())
                .durationMs(entity.getDurationMs())
                .modelLabel(entity.getModelLabel())
                .caseResults(caseResults)
                .triggeredBy(entity.getTriggeredBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private List<PromptEvalCaseResultVO> parseResults(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return Arrays.asList(objectMapper.readValue(json, PromptEvalCaseResultVO[].class));
        } catch (Exception e) {
            return List.of();
        }
    }

    private String resolveOperator() {
        if (SecurityUtils.getLoginUser() != null) {
            return SecurityUtils.getLoginUser().getUsername();
        }
        return "system";
    }
}
