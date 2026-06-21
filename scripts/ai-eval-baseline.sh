#!/usr/bin/env bash
# 淘宝电商场景 AI 评测基线脚本（us_7_03）
set -euo pipefail

BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
SCENARIO_DIR="$(cd "$(dirname "$0")/../docs/test/淘宝电商数仓测试场景" && pwd)"
PROMPT_VERSION="${PROMPT_VERSION:-v1}"

echo "== AI 评测基线 =="
echo "后端: $BASE_URL"
echo "Prompt 版本: $PROMPT_VERSION"
echo "场景目录: $SCENARIO_DIR"

if ! curl -sf "$BASE_URL/actuator/health" >/dev/null 2>&1; then
  echo "警告: 后端未响应 $BASE_URL，请先启动 Spring Boot"
fi

SQL_FILES=()
while IFS= read -r f; do
  SQL_FILES+=("$f")
  [ "${#SQL_FILES[@]}" -ge 20 ] && break
done < <(find "$SCENARIO_DIR" -name '*.sql' -print 2>/dev/null | sort)

if [ ${#SQL_FILES[@]} -eq 0 ]; then
  echo "未找到 SQL 文件，跳过批量分析"
else
  echo "找到 ${#SQL_FILES[@]} 个 SQL 文件（最多 20）"
  PAYLOAD='{"sqlTexts":['
  first=1
  for f in "${SQL_FILES[@]}"; do
    sql=$(python3 -c "import json,sys; print(json.dumps(open(sys.argv[1],encoding='utf-8').read()))" "$f")
    if [ $first -eq 1 ]; then first=0; else PAYLOAD+=','; fi
    PAYLOAD+="$sql"
  done
  PAYLOAD+='],"taskName":"ai-eval-baseline"}'
  echo "提交批量分析..."
  RESP=$(curl -s -X POST "$BASE_URL/api/v1/sqllineage/analyze/batch" \
    -H 'Content-Type: application/json' \
    -d "$PAYLOAD")
  if echo "$RESP" | python3 -c "import sys,json; d=json.load(sys.stdin); exit(0 if d.get('code')==200 else 1)" 2>/dev/null; then
    echo "批量任务响应: $RESP"
  else
    echo "批量分析失败: $RESP"
    exit 1
  fi
fi

echo ""
echo "== 质量指标 =="
curl -sf "$BASE_URL/api/v1/ai/quality/metrics" | python3 -m json.tool || echo "无法获取 /api/v1/ai/quality/metrics"

echo ""
echo "完成。可将输出登记为基线，供后续 US 对比。"
