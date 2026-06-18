package com.wateryes.sqllineage.application.lineage.fusion;

import com.wateryes.sqllineage.domain.lineage.model.LineageTableNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 表级血缘融合器
 * <p>
 * 对比解析器和 AI 的表级结果，以 parser 结果为主、AI 补充的方式合并去重。
 */
@Component
public class TableLineageFuser {

    /**
     * 融合表级血缘结果（去重合并）
     *
     * @param parserTables 传统解析器识别的表列表
     * @param aiTables     AI 模型识别的表列表
     * @return 融合去重后的表列表
     */
    public List<LineageTableNode> fuse(List<LineageTableNode> parserTables, List<LineageTableNode> aiTables) {
        // 以表名为 key 去重，保留 parser 的为主，AI 补充 parser 没有的
        Map<String, LineageTableNode> merged = new LinkedHashMap<>();
        if (parserTables != null) {
            for (LineageTableNode t : parserTables) {
                merged.putIfAbsent(t.getTableName(), t);
            }
        }
        if (aiTables != null) {
            for (LineageTableNode t : aiTables) {
                merged.putIfAbsent(t.getTableName(), t);
            }
        }
        return new ArrayList<>(merged.values());
    }
}
