package com.wateryes.sqllineage.interfaces.rest.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 运维中心外部监控跳转项
 */
@Data
@Builder
public class OpsMonitoringLinkVO {

    /** 唯一标识 */
    private String id;

    /** 展示标题 */
    private String title;

    /** 说明文案 */
    private String description;

    /** 跳转 URL */
    private String url;

    /** iframe 嵌入 URL（含 kiosk 参数，仅 Grafana 大盘等可嵌入项使用） */
    private String embedUrl;

    /** 是否在新窗口打开 */
    private boolean external;
}
