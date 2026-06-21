<template>
  <div class="insight-panel">
    <div class="insight-panel__head">
      <span class="insight-panel__title">上下文洞察</span>
      <el-button text size="small" :loading="loading" @click="load">刷新</el-button>
    </div>
    <div v-loading="loading" class="insight-panel__body">
      <el-empty v-if="!insights.length && !loading" description="暂无洞察" :image-size="48" />
      <el-card v-for="(item, idx) in insights" :key="idx" shadow="never" class="insight-card">
        <div class="insight-card__head">
          <el-tag size="small" :type="severityTag(item.severity)">{{ item.severity }}</el-tag>
          <strong>{{ item.title }}</strong>
        </div>
        <p class="insight-card__detail">{{ item.detail }}</p>
        <router-link v-if="item.actionLink" :to="item.actionLink">
          <el-button text size="small">查看</el-button>
        </router-link>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, watch, computed } from 'vue'
import { listInsights, InsightSeverity, type InsightItem } from '../../api/ai'

const props = defineProps<{
  analysisId?: number | string | null
  tableName?: string | null
}>()

const loading = ref(false)
const insights = ref<InsightItem[]>([])

const contextKey = computed(() => {
  if (props.tableName) {
    return `table:${props.tableName}`
  }
  if (props.analysisId != null && props.analysisId !== '') {
    return `analysis:${props.analysisId}`
  }
  return ''
})

function severityTag(severity: string) {
  return {
    [InsightSeverity.INFO]: 'info',
    [InsightSeverity.WARN]: 'warning',
    [InsightSeverity.CRITICAL]: 'danger'
  }[severity] || 'info'
}

async function load() {
  if (!contextKey.value) {
    insights.value = []
    return
  }
  loading.value = true
  try {
    insights.value = await listInsights(contextKey.value) || []
  } catch {
    insights.value = []
  } finally {
    loading.value = false
  }
}

watch(contextKey, load, { immediate: true })
</script>

<style scoped>
.insight-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.insight-panel__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
}

.insight-panel__title {
  font-size: 13px;
  font-weight: 600;
}

.insight-panel__body {
  flex: 1;
  overflow: auto;
  padding: 10px;
}

.insight-card {
  margin-bottom: 8px;
}

.insight-card__head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 13px;
}

.insight-card__detail {
  margin: 0 0 6px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-regular);
}
</style>
