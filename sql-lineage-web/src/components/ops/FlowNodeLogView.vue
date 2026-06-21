<template>
  <div class="flow-node-log-view">
    <template v-if="showDescription && structured && structured.description">
      <div class="log-section">
        <div class="log-label">节点说明</div>
        <p class="log-desc">{{ structured.description }}</p>
      </div>
    </template>

    <template v-if="structured?.input">
      <div class="log-section">
        <div class="log-label">输入</div>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="SQL 字符数">
            {{ structured.input.sqlChars ?? '-' }}
          </el-descriptions-item>
          <el-descriptions-item v-if="inputSql" label="SQL 预览" :span="2">
            <SqlPreviewCell :sql="inputSql" :max-len="120" :lines="2" />
          </el-descriptions-item>
        </el-descriptions>
      </div>
    </template>

    <template v-else-if="legacyText">
      <div class="log-section">
        <div class="log-label">{{ title }}</div>
        <pre class="log-pre">{{ legacyText }}</pre>
      </div>
    </template>

    <template v-if="structured?.output && scalarEntries.length">
      <div class="log-section">
        <div class="log-label">{{ title === '输入' ? '输出' : title }}</div>
        <el-descriptions :column="2" border size="small" class="output-desc">
          <el-descriptions-item
            v-for="[key, val] in scalarEntries"
            :key="key"
            :label="fieldLabel(key)"
            :span="isPreviewTextKey(key) ? 2 : 1"
          >
            <pre v-if="isPreviewTextKey(key)" class="log-pre">{{ formatOutputValue(key, val) }}</pre>
            <span v-else>{{ formatOutputValue(key, val) }}</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>
    </template>

    <div v-if="parsedJson" class="log-section parsed-json-section">
      <div class="section-header">
        <span class="log-label">解析结果 JSON</span>
        <el-button size="small" link type="primary" @click="copyText(parsedJson)">复制 JSON</el-button>
      </div>
      <pre class="log-pre json-pre">{{ parsedJson }}</pre>
    </div>

    <div v-if="parseFailedRaw" class="log-section raw-fail-section">
      <div class="section-header">
        <span class="log-label">JSON 解析失败 — 原始响应</span>
        <el-button size="small" link type="primary" @click="copyText(parseFailedRaw)">复制原文</el-button>
      </div>
      <pre class="log-pre">{{ parseFailedRaw }}</pre>
    </div>

    <div v-if="relationRows.length" class="log-section">
      <div class="relation-title">字段关系预览</div>
      <el-table :data="relationRows" size="small" stripe>
        <el-table-column prop="sourceTable" label="源表" :min-width="LINEAGE_REL_COL.sourceTable" show-overflow-tooltip />
        <el-table-column prop="sourceColumn" label="源列" :min-width="LINEAGE_REL_COL.sourceColumn" show-overflow-tooltip />
        <el-table-column prop="targetTable" label="目标表" :min-width="LINEAGE_REL_COL.targetTable" show-overflow-tooltip />
        <el-table-column prop="targetColumn" label="目标列" :min-width="LINEAGE_REL_COL.targetColumn" show-overflow-tooltip />
        <el-table-column prop="relationType" label="类型" :width="LINEAGE_REL_COL.relationType" />
      </el-table>
    </div>

    <div v-if="agentView" class="log-section agent-view-section">
      <div class="log-label">Agent 协作摘要</div>
      <el-descriptions :column="1" border size="small">
        <el-descriptions-item label="角色">{{ agentView.role || '-' }}</el-descriptions-item>
        <el-descriptions-item label="摘要">{{ agentView.summary || '-' }}</el-descriptions-item>
        <el-descriptions-item label="关系数">{{ agentView.relationCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="agentView.highlights?.length" label="要点">
          <ul class="agent-highlights">
            <li v-for="(h, i) in agentView.highlights" :key="i">{{ h }}</li>
          </ul>
        </el-descriptions-item>
      </el-descriptions>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import SqlPreviewCell from '../common/SqlPreviewCell.vue'
import {
  parseFlowNodeLog,
  relationPreviewRows,
  OUTPUT_FIELD_LABELS,
  formatOutputValue,
  isPreviewTextKey,
  isSpecialOutputKey,
  parsedJsonText,
  isParseFailedOutput,
  parseFailedRawText
} from '../../shared/flowNodeLogDisplay'
import { LINEAGE_REL_COL } from '../../shared/tableColumns'

const props = defineProps({
  raw: { type: String, default: '' },
  title: { type: String, default: '输出' },
  showDescription: { type: Boolean, default: true }
})

const structured = computed(() => parseFlowNodeLog(props.raw))

const inputSql = computed(() => {
  const input = structured.value?.input
  if (!input) return ''
  return input.sqlText || input.sqlPreview || ''
})

const legacyText = computed(() => {
  const log = structured.value
  if (!log || log.v === 1) return ''
  return log.output?.message ? String(log.output.message) : props.raw
})

const scalarEntries = computed(() => {
  const out = structured.value?.output
  if (!out) return []
  return Object.entries(out).filter(([key]) => !isSpecialOutputKey(key))
})

const relationRows = computed(() => relationPreviewRows(structured.value?.output))

const agentView = computed(() => structured.value?.output?.agentView ?? null)

const parsedJson = computed(() => {
  const out = structured.value?.output
  if (isParseFailedOutput(out)) return ''
  return parsedJsonText(out)
})

const parseFailedRaw = computed(() => {
  const out = structured.value?.output
  if (!isParseFailedOutput(out)) return ''
  return parseFailedRawText(out)
})

function fieldLabel(key) {
  return OUTPUT_FIELD_LABELS[key] || key
}

async function copyText(text) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.error('复制失败')
  }
}
</script>

<style scoped>
.flow-node-log-view {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.log-section {
  margin-bottom: 4px;
}

.log-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 4px;
}

.log-desc {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-regular);
}

.log-pre {
  margin: 0;
  padding: 8px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}

.output-desc {
  margin-bottom: 8px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 4px;
}

.section-header .log-label {
  margin-bottom: 0;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.json-pre {
  max-height: 360px;
  overflow: auto;
}

.raw-fail-section {
  border: 1px dashed var(--el-color-warning);
  border-radius: 8px;
  padding: 8px;
}

.relation-title {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin: 8px 0 4px;
}

.agent-view-section {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 8px;
}

.agent-highlights {
  margin: 0;
  padding-left: 18px;
}
</style>
