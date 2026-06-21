# DTS008-006：Prometheus 采集 sql-lineage-server 403 与 Docker 9323 失败

> **阶段**：阶段 8 — 企业级系统管理  
> **状态**：已修复  
> **优先级**：P1 功能异常  
> **发现日期**：2026-06-21  
> **关联 US**：us_8_13_运维中心对接PrometheusGrafana  

## 1. 现象描述

- Prometheus Targets 中 `sql-lineage-server` 显示 **403**
- `docker` job 报错：`dial tcp 192.168.65.254:9323: connect: connection refused`

## 2. 复现步骤

1. 宿主机启动后端 8080，`docker compose --profile monitoring up prometheus`
2. 打开 http://localhost:9090/targets

## 3. 根因分析

- **403**：`SecurityConfig` 仅放行 `/actuator/health`，`/actuator/prometheus` 需认证
- **9323**：Docker Desktop for macOS 默认不监听 9323 指标端口，该 scrape 配置不适用本地开发

## 4. 修复方案

- Security 放行 `/actuator/prometheus`（仅指标端点，供内网 Prometheus 抓取）
- 从默认 `prometheus.yml` 移除 `docker` job，附说明文档

## 5. 涉及文件

- `SecurityConfig.java`、`JwtAuthenticationFilter.java`
- `deploy/prometheus/prometheus.yml`

## 6. 验证标准

- `curl http://localhost:8080/actuator/prometheus` 返回 200 且含 `jvm_memory`
- Prometheus Targets 中 `sql-lineage-server` 为 UP

## 7. 修复记录

2026-06-21：已放行 prometheus 端点并移除无效 docker scrape。
