<template>
  <div class="topbar">
    <!-- 左区：折叠按钮 + Logo + 平台名称 -->
    <div class="topbar-left">
      <el-button
        class="collapse-btn"
        :icon="Fold"
        text
        @click="handleToggleSidebar"
      />
      <el-icon :size="22" class="logo-icon"><DataAnalysis /></el-icon>
      <span class="platform-name">SQL 血缘分析平台</span>
    </div>

    <!-- 中区：全局搜索占位 -->
    <div class="topbar-center">
      <div class="search-placeholder">
        <el-icon><Search /></el-icon>
        <span class="search-text">搜索表名、SQL...</span>
        <el-tag size="small" effect="plain" class="search-shortcut">Ctrl+K</el-tag>
      </div>
    </div>

    <!-- 右区：通知铃铛占位 -->
    <div class="topbar-right">
      <el-button :icon="Bell" text class="notification-btn" />
    </div>
  </div>
</template>

<script setup>
import { Fold, DataAnalysis, Search, Bell } from '@element-plus/icons-vue'

const emit = defineEmits(['toggle-sidebar'])

function handleToggleSidebar() {
  emit('toggle-sidebar')
}
</script>

<style scoped>
.topbar {
  display: flex;
  align-items: center;
  height: 48px;
  padding: 0 12px;
  background: #1a1a2e;
  color: #fff;
  border-bottom: 1px solid #16213e;
  flex-shrink: 0;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.collapse-btn {
  color: rgba(255, 255, 255, 0.75);
  font-size: 18px;
}

.collapse-btn:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.08);
}

.logo-icon {
  color: #409eff;
}

.platform-name {
  font-size: 16px;
  font-weight: 600;
  white-space: nowrap;
}

.topbar-center {
  flex: 1;
  display: flex;
  justify-content: center;
  padding: 0 24px;
}

.search-placeholder {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  background: rgba(255, 255, 255, 0.1);
  border-radius: 6px;
  color: rgba(255, 255, 255, 0.5);
  cursor: pointer;
  min-width: 200px;
}

.search-placeholder:hover {
  background: rgba(255, 255, 255, 0.15);
}

.search-text {
  font-size: 13px;
}

.search-shortcut {
  margin-left: auto;
  font-size: 10px;
  padding: 0 4px;
  height: 18px;
  line-height: 18px;
  border-color: rgba(255, 255, 255, 0.2);
  color: rgba(255, 255, 255, 0.4);
  background: transparent;
}

.topbar-right {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}

.notification-btn {
  color: rgba(255, 255, 255, 0.75);
  font-size: 18px;
}

.notification-btn:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.08);
}

/* 全局 AI 聊天悬浮框在其他地方引入 */
</style>
