# Docker 离线镜像包

本目录存放 `export-images.sh` 导出的 `.tar` 镜像文件，用于在无外网或无法构建源码的目标机器上部署。

## 生成（在有网络的开发机）

```bash
cd deploy
chmod +x scripts/*.sh
./scripts/export-images.sh
```

将本目录下全部 `.tar` 与 `manifest.txt` 拷贝到目标机器（U 盘、内网共享均可）。

## 加载并启动（目标机器）

要求已安装 [Docker Desktop](https://www.docker.com/products/docker-desktop/)（Mac / Windows）或 Docker Engine（Linux）。

```bash
cd deploy
cp .env.example .env   # 填入 AI_API_KEY
./scripts/start.sh --offline
```

含监控栈：

```bash
./scripts/start.sh --offline --monitoring
```

## 镜像列表

| 文件前缀 | 说明 |
|---------|------|
| `sql-lineage-web_*` | Vue 3 前端（Nginx） |
| `sql-lineage-server_*` | Spring Boot 后端 |
| `sqlglot-parser_*` | Python SQLGlot Sidecar |
| `postgres_16-alpine_*` | PostgreSQL 16 |
| `*_rocketmq_*` | RocketMQ NameServer / Broker |
| `*_rocketmq-dashboard_*` | RocketMQ 控制台 |
| `*_prometheus_*` | Prometheus（可选） |
| `*_grafana_*` | Grafana（可选） |

> `.tar` 文件体积较大，默认不纳入 Git。首次克隆仓库后需自行执行 `export-images.sh` 生成。
