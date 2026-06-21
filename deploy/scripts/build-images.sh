#!/usr/bin/env bash
# 构建全部业务镜像（需在仓库根目录或 deploy 目录执行）
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEPLOY_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
TAG="${TAG:-latest}"

export TAG

echo "==> 构建业务镜像 (TAG=${TAG})"
cd "${DEPLOY_DIR}"
docker compose build sql-lineage-web sql-lineage-server sqlglot-parser

echo "==> 构建完成"
docker images | grep -E 'sql-lineage|sqlglot-parser' || true
