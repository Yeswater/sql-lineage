package com.wateryes.sqllineage.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 外部监控（Prometheus / Grafana）访问配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "sqllineage.monitoring")
public class MonitoringProperties {

    /** Grafana 根地址，如 http://localhost:3000 */
    private String grafanaBaseUrl = "http://localhost:3000";

    /** Prometheus 根地址，如 http://localhost:9090 */
    private String prometheusBaseUrl = "http://localhost:9090";

    /** Grafana 主大盘 UID（对应 provisioning 中的 dashboard uid） */
    private String grafanaDashboardUid = "sql-lineage-overview";

    /** Grafana 主大盘展示名称（URL slug，可与 title 一致） */
    private String grafanaDashboardSlug = "sql-lineage-platform";

    /** iframe 嵌入 kiosk 模式：tv 隐藏顶栏侧栏，1 仅隐藏侧栏 */
    private String grafanaEmbedKioskMode = "tv";
}
