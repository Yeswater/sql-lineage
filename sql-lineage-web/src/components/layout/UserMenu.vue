<template>
  <el-dropdown trigger="click" placement="bottom-end" @command="handleCommand">
    <button type="button" class="user-trigger" aria-label="用户菜单">
      <el-avatar :size="28" :src="avatarUrl" class="user-avatar">
        <el-icon :size="16"><UserFilled /></el-icon>
      </el-avatar>
      <span class="user-name">{{ displayName }}</span>
      <el-icon class="user-chevron"><ArrowDown /></el-icon>
    </button>
    <template #dropdown>
      <el-dropdown-menu>
        <div class="user-panel-header">
          <div class="user-panel-name">{{ displayName }}</div>
          <div class="user-panel-account">{{ userInfo?.username }}</div>
          <div v-if="roleLabels" class="user-panel-roles">{{ roleLabels }}</div>
        </div>
        <el-dropdown-item command="settings">
          <el-icon><Setting /></el-icon>
          系统设置
        </el-dropdown-item>
        <el-dropdown-item divided command="logout">
          <el-icon><SwitchButton /></el-icon>
          退出登录
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { UserFilled, ArrowDown, Setting, SwitchButton } from '@element-plus/icons-vue'
import { useAuthStore } from '../../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const userInfo = computed(() => auth.userInfo)

/** 展示名：优先昵称，否则用户名 */
const displayName = computed(() => {
  const info = userInfo.value
  if (!info) return '用户'
  return info.nickName?.trim() || info.username || '用户'
})

const avatarUrl = computed(() => userInfo.value?.avatar || '')

/** 角色展示文案 */
const roleLabels = computed(() => {
  const roles = userInfo.value?.roles
  if (!roles?.length) return ''
  return roles.join(' · ')
})

onMounted(async () => {
  if (auth.token && !auth.userInfo) {
    try {
      await auth.fetchInfo()
    } catch {
      /* 由路由守卫或请求拦截器处理 */
    }
  }
})

async function handleCommand(command: string) {
  if (command === 'settings') {
    router.push('/settings')
    return
  }
  if (command === 'logout') {
    try {
      await ElMessageBox.confirm('确认退出当前账号？', '退出登录', {
        type: 'warning',
        confirmButtonText: '退出',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }
    auth.logout()
    auth.resetRoutes()
    router.replace('/login')
  }
}
</script>

<style scoped>
.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 8px 4px 4px;
  margin-left: 4px;
  border: none;
  border-radius: 6px;
  background: transparent;
  cursor: pointer;
  color: var(--color-shell-text);
  max-width: 180px;
}

.user-trigger:hover {
  background: var(--color-bg-hover);
}

.user-avatar {
  flex-shrink: 0;
  background: var(--color-accent-light-9, #ecf5ff);
  color: var(--color-accent, #409eff);
}

.user-name {
  font-size: 13px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-chevron {
  font-size: 12px;
  color: var(--color-shell-text-muted);
  flex-shrink: 0;
}

.user-panel-header {
  padding: 12px 16px 8px;
  min-width: 200px;
  border-bottom: 1px solid var(--color-border-light, #ebeef5);
  margin-bottom: 4px;
}

.user-panel-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--color-text-primary, #303133);
}

.user-panel-account {
  font-size: 12px;
  color: var(--color-text-secondary, #606266);
  margin-top: 2px;
}

.user-panel-roles {
  font-size: 11px;
  color: var(--color-text-muted, #909399);
  margin-top: 6px;
}

:deep(.el-dropdown-menu__item) {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
