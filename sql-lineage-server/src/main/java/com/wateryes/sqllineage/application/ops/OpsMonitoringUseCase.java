package com.wateryes.sqllineage.application.ops;

import com.wateryes.sqllineage.infrastructure.config.MonitoringProperties;
import com.wateryes.sqllineage.interfaces.rest.dto.OpsMonitoringLinkVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 运维监控外链用例
 */
@Service
public class OpsMonitoringUseCase {

    private final MonitoringProperties monitoringProperties;

    public OpsMonitoringUseCase(MonitoringProperties monitoringProperties) {
        this.monitoringProperties = monitoringProperties;
    }

    /**
     * 构建 Prometheus / Grafana 跳转列表
     *
     * @return 外链项
     */
    public List<OpsMonitoringLinkVO> listMonitoringLinks() {
        String grafanaBase = trimTrailingSlash(monitoringProperties.getGrafanaBaseUrl());
        String prometheusBase = trimTrailingSlash(monitoringProperties.getPrometheusBaseUrl());
        String dashboardPath = "/d/" + monitoringProperties.getGrafanaDashboardUid()
                + "/" + monitoringProperties.getGrafanaDashboardSlug();
        String grafanaPageUrl = grafanaBase + dashboardPath + "?orgId=1";
        String kioskMode = monitoringProperties.getGrafanaEmbedKioskMode();
        String embedQuery = kioskMode != null && !kioskMode.isBlank()
                ? "?orgId=1&kiosk=" + kioskMode.trim()
                : "?orgId=1&kiosk=tv";
        String grafanaEmbedUrl = grafanaBase + dashboardPath + embedQuery;

        List<OpsMonitoringLinkVO> links = new ArrayList<>();
        links.add(OpsMonitoringLinkVO.builder()
                .id("grafana-overview")
                .title("Grafana 系统监控大盘")
                .description("JVM、HTTP、CPU/内存与采集目标状态（推荐入口）")
                .url(grafanaPageUrl)
                .embedUrl(grafanaEmbedUrl)
                .external(true)
                .build());
        links.add(OpsMonitoringLinkVO.builder()
                .id("prometheus-targets")
                .title("Prometheus 采集目标")
                .description("查看 sql-lineage-server 等指标抓取是否 UP")
                .url(prometheusBase + "/targets")
                .external(true)
                .build());
        links.add(OpsMonitoringLinkVO.builder()
                .id("prometheus-graph")
                .title("Prometheus 即时查询")
                .description("自定义 PromQL 查询与调试")
                .url(prometheusBase + "/graph")
                .external(true)
                .build());
        links.add(OpsMonitoringLinkVO.builder()
                .id("actuator-prometheus")
                .title("Actuator Prometheus 端点")
                .description("后端原始指标文本（开发调试）")
                .url("/actuator/prometheus")
                .external(true)
                .build());
        return links;
    }

    private static String trimTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
