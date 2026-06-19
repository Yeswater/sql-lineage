<template>
  <el-container style="height: 100vh">
    <!-- 顶部导航栏 -->
    <el-header style="background: #1a1a2e; color: #fff; display: flex; align-items: center; padding: 0 20px;">
      <el-icon :size="24" style="margin-right: 10px"><DataAnalysis /></el-icon>
      <span style="font-size: 18px; font-weight: 600">SQL 血缘分析平台</span>

      <!-- 导航菜单 -->
      <el-menu
        :default-active="currentRoute"
        mode="horizontal"
        :ellipsis="false"
        style="margin-left: 32px; flex: 1; background: transparent; border-bottom: none;"
        @select="handleMenuSelect"
      >
        <el-menu-item index="/">
          <el-icon><DataAnalysis /></el-icon>
          工作台
        </el-menu-item>
        <el-menu-item index="/analyses">
          <el-icon><List /></el-icon>
          分析列表
        </el-menu-item>
        <el-menu-item index="/datasources">
          <el-icon><Connection /></el-icon>
          数据源
        </el-menu-item>
        <el-menu-item index="/impact">
          <el-icon><Sort /></el-icon>
          影响分析
        </el-menu-item>
        <el-menu-item index="/trace">
          <el-icon><Back /></el-icon>
          溯源分析
        </el-menu-item>
        <el-menu-item index="/import">
          <el-icon><Upload /></el-icon>
          批量导入
        </el-menu-item>
        <el-menu-item index="/errors">
          <el-icon><WarningFilled /></el-icon>
          错误任务
        </el-menu-item>
        <el-menu-item index="/thread-pools">
          <el-icon><Monitor /></el-icon>
          线程池
        </el-menu-item>
        <el-menu-item index="/flow-tracking">
          <el-icon><TrendCharts /></el-icon>
          流程跟踪
        </el-menu-item>
        <el-menu-item index="/realtime-lineage">
          <el-icon><Connection /></el-icon>
          实时血缘
        </el-menu-item>
        <el-menu-item index="/review">
          <el-icon><Edit /></el-icon>
          血缘审核
        </el-menu-item>
        <el-menu-item index="/settings">
          <el-icon><Setting /></el-icon>
          设置
        </el-menu-item>
      </el-menu>

      <el-tag type="success" effect="dark" size="small">PostgreSQL</el-tag>
    </el-header>

    <el-container>
      <router-view />
    </el-container>

    <!-- 全局 AI 聊天悬浮框 -->
    <AIChatWidget :analysis-id="currentAnalysisId" />
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { DataAnalysis, List, WarningFilled, Monitor, TrendCharts, Setting, Connection, Sort, Top, UploadFilled, Edit } from '@element-plus/icons-vue'
import AIChatWidget from './components/AIChatWidget.vue'

const route = useRoute()
const router = useRouter()

// 当前路由路径（高亮导航）
const currentRoute = computed(() => route.path)

// 从路由参数获取当前分析 ID（传递给聊天组件做上下文）
const currentAnalysisId = computed(() => {
  if (route.name === 'LineageDetail' && route.params.id) {
    return Number(route.params.id)
  }
  return null
})

/**
 * 导航菜单选中处理
 */
function handleMenuSelect(index) {
  router.push(index)
}
</script>

<style>
body {
  margin: 0;
  font-family: 'Helvetica Neue', Arial, sans-serif;
}

.el-header {
  border-bottom: 1px solid #16213e;
}

/* 顶部导航菜单样式覆盖 */
.el-header .el-menu--horizontal {
  border-bottom: none !important;
}

.el-header .el-menu--horizontal .el-menu-item {
  color: rgba(255, 255, 255, 0.75) !important;
  border-bottom: none !important;
  background: transparent !important;
  font-size: 13px;
}

.el-header .el-menu--horizontal .el-menu-item.is-active {
  color: #fff !important;
  border-bottom: 2px solid #409eff !important;
  background: rgba(255, 255, 255, 0.08) !important;
}

.el-header .el-menu--horizontal .el-menu-item:hover {
  color: #fff !important;
  background: rgba(255, 255, 255, 0.05) !important;
}
</style>
