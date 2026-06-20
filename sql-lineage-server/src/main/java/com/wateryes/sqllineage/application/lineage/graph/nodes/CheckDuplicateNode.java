package com.wateryes.sqllineage.application.lineage.graph.nodes;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.application.lineage.AnalysisFlowNodeService;
import com.wateryes.sqllineage.application.lineage.graph.AnalysisState;
import com.wateryes.sqllineage.infrastructure.persistence.entity.LineageAnalysisEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.LineageAnalysisMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 节点 2：MD5 去重检查
 * <p>
 * 根据规范化 SQL 的 MD5 值查询数据库，判断该 SQL 是否已被分析过。
 * 若已存在则标记为重复，Graph 将跳过后续 AI 分析步骤。
 *
 * @author wateryes
 */
@Component
public class CheckDuplicateNode extends AbstractGraphNode {

    private final LineageAnalysisMapper analysisMapper;

    @Autowired
    public CheckDuplicateNode(AnalysisFlowNodeService flowNodeService,
                              LineageAnalysisMapper analysisMapper) {
        super("check_duplicate", "MD5 去重检查", flowNodeService, 2);
        this.analysisMapper = analysisMapper;
    }

    @Override
    protected Map<String, Object> processNode(AnalysisState state) {
        Map<String, Object> updates = new HashMap<>();

        // 如果上游已标记跳过，则直接传递
        if (Boolean.TRUE.equals(state.isDuplicate()) || state.getSqlMd5() == null) {
            updates.put("skipped", true);
            updates.put("skipReason", "上游已跳过或无 MD5");
            return updates;
        }

        String sqlMd5 = state.getSqlMd5();
        boolean exists = analysisMapper.selectCount(
                new LambdaQueryWrapper<LineageAnalysisEntity>()
                        .eq(LineageAnalysisEntity::getSqlMd5, sqlMd5)
        ) > 0;

        if (exists) {
            updates.put("duplicate", true);
            updates.put("isDuplicate", true);
            updates.put("skipped", true);
            updates.put("skipReason", "MD5=" + sqlMd5 + " 已存在，跳过 AI 分析");
        } else {
            updates.put("duplicate", false);
            updates.put("isDuplicate", false);
        }

        return updates;
    }

    @Override
    protected String buildOutputSummary(Map<String, Object> result) {
        Boolean dup = (Boolean) result.get("duplicate");
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("duplicate", Boolean.TRUE.equals(dup));
        output.put("message", Boolean.TRUE.equals(dup) ? "重复 SQL，跳过后续分析" : "无重复，继续分析");
        return buildOutputLog(output);
    }
}
