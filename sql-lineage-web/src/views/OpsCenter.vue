<template>
  <div class="page-container ops-center">
    <el-tabs v-model="activeTab" @tab-click="handleTabClick">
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
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import FlowTrackTab from '../components/ops/FlowTrackTab.vue'
import ErrorLogTab from '../components/ops/ErrorLogTab.vue'
import ThreadPoolTab from '../components/ops/ThreadPoolTab.vue'
import SystemHealthTab from '../components/ops/SystemHealthTab.vue'

const route = useRoute()
const router = useRouter()

const tabs = [
  { name: 'flow-trace',  label: '流程跟踪', component: FlowTrackTab },
  { name: 'error-logs',  label: '错误日志', component: ErrorLogTab },
  { name: 'thread-pool', label: '线程池',   component: ThreadPoolTab },
  { name: 'health',      label: '系统健康', component: SystemHealthTab }
]

const activeTab = ref(route.query.tab || 'flow-trace')

watch(activeTab, (val) => {
  router.replace({ query: { tab: val } })
})

function handleTabClick() {
  // tab 切换时 URL 已通过 watch 自动同步
}
</script>

<style scoped>
.ops-center {
  /* 宽度由 .page-container 统一控制 */
}
</style>
