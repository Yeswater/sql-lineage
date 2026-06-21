#!/usr/bin/env bash
# 一键启动（离线模式加 --offline 参数）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
OFFLINE=false
MONITORING=false

for arg in "$@"; do
  case "${arg}" in
    --offline) OFFLINE=true ;;
    --monitoring) MONITORING=true ;;
  esac
done

cd "${DEPLOY_DIR}"

if [[ ! -f .env ]]; then
  echo "提示: 未找到 .env，从 .env.example 复制"
  cp .env.example .env
  echo "请编辑 deploy/.env 填入 AI_API_KEY 后重新运行"
  exit 1
fi

COMPOSE=(docker compose)
if [[ "${OFFLINE}" == true ]]; then
  "${SCRIPT_DIR}/load-images.sh"
fi
if [[ "${MONITORING}" == true ]]; then
  COMPOSE+=(--profile monitoring)
fi

echo "==> 启动服务"
if [[ "${OFFLINE}" == true ]]; then
  "${COMPOSE[@]}" up -d --no-build
else
  "${COMPOSE[@]}" up -d --build
fi

echo "==> 等待后端健康检查..."
for i in $(seq 1 30); do
  if curl -sf http://localhost:8080/actuator/health >/dev/null 2>&1; then
    echo "后端已就绪"
    break
  fi
  sleep 3
done

echo ""
echo "访问地址:"
echo "  前端:     http://localhost"
echo "  API:      http://localhost:8080"
echo "  Sidecar:  http://localhost:8081/health"
echo "  MQ 控制台: http://localhost:8086"
echo "  默认账号: admin / admin123"
