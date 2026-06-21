<template>
  <PageShell layout="fill">
    <el-tabs v-model="activeTab" class="ops-tabs" @tab-change="onTabChange">
      <el-tab-pane
        v-for="tab in tabs"
        :key="tab.name"
        :label="tab.label"
        :name="tab.name"
        :lazy="true"
      >
        <component :is="tab.component" />
      </el-tab-pane>
    </el-tabs>
  </PageShell>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageShell from '../components/layout/PageShell.vue'
import ErrorLogTab from '../components/ops/ErrorLogTab.vue'
import MonitoringLinksTab from '../components/ops/MonitoringLinksTab.vue'

const route = useRoute()
const router = useRouter()

const tabs = [
  { name: 'error-logs', label: '错误日志', component: ErrorLogTab },
  { name: 'monitoring', label: '监控大盘', component: MonitoringLinksTab }
]

/** 旧 Tab 名兼容到监控跳转 */
function normalizeTab(tab) {
  if (tab === 'health' || tab === 'thread-pool') {
    return 'monitoring'
  }
  if (tab === 'monitoring' || tab === 'error-logs') {
    return tab
  }
  return 'error-logs'
}

const activeTab = ref(normalizeTab(route.query.tab))

watch(activeTab, (val) => {
  router.replace({ query: { tab: val } })
})

watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = normalizeTab(tab)
  }
)

function onTabChange() {
  /* URL 已通过 watch 同步 */
}
</script>

<style scoped>
.ops-tabs {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.ops-tabs :deep(.el-tabs__header) {
  flex-shrink: 0;
  margin-bottom: 12px;
}

.ops-tabs :deep(.el-tabs__content) {
  flex: 1;
  min-height: 0;
}

.ops-tabs :deep(.el-tab-pane) {
  height: 100%;
}
</style>
