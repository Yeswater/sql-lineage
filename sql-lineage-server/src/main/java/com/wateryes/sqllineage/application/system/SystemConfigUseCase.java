package com.wateryes.sqllineage.application.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wateryes.sqllineage.domain.shared.BizCode;
import com.wateryes.sqllineage.domain.shared.BusinessException;
import com.wateryes.sqllineage.infrastructure.persistence.entity.SystemConfigEntity;
import com.wateryes.sqllineage.infrastructure.persistence.mapper.SystemConfigMapper;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemConfigItemVO;
import com.wateryes.sqllineage.interfaces.rest.dto.SystemConfigUpdateItemDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 系统配置用例——读写 lineage.system_config
 */
@Service
public class SystemConfigUseCase {

    private static final Set<String> ALLOWED_KEYS = Set.of(
            "analyze_mode",
            "enable_ai_enhance",
            "parse_engine",
            "flow_tracking_auto_refresh",
            "lineage_graph_wheel_zoom",
            "lineage_graph_wheel_sensitivity",
            "lineage_graph_node_full_name",
            "lineage_graph_show_edge_type",
            "ai_max_input_sql_length",
            "ui_table_header_align",
            "ui_table_body_align",
            "ui_table_behavior",
            "workspace_composer_enter_submit"
    );

    private static final Set<String> ANALYZE_MODES = Set.of("HYBRID", "PARSER_ONLY", "AI_ONLY", "AUTO");
    private static final Set<String> PARSE_ENGINES = Set.of("jSqlParser", "sqlGlot", "auto");
    private static final Set<String> TABLE_TEXT_ALIGNS = Set.of("LEFT", "CENTER", "RIGHT");
    /** 血缘图谱缩放灵敏度下限 */
    private static final double GRAPH_WHEEL_SENSITIVITY_MIN = 0.3;
    /** 血缘图谱缩放灵敏度上限 */
    private static final double GRAPH_WHEEL_SENSITIVITY_MAX = 3.0;
    /** AI 输入 SQL 最大长度下限 */
    private static final int AI_MAX_INPUT_SQL_LENGTH_MIN = 4096;
    /** AI 输入 SQL 最大长度上限 */
    private static final int AI_MAX_INPUT_SQL_LENGTH_MAX = 65536;
    /** AI 输入 SQL 最大长度默认值 */
    public static final int AI_MAX_INPUT_SQL_LENGTH_DEFAULT = 20000;

    private final SystemConfigMapper systemConfigMapper;

    public SystemConfigUseCase(SystemConfigMapper systemConfigMapper) {
        this.systemConfigMapper = systemConfigMapper;
    }

    /**
     * 列出全部系统配置（含说明）
     */
    public List<SystemConfigItemVO> listAll() {
        List<SystemConfigEntity> entities = systemConfigMapper.selectList(
                new LambdaQueryWrapper<SystemConfigEntity>().orderByAsc(SystemConfigEntity::getId));
        List<SystemConfigItemVO> items = new ArrayList<>(entities.size());
        for (SystemConfigEntity entity : entities) {
            items.add(toVo(entity));
        }
        return items;
    }

    /**
     * 按 key 读取配置值，不存在时返回默认值
     */
    public String getValue(String configKey, String defaultValue) {
        SystemConfigEntity entity = systemConfigMapper.selectOne(
                new LambdaQueryWrapper<SystemConfigEntity>().eq(SystemConfigEntity::getConfigKey, configKey));
        if (entity == null || entity.getConfigValue() == null) {
            return defaultValue;
        }
        return entity.getConfigValue();
    }

    /**
     * 按 key 读取整型配置
     *
     * @param configKey    配置键
     * @param defaultValue 默认值
     * @return 解析后的整型值
     */
    public int getInt(String configKey, int defaultValue) {
        String raw = getValue(configKey, String.valueOf(defaultValue));
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    /**
     * 读取 AI 输入 SQL 最大长度（字符数）
     */
    public int getAiMaxInputSqlLength() {
        int value = getInt("ai_max_input_sql_length", AI_MAX_INPUT_SQL_LENGTH_DEFAULT);
        if (value < AI_MAX_INPUT_SQL_LENGTH_MIN) {
            return AI_MAX_INPUT_SQL_LENGTH_DEFAULT;
        }
        return Math.min(value, AI_MAX_INPUT_SQL_LENGTH_MAX);
    }

    /**
     * 批量更新配置
     */
    @Transactional
    public void updateBatch(List<SystemConfigUpdateItemDTO> updates) {
        if (updates == null || updates.isEmpty()) {
            return;
        }
        for (SystemConfigUpdateItemDTO item : updates) {
            if (item.getConfigKey() == null || item.getConfigKey().isBlank()) {
                throw new BusinessException(BizCode.BAD_REQUEST, "配置键不能为空");
            }
            if (!ALLOWED_KEYS.contains(item.getConfigKey())) {
                throw new BusinessException(BizCode.BAD_REQUEST, "不支持的配置键: " + item.getConfigKey());
            }
            validateValue(item.getConfigKey(), item.getConfigValue());
            SystemConfigEntity entity = systemConfigMapper.selectOne(
                    new LambdaQueryWrapper<SystemConfigEntity>()
                            .eq(SystemConfigEntity::getConfigKey, item.getConfigKey()));
            if (entity == null) {
                throw new BusinessException(BizCode.BAD_REQUEST, "配置项不存在: " + item.getConfigKey());
            }
            entity.setConfigValue(item.getConfigValue());
            systemConfigMapper.updateById(entity);
        }
    }

    /**
     * 返回 key-value Map，供前端 Store 初始化
     */
    public Map<String, String> asMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (SystemConfigItemVO item : listAll()) {
            map.put(item.getConfigKey(), item.getConfigValue());
        }
        return map;
    }

    private void validateValue(String key, String value) {
        if (value == null) {
            throw new BusinessException(BizCode.BAD_REQUEST, "配置值不能为空");
        }
        switch (key) {
            case "analyze_mode" -> {
                if (!ANALYZE_MODES.contains(value)) {
                    throw new BusinessException(BizCode.BAD_REQUEST, "无效的分析模式: " + value);
                }
            }
            case "enable_ai_enhance" -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new BusinessException(BizCode.BAD_REQUEST, "enable_ai_enhance 须为 true/false");
                }
            }
            case "parse_engine" -> {
                if (!PARSE_ENGINES.contains(value)) {
                    throw new BusinessException(BizCode.BAD_REQUEST, "无效的解析引擎: " + value);
                }
            }
            case "flow_tracking_auto_refresh", "lineage_graph_wheel_zoom",
                    "lineage_graph_show_edge_type", "lineage_graph_node_full_name",
                    "workspace_composer_enter_submit" -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new BusinessException(BizCode.BAD_REQUEST, key + " 须为 true/false");
                }
            }
            case "lineage_graph_wheel_sensitivity" -> validateGraphWheelSensitivity(value);
            case "ai_max_input_sql_length" -> validateAiMaxInputSqlLength(value);
            case "ui_table_header_align", "ui_table_body_align" -> validateTableTextAlign(value);
            case "ui_table_behavior" -> validateTableBehaviorJson(value);
            default -> {
            }
        }
    }

    /** 校验表格文本对齐枚举 */
    private void validateTableTextAlign(String value) {
        if (!TABLE_TEXT_ALIGNS.contains(value)) {
            throw new BusinessException(BizCode.BAD_REQUEST, "表格对齐须为 LEFT / CENTER / RIGHT");
        }
    }

    /** 校验表格行为 JSON 配置 */
    private void validateTableBehaviorJson(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(BizCode.BAD_REQUEST, "ui_table_behavior 不能为空");
        }
        try {
            new com.fasterxml.jackson.databind.ObjectMapper().readTree(value.trim());
        } catch (Exception ex) {
            throw new BusinessException(BizCode.BAD_REQUEST, "ui_table_behavior 须为合法 JSON");
        }
    }

    /** 校验血缘图谱缩放灵敏度（0.3～3.0） */
    private void validateGraphWheelSensitivity(String value) {
        double sensitivity;
        try {
            sensitivity = Double.parseDouble(value.trim());
        } catch (NumberFormatException ex) {
            throw new BusinessException(BizCode.BAD_REQUEST, "lineage_graph_wheel_sensitivity 须为数字");
        }
        if (sensitivity < GRAPH_WHEEL_SENSITIVITY_MIN || sensitivity > GRAPH_WHEEL_SENSITIVITY_MAX) {
            throw new BusinessException(BizCode.BAD_REQUEST,
                    "lineage_graph_wheel_sensitivity 须在 "
                            + GRAPH_WHEEL_SENSITIVITY_MIN + "～" + GRAPH_WHEEL_SENSITIVITY_MAX + " 之间");
        }
    }

    /** 校验 AI 输入 SQL 最大长度（4096～65536） */
    private void validateAiMaxInputSqlLength(String value) {
        int length;
        try {
            length = Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            throw new BusinessException(BizCode.BAD_REQUEST, "ai_max_input_sql_length 须为整数");
        }
        if (length < AI_MAX_INPUT_SQL_LENGTH_MIN || length > AI_MAX_INPUT_SQL_LENGTH_MAX) {
            throw new BusinessException(BizCode.BAD_REQUEST,
                    "ai_max_input_sql_length 须在 "
                            + AI_MAX_INPUT_SQL_LENGTH_MIN + "～" + AI_MAX_INPUT_SQL_LENGTH_MAX + " 之间");
        }
    }

    private SystemConfigItemVO toVo(SystemConfigEntity entity) {
        return SystemConfigItemVO.builder()
                .configKey(entity.getConfigKey())
                .configValue(entity.getConfigValue())
                .valueType(entity.getValueType())
                .label(entity.getLabel())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .build();
    }
}
