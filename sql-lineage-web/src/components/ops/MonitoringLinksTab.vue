<template>
  <div class="ops-tab-page monitoring-links">
    <div v-if="showStatsFallback" class="business-stats-bar">
      <div
        v-for="item in statItems"
        :key="item.key"
        class="stat-item"
        :class="{ 'stat-item--clickable': item.link }"
        @click="item.link && $router.push(item.link)"
      >
        <div class="stat-item__label">{{ item.label }}</div>
        <div class="stat-item__value">{{ item.value }}</div>
      </div>
    </div>

    <div class="monitoring-toolbar">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="monitoring-hint"
        title="系统监控由 Prometheus 采集、Grafana 展示。下方为内嵌大盘，也可在新标签页打开完整 Grafana。"
      />
      <el-button
        v-if="grafanaLink"
        type="primary"
        @click="openInNewTab(grafanaLink)"
      >
        <el-icon class="btn-icon"><Link /></el-icon>
        在新标签打开
      </el-button>
    </div>

    <div v-loading="loading" class="grafana-embed-wrap">
      <iframe
        v-if="embedUrl"
        :src="embedUrl"
        class="grafana-embed"
        title="Grafana 系统监控大盘"
      />
      <el-empty v-else-if="!loading" description="无法加载 Grafana 嵌入地址" />
    </div>

    <div v-if="secondaryLinks.length > 0" class="secondary-links">
      <span class="secondary-label">其他入口：</span>
      <el-button
        v-for="item in secondaryLinks"
        :key="item.id"
        text
        size="small"
        @click="openInNewTab(item)"
      >
        {{ item.title }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Link } from '@element-plus/icons-vue'
import { fetchMonitoringLinks } from '../../api/ops'
import { getDashboardStats } from '../../api/lineage'

const loading = ref(false)
const links = ref([])
const stats = ref(null)

const grafanaLink = computed(() => links.value.find((item) => item.id === 'grafana-overview'))

const embedUrl = computed(() => {
  const grafana = grafanaLink.value
  if (!grafana) {
    return ''
  }
  if (grafana.embedUrl) {
    return grafana.embedUrl
  }
  if (grafana.url) {
    const sep = grafana.url.includes('?') ? '&' : '?'
    return `${grafana.url}${sep}kiosk=tv`
  }
  return ''
})

const secondaryLinks = computed(() =>
  links.value.filter((item) => item.id !== 'grafana-overview')
)

/** Grafana 未嵌入时展示业务 Stat fallback */
const showStatsFallback = computed(() => !loading.value && !embedUrl.value && stats.value)

const statItems = computed(() => {
  if (!stats.value) {
    return []
  }
  return [
    { key: 'total', label: '分析总数', value: stats.value.totalAnalyses ?? 0 },
    { key: 'today', label: '今日新增', value: stats.value.todayAnalyses ?? 0 },
    { key: 'tables', label: '涉及表数', value: stats.value.tableCount ?? 0 },
    {
      key: 'errors',
      label: '错误数',
      value: stats.value.errorCount ?? 0,
      link: '/ops?tab=error-logs'
    }
  ]
})

onMounted(() => {
  loadLinks()
  loadStatsFallback()
})

async function loadLinks() {
  loading.value = true
  try {
    links.value = await fetchMonitoringLinks()
  } catch {
    ElMessage.error('加载监控链接失败')
    links.value = []
  } finally {
    loading.value = false
  }
}

async function loadStatsFallback() {
  try {
    stats.value = await getDashboardStats()
  } catch {
    stats.value = null
  }
}

function openInNewTab(item) {
  const target = resolveUrl(item.url)
  if (!target) {
    return
  }
  window.open(target, '_blank', 'noopener,noreferrer')
}

function resolveUrl(url) {
  if (!url) {
    return ''
  }
  if (url.startsWith('http://') || url.startsWith('https://')) {
    return url
  }
  if (url.startsWith('/')) {
    return `${window.location.origin}${url}`
  }
  return url
}
</script>

<style scoped>
.business-stats-bar {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  flex-shrink: 0;
  margin-bottom: 12px;
}

.stat-item {
  padding: 12px 16px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-bg-color, #fff);
}

.stat-item--clickable {
  cursor: pointer;
}

.stat-item--clickable:hover {
  border-color: var(--el-color-primary-light-5);
  background: var(--el-color-primary-light-9);
}

.stat-item__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.stat-item__value {
  margin-top: 4px;
  font-size: 22px;
  font-weight: 700;
  color: var(--el-text-color-primary);
}

.monitoring-links {
  display: flex;
  flex-direction: column;
  min-height: 0;
  height: 100%;
}

.monitoring-toolbar {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  flex-shrink: 0;
  margin-bottom: 12px;
}

.monitoring-hint {
  flex: 1;
  min-width: 0;
}

.grafana-embed-wrap {
  flex: 1;
  min-height: 0;
  min-height: 480px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  overflow: hidden;
  background: var(--el-fill-color-blank);
}

.grafana-embed {
  width: 100%;
  height: 100%;
  min-height: 480px;
  border: 0;
  display: block;
}

.secondary-links {
  flex-shrink: 0;
  margin-top: 12px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 8px;
}

.secondary-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.btn-icon {
  margin-right: 4px;
}
</style>
