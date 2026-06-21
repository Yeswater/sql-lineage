#!/usr/bin/env bash
# 导出 Docker 镜像为 tar 包，便于离线部署（Mac / Linux / Windows Docker Desktop）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
IMAGES_DIR="${DEPLOY_DIR}/images"
TAG="${TAG:-latest}"

export TAG

mkdir -p "${IMAGES_DIR}"

echo "==> 确保业务镜像已构建 (TAG=${TAG})"
"${SCRIPT_DIR}/build-images.sh"

BUSINESS_IMAGES=(
  "sql-lineage-web:${TAG}"
  "sql-lineage-server:${TAG}"
  "sqlglot-parser:${TAG}"
)

INFRA_IMAGES=(
  "postgres:16-alpine"
  "swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/apache/rocketmq:5.3.0"
  "swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/apacherocketmq/rocketmq-dashboard:latest"
  "swr.cn-north-4.myhuaweicloud.com/ddn-k8s/quay.io/prometheus/prometheus:v2.53.0"
  "swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/grafana/grafana:11.1.0"
)

pull_if_missing() {
  local img="$1"
  if ! docker image inspect "${img}" >/dev/null 2>&1; then
    echo "    pull ${img}"
    docker pull "${img}"
  fi
}

echo "==> 拉取/确认基础设施镜像"
for img in "${INFRA_IMAGES[@]}"; do
  pull_if_missing "${img}"
done

save_image() {
  local img="$1"
  local name="${img//\//_}"
  name="${name//:/_}"
  local out="${IMAGES_DIR}/${name}.tar"
  echo "    save ${img} -> ${out}"
  docker save -o "${out}" "${img}"
}

echo "==> 导出业务镜像"
for img in "${BUSINESS_IMAGES[@]}"; do
  save_image "${img}"
done

echo "==> 导出基础设施镜像"
for img in "${INFRA_IMAGES[@]}"; do
  save_image "${img}"
done

echo "==> 生成镜像清单"
MANIFEST="${IMAGES_DIR}/manifest.txt"
{
  echo "# SQL 血缘分析平台 Docker 镜像清单"
  echo "# 生成时间: $(date -Iseconds)"
  echo "# TAG=${TAG}"
  echo ""
  for img in "${BUSINESS_IMAGES[@]}" "${INFRA_IMAGES[@]}"; do
    echo "${img}"
  done
} > "${MANIFEST}"

echo "==> 完成。镜像包目录: ${IMAGES_DIR}"
ls -lh "${IMAGES_DIR}"/*.tar
