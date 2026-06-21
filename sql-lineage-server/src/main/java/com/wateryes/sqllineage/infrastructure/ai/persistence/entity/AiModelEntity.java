package com.wateryes.sqllineage.infrastructure.ai.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 大模型配置实体——对应 lineage.ai_model
 */
@TableName("ai_model")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiModelEntity {

    /** 模型 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 展示名称 */
    @TableField("model_name")
    private String modelName;

    /** 提供商：OPENAI_COMPAT 等 */
    private String provider;

    /** API 基础地址 */
    @TableField("base_url")
    private String baseUrl;

    /** 加密后的 API Key */
    @TableField("api_key_enc")
    private String apiKeyEnc;

    /** 模型编码 */
    @TableField("model_code")
    private String modelCode;

    /** 温度参数 */
    private BigDecimal temperature;

    /** 最大 Token */
    @TableField("max_tokens")
    private Integer maxTokens;

    /** 状态：ACTIVE / DISABLED */
    private String status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
