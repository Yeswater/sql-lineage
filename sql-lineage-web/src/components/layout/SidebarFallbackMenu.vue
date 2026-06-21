<template>
  <div class="menu-group">
    <div v-if="!collapsed" class="menu-group-title">血缘工作台</div>
    <el-menu-item index="/dashboard">
      <el-icon><DataAnalysis /></el-icon>
      <template #title>AI 工作区</template>
    </el-menu-item>
    <el-menu-item index="/lineage">
      <el-icon><List /></el-icon>
      <template #title>血缘分析</template>
    </el-menu-item>
    <el-menu-item index="/data-browser">
      <el-icon><Share /></el-icon>
      <template #title>血缘图谱</template>
    </el-menu-item>
    <el-menu-item index="/flow-tracking">
      <el-icon><Operation /></el-icon>
      <template #title>流程跟踪</template>
    </el-menu-item>
    <el-menu-item index="/realtime">
      <el-icon><Monitor /></el-icon>
      <template #title>实时血缘</template>
    </el-menu-item>
  </div>

  <el-divider class="menu-divider" />

  <div class="menu-group">
    <div v-if="!collapsed" class="menu-group-title">运维观测</div>
    <el-menu-item index="/ops">
      <el-icon><Tools /></el-icon>
      <template #title>运维中心</template>
    </el-menu-item>
  </div>

  <el-divider class="menu-divider" />

  <div class="menu-group">
    <div v-if="!collapsed" class="menu-group-title">设置中心</div>
    <el-menu-item index="/settings">
      <el-icon><Setting /></el-icon>
      <template #title>设置中心</template>
    </el-menu-item>
  </div>
</template>

<script setup>
import { DataAnalysis, List, Share, Monitor, Tools, Setting, Operation } from '@element-plus/icons-vue'

defineProps({
  collapsed: { type: Boolean, default: false }
})
</script>

<style scoped>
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
</style>
