#!/usr/bin/env bash
# 从 deploy/images/*.tar 加载镜像（离线环境）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IMAGES_DIR="$(cd "${SCRIPT_DIR}/../images" && pwd)"

if [[ ! -d "${IMAGES_DIR}" ]]; then
  echo "错误: 未找到 ${IMAGES_DIR}，请先在有网络的机器上运行 export-images.sh"
  exit 1
fi

shopt -s nullglob
tars=("${IMAGES_DIR}"/*.tar)
if [[ ${#tars[@]} -eq 0 ]]; then
  echo "错误: ${IMAGES_DIR} 下无 .tar 文件"
  exit 1
fi

echo "==> 加载 ${#tars[@]} 个镜像包"
for tar in "${tars[@]}"; do
  echo "    docker load -i $(basename "${tar}")"
  docker load -i "${tar}"
done

echo "==> 加载完成"
docker images | grep -E 'sql-lineage|sqlglot|postgres|rocketmq|prometheus|grafana' || true
