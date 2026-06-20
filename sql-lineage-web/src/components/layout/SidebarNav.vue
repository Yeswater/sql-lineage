<template>
  <div class="sidebar-container" :class="{ collapsed }">
    <el-menu
      :default-active="currentRoute"
      router
      :collapse="collapsed"
      :collapse-transition="false"
      class="sidebar-menu"
    >
      <!-- 核心业务分组 -->
      <div class="menu-group">
        <div v-if="!collapsed" class="menu-group-title">核心业务</div>
        <el-menu-item index="/">
          <el-icon><DataAnalysis /></el-icon>
          <template #title>工作台</template>
        </el-menu-item>
        <el-menu-item index="/lineage">
          <el-icon><List /></el-icon>
          <template #title>血缘分析</template>
        </el-menu-item>
        <el-menu-item index="/data-browser">
          <el-icon><Share /></el-icon>
          <template #title>血缘浏览</template>
        </el-menu-item>
        <el-menu-item index="/datasources">
          <el-icon><Connection /></el-icon>
          <template #title>数据源</template>
        </el-menu-item>
        <el-menu-item index="/import">
          <el-icon><Upload /></el-icon>
          <template #title>批量导入</template>
        </el-menu-item>
        <el-menu-item index="/flow-tracking">
          <el-icon><Operation /></el-icon>
          <template #title>流程跟踪</template>
        </el-menu-item>
      </div>

      <el-divider class="menu-divider" />

      <!-- 智能分析分组 -->
      <div class="menu-group">
        <div v-if="!collapsed" class="menu-group-title">智能分析</div>
        <el-menu-item index="/realtime">
          <el-icon><Monitor /></el-icon>
          <template #title>实时血缘</template>
        </el-menu-item>
        <el-menu-item index="/review">
          <el-icon><Edit /></el-icon>
          <template #title>血缘审核</template>
        </el-menu-item>
      </div>

      <el-divider class="menu-divider" />

      <!-- 系统分组 -->
      <div class="menu-group">
        <div v-if="!collapsed" class="menu-group-title">系统</div>
        <el-menu-item index="/ops">
          <el-icon><Tools /></el-icon>
          <template #title>运维中心</template>
        </el-menu-item>
        <el-menu-item index="/settings">
          <el-icon><Setting /></el-icon>
          <template #title>设置</template>
        </el-menu-item>
      </div>
    </el-menu>

    <!-- 底部版本号 -->
    <div class="sidebar-footer">
      <span class="version-text">v3.5.0</span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { DataAnalysis, List, Share, Connection, Upload, Monitor, Edit, Tools, Setting, Operation } from '@element-plus/icons-vue'

defineProps({
  collapsed: {
    type: Boolean,
    default: false
  }
})

const route = useRoute()

// 当前路由路径（高亮导航）
const currentRoute = computed(() => route.path)
</script>

<style scoped>
.sidebar-container {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: var(--color-bg-sidebar);
  border-right: 1px solid var(--color-shell-border, rgba(255, 255, 255, 0.08));
  transition: width 0.3s ease;
  overflow: hidden;
  width: var(--sidebar-width, 220px);
}

.sidebar-container.collapsed {
  width: var(--sidebar-width-collapsed, 64px);
}

.sidebar-menu {
  flex: 1;
  border-right: none;
  overflow-y: auto;
  overflow-x: hidden;
  background: transparent;
}

.sidebar-menu:not(.el-menu--collapse) {
  width: 220px;
}

/* 侧栏菜单文字颜色 */
.sidebar-menu .el-menu-item {
  color: var(--color-shell-text-muted-on-deep);
}

.sidebar-menu .el-menu-item:hover {
  color: var(--color-shell-text-on-deep);
  background: rgba(255, 255, 255, 0.08);
}

.sidebar-menu .el-menu-item.is-active {
  color: #409eff;
  background: rgba(64, 158, 255, 0.1);
}

.menu-group {
  padding: 4px 0;
}

.menu-group-title {
  padding: 8px 16px 4px;
  font-size: 11px;
  font-weight: 600;
  color: var(--color-shell-text-muted-on-deep);
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.menu-divider {
  margin: 4px 12px;
  border-color: rgba(255, 255, 255, 0.06);
}

/* el-menu-item 在折叠时不显示 Tooltip（防止与自定义 Tooltip 冲突） */
.sidebar-menu.el-menu--collapse .el-menu-item {
  padding: 0 12px;
}

/* 折叠状态下 el-menu-item 文字显示为图标 */
.sidebar-menu.el-menu--collapse .el-menu-item .el-icon {
  color: var(--color-shell-text-muted-on-deep);
}

.sidebar-footer {
  padding: 8px 0;
  text-align: center;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  flex-shrink: 0;
}

.version-text {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.3);
}
</style>
