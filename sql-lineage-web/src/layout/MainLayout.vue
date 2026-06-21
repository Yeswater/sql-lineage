<template>
  <el-container class="app-container">
    <TopBar @toggle-sidebar="sidebarCollapsed = !sidebarCollapsed" />

    <el-container class="app-body">
      <SidebarNav :collapsed="sidebarCollapsed" />

      <el-main class="layout-main">
        <div class="layout-main-inner">
          <router-view />
        </div>
      </el-main>
    </el-container>

    <StatusBar />

    <AIChatWidget v-if="!isAiWorkspaceRoute" :analysis-id="currentAnalysisId" />
  </el-container>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import TopBar from '../components/layout/TopBar.vue'
import SidebarNav from '../components/layout/SidebarNav.vue'
import StatusBar from '../components/layout/StatusBar.vue'
import AIChatWidget from '../components/AIChatWidget.vue'
import { useAnalysisStore } from '../stores/analysisStore'

const route = useRoute()
const analysisStore = useAnalysisStore()

onMounted(() => {
  analysisStore.loadSystemConfig()
})

const sidebarCollapsed = ref(localStorage.getItem('sidebarCollapsed') === 'true')

watch(sidebarCollapsed, (val) => {
  localStorage.setItem('sidebarCollapsed', String(val))
})

const currentAnalysisId = computed(() => {
  if (route.name === 'LineageDetail' && route.params.id) {
    return Number(route.params.id)
  }
  return null
})

/** AI 工作区页内嵌对话，不显示全局悬浮助手 */
const isAiWorkspaceRoute = computed(() => route.path.startsWith('/dashboard'))
</script>

<style scoped>
.app-container {
  height: 100vh;
  display: flex;
  flex-direction: column;
}

.app-body {
  flex: 1;
  overflow: hidden;
}
</style>
