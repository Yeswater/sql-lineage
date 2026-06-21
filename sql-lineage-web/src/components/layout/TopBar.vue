<template>
  <div class="topbar">
    <!-- 左区：折叠按钮 + Logo + 平台名称 -->
    <div class="topbar-left">
      <el-button
        class="collapse-btn shell-icon-btn"
        :icon="Fold"
        text
        @click="handleToggleSidebar"
      />
      <el-icon :size="22" class="logo-icon"><DataAnalysis /></el-icon>
      <span class="platform-name">SQL 血缘分析平台</span>
    </div>

    <!-- 中区：全局搜索 -->
    <div class="topbar-center">
      <div class="search-placeholder" @click="searchVisible = true">
        <el-icon class="shell-icon"><Search /></el-icon>
        <span class="search-text">搜索表名、SQL...</span>
        <el-tag size="small" effect="plain" class="search-shortcut">Ctrl+K</el-tag>
      </div>
    </div>

    <!-- 右区：主题切换 + 通知铃铛 -->
    <div class="topbar-right">
      <el-tooltip :content="isDark ? '切换亮色' : '切换暗色'" placement="bottom">
        <el-button
          :icon="isDark ? Sunny : Moon"
          text
          class="theme-btn shell-icon-btn"
          @click="toggleTheme"
        />
      </el-tooltip>
      <NotificationBell />
      <UserMenu />
    </div>

    <!-- 全局搜索弹窗 -->
    <GlobalSearch v-model:visible="searchVisible" />
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { Fold, DataAnalysis, Search, Sunny, Moon } from '@element-plus/icons-vue'
import { useTheme } from '../../composables/useTheme'
import NotificationBell from './NotificationBell.vue'
import UserMenu from './UserMenu.vue'
import GlobalSearch from '../search/GlobalSearch.vue'

const emit = defineEmits(['toggle-sidebar'])
const { isDark, toggleTheme } = useTheme()

const searchVisible = ref(false)

function handleToggleSidebar() {
  emit('toggle-sidebar')
}

function handleKeydown(e) {
  if ((e.ctrlKey || e.metaKey) && e.key === 'k') {
    e.preventDefault()
    searchVisible.value = !searchVisible.value
  }
  if (e.key === 'Escape' && searchVisible.value) {
    searchVisible.value = false
  }
}

onMounted(() => {
  document.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped>
.topbar {
  display: flex;
  align-items: center;
  height: var(--topbar-height, 56px);
  padding: 0 16px;
  background: var(--color-bg-topbar);
  color: var(--color-shell-text);
  border-bottom: 1px solid var(--color-shell-border);
  flex-shrink: 0;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.shell-icon-btn {
  color: var(--color-shell-icon) !important;
  font-size: 18px;
}

.shell-icon-btn:hover {
  color: var(--color-shell-icon-hover) !important;
  background: var(--color-bg-hover) !important;
}

.shell-icon {
  color: var(--color-shell-icon);
}

.logo-icon {
  color: var(--color-accent, #409eff);
}

.platform-name {
  font-size: 16px;
  font-weight: 600;
  white-space: nowrap;
  color: var(--color-shell-text);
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
  height: var(--control-height, 32px);
  padding: 0 12px;
  background: var(--color-bg-secondary);
  border-radius: 6px;
  color: var(--color-shell-text-muted);
  cursor: pointer;
  min-width: 200px;
}

.search-placeholder:hover {
  background: var(--color-bg-hover);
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
  border-color: var(--color-shell-border);
  color: var(--color-shell-text-muted);
  background: transparent;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}
</style>
