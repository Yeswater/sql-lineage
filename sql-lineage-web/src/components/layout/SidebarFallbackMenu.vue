<template>
  <el-sub-menu index="submenu-1">
    <template #title>
      <el-icon><DataAnalysis /></el-icon>
      <span>血缘工作台</span>
    </template>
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
  </el-sub-menu>

  <el-sub-menu index="submenu-20">
    <template #title>
      <el-icon><Tools /></el-icon>
      <span>运维中心</span>
    </template>
    <el-menu-item index="/ops/error-logs">
      <el-icon><Warning /></el-icon>
      <template #title>错误日志</template>
    </el-menu-item>
    <el-menu-item index="/ops/monitoring">
      <el-icon><DataLine /></el-icon>
      <template #title>监控大盘</template>
    </el-menu-item>
  </el-sub-menu>

  <el-sub-menu index="submenu-221">
    <template #title>
      <el-icon><User /></el-icon>
      <span>个人偏好</span>
    </template>
    <el-menu-item
      v-for="item in personalNav"
      :key="item.path"
      :index="item.path"
    >
      <template #title>{{ item.title }}</template>
    </el-menu-item>
  </el-sub-menu>

  <el-sub-menu index="submenu-242">
    <template #title>
      <el-icon><MagicStick /></el-icon>
      <span>AI 平台</span>
    </template>
    <el-menu-item
      v-for="item in aiPlatformNav"
      :key="item.path"
      :index="item.path"
    >
      <template #title>{{ item.title }}</template>
    </el-menu-item>
  </el-sub-menu>

  <el-sub-menu v-if="adminNav.length" index="submenu-30">
    <template #title>
      <el-icon><Tools /></el-icon>
      <span>系统管理</span>
    </template>
    <el-menu-item
      v-for="item in adminNav"
      :key="item.path"
      :index="item.path"
    >
      <template #title>{{ item.title }}</template>
    </el-menu-item>
  </el-sub-menu>
</template>

<script setup>
import {
  DataAnalysis,
  List,
  Share,
  Monitor,
  Tools,
  Operation,
  Warning,
  DataLine,
  User,
  MagicStick
} from '@element-plus/icons-vue'
import { computed } from 'vue'
import { useAuthStore } from '../../stores/auth'
import { HUB_PERSONAL_NAV, HUB_ADMIN_NAV, HUB_AI_PLATFORM_NAV } from '../../shared/settingsHubNav'

defineProps({
  collapsed: { type: Boolean, default: false }
})

const auth = useAuthStore()
const personalNav = HUB_PERSONAL_NAV
const aiPlatformNav = HUB_AI_PLATFORM_NAV
const adminNav = computed(() => {
  return HUB_ADMIN_NAV.filter((item) => {
    if (auth.isAdmin) {
      return true
    }
    if (!item.perm) {
      return true
    }
    return auth.permissions.includes(item.perm)
  })
})
</script>
