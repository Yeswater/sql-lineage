<template>
  <el-dialog v-model="visible" :title="report?.title || '影响报告'" width="640px" destroy-on-close>
    <div v-loading="loading">
      <el-alert v-if="report?.truncated" type="warning" :closable="false" show-icon :title="report.truncateHint || '报告已截断'" />
      <div v-if="report" class="narrative-body">
        <p v-for="(p, i) in report.paragraphs" :key="i" class="narrative-para">{{ p }}</p>
        <div v-if="report.highlightNodes?.length" class="narrative-nodes">
          <span class="narrative-label">关联表：</span>
          <el-tag v-for="n in report.highlightNodes" :key="n" size="small" style="margin: 2px">{{ n }}</el-tag>
        </div>
      </div>
    </div>
    <template #footer>
      <el-button @click="copyMarkdown">复制 Markdown</el-button>
      <el-button type="primary" @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import {
  generateLineageNarrative,
  LineageNarrativeDirection,
  type LineageNarrative
} from '../../api/ai'

const visible = ref(false)
const loading = ref(false)
const report = ref<LineageNarrative | null>(null)

const markdownText = computed(() => {
  if (!report.value) return ''
  const lines = [`# ${report.value.title}`, '']
  report.value.paragraphs?.forEach(p => lines.push(p, ''))
  if (report.value.highlightNodes?.length) {
    lines.push('## 关联表', report.value.highlightNodes.join(', '))
  }
  return lines.join('\n')
})

async function open(tableName: string, direction: typeof LineageNarrativeDirection[keyof typeof LineageNarrativeDirection] = LineageNarrativeDirection.DOWN) {
  visible.value = true
  loading.value = true
  report.value = null
  try {
    report.value = await generateLineageNarrative({ tableName, direction, maxDepth: 5 })
  } catch {
    ElMessage.error('生成影响报告失败')
    visible.value = false
  } finally {
    loading.value = false
  }
}

async function copyMarkdown() {
  try {
    await navigator.clipboard.writeText(markdownText.value)
    ElMessage.success('已复制 Markdown')
  } catch {
    ElMessage.error('复制失败')
  }
}

defineExpose({ open })
</script>

<style scoped>
.narrative-body {
  max-height: 420px;
  overflow: auto;
}

.narrative-para {
  margin: 0 0 12px;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
}

.narrative-nodes {
  margin-top: 12px;
}

.narrative-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  display: block;
  margin-bottom: 6px;
}
</style>
