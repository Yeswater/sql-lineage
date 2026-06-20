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
import ThreadPoolTab from '../components/ops/ThreadPoolTab.vue'
import SystemHealthTab from '../components/ops/SystemHealthTab.vue'

const route = useRoute()
const router = useRouter()

const tabs = [
  { name: 'error-logs', label: '错误日志', component: ErrorLogTab },
  { name: 'thread-pool', label: '线程池', component: ThreadPoolTab },
  { name: 'health', label: '系统健康', component: SystemHealthTab }
]

const activeTab = ref(route.query.tab || 'error-logs')

watch(activeTab, (val) => {
  router.replace({ query: { tab: val } })
})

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
