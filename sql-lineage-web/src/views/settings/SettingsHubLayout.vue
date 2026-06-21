<template>
  <div class="page-container ali-hub">
    <div class="page-shell__breadcrumb">
      <AppBreadcrumb />
    </div>
    <div class="ali-hub__main">
      <nav class="ali-hub__nav" aria-label="设置中心导航">
        <div class="ali-hub__nav-group">
          <div class="ali-hub__nav-group-title">个人偏好</div>
          <router-link
            v-for="item in HUB_PERSONAL_NAV"
            :key="item.path"
            :to="item.path"
            class="ali-hub__nav-item"
            :class="{ 'is-active': isActive(item.path) }"
          >
            {{ item.title }}
          </router-link>
        </div>
        <div v-if="visibleAdminNav.length" class="ali-hub__nav-group">
          <div class="ali-hub__nav-group-title">系统管理</div>
          <router-link
            v-for="item in visibleAdminNav"
            :key="item.path"
            :to="item.path"
            class="ali-hub__nav-item"
            :class="{ 'is-active': isActive(item.path) }"
          >
            {{ item.title }}
          </router-link>
        </div>
      </nav>
      <div class="ali-hub__content">
        <div class="ali-hub__content-inner">
          <router-view />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppBreadcrumb from '../../components/layout/AppBreadcrumb.vue'
import { useAuthStore } from '../../stores/auth'
import { HUB_PERSONAL_NAV, HUB_ADMIN_NAV } from '../../shared/settingsHubNav'

const route = useRoute()
const auth = useAuthStore()

/** 按权限过滤系统管理子导航 */
const visibleAdminNav = computed(() => {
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

/**
 * 高亮当前子页（含文档 hidden 路由）
 *
 * @param path 子导航 path
 */
function isActive(path: string): boolean {
  if (route.path === path || route.path.startsWith(`${path}/`)) {
    return true
  }
  if (path === '/settings/appearance' && route.path.startsWith('/settings/confidence-doc')) {
    return true
  }
  if (path === '/settings/mcp' && route.path.startsWith('/settings/mcp-doc')) {
    return true
  }
  return false
}
</script>