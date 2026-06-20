<template>
  <el-container class="app-container">
    <!-- 顶栏 -->
    <TopBar @toggle-sidebar="sidebarCollapsed = !sidebarCollapsed" />

    <!-- 中间区域：侧栏 + 内容区 -->
    <el-container class="app-body">
      <!-- 侧栏 -->
      <SidebarNav :collapsed="sidebarCollapsed" />

      <!-- 内容区 -->
      <el-main class="layout-main">
        <div class="layout-main-inner">
          <router-view />
        </div>
      </el-main>
    </el-container>

    <!-- 底部状态栏 -->
    <StatusBar />

    <!-- 全局 AI 聊天悬浮框 -->
    <AIChatWidget :analysis-id="currentAnalysisId" />
  </el-container>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import TopBar from './components/layout/TopBar.vue'
import SidebarNav from './components/layout/SidebarNav.vue'
import StatusBar from './components/layout/StatusBar.vue'
import AIChatWidget from './components/AIChatWidget.vue'
import { useAnalysisStore } from './stores/analysisStore'

const route = useRoute()
const analysisStore = useAnalysisStore()

onMounted(() => {
  analysisStore.loadSystemConfig()
})

// 侧栏折叠状态（从 localStorage 恢复，默认展开）
const sidebarCollapsed = ref(localStorage.getItem('sidebarCollapsed') === 'true')

// 持久化折叠状态
watch(sidebarCollapsed, (val) => {
  localStorage.setItem('sidebarCollapsed', val)
})

// 从路由参数获取当前分析 ID（传递给聊天组件做上下文）
const currentAnalysisId = computed(() => {
  if (route.name === 'LineageDetail' && route.params.id) {
    return Number(route.params.id)
  }
  return null
})
</script>

<style>
@import './styles/layout.css';
@import './styles/variables.css';

body {
  margin: 0;
  font-family: 'Helvetica Neue', Arial, sans-serif;
  background: var(--color-bg-primary, #ffffff);
  color: var(--color-text-primary, #303133);
}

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
