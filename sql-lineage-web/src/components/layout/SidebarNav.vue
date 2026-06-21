<template>
  <div class="sidebar-container" :class="{ collapsed }">
    <el-menu
      :key="sidebarMenuKey"
      :default-active="currentRoute"
      :default-openeds="defaultOpeneds"
      router
      :collapse="collapsed"
      :collapse-transition="false"
      class="sidebar-menu"
    >
      <template v-if="menus.length">
        <SidebarMenuItem
          v-for="menu in menus"
          :key="menu.id ?? menu.path"
          :menu="menu"
        />
      </template>
      <template v-else>
        <SidebarFallbackMenu :collapsed="collapsed" />
      </template>
    </el-menu>

    <div class="sidebar-footer">
      <span class="version-text">v3.5.0</span>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute } from 'vue-router'
import { useAuthStore } from '../../stores/auth'
import SidebarMenuItem from './SidebarMenuItem.vue'
import SidebarFallbackMenu from './SidebarFallbackMenu.vue'
import { collectDefaultOpeneds, FALLBACK_DEFAULT_OPENEDS } from '../../utils/permission'

defineProps({
  collapsed: {
    type: Boolean,
    default: false
  }
})

const route = useRoute()
const auth = useAuthStore()
const { dynamicMenus, sidebarMenuKey } = storeToRefs(auth)

const menus = computed(() => dynamicMenus.value)
const currentRoute = computed(() => route.path)
const defaultOpeneds = computed(() =>
  menus.value.length ? collectDefaultOpeneds(menus.value) : FALLBACK_DEFAULT_OPENEDS
)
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

.sidebar-menu :deep(.el-menu-item),
.sidebar-menu :deep(.el-sub-menu__title) {
  color: var(--color-shell-text-muted-on-deep);
}

.sidebar-menu :deep(.el-menu-item:hover),
.sidebar-menu :deep(.el-sub-menu__title:hover) {
  color: var(--color-shell-text-on-deep);
  background: rgba(255, 255, 255, 0.08);
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  color: #409eff;
  background: rgba(64, 158, 255, 0.1);
}

.sidebar-menu :deep(.el-menu--inline) {
  background: transparent;
}

.sidebar-menu :deep(.el-sub-menu .el-menu) {
  background: transparent;
}

.sidebar-menu :deep(.el-menu--inline .el-menu-item) {
  background: transparent;
  min-width: auto;
}

.sidebar-menu :deep(.el-menu--inline .el-menu-item.is-active) {
  background: rgba(64, 158, 255, 0.12);
}

.sidebar-menu :deep(.el-sub-menu__title) {
  color: var(--color-shell-text-muted-on-deep);
}

.sidebar-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title),
.sidebar-menu :deep(.el-sub-menu.is-opened > .el-sub-menu__title) {
  color: var(--color-shell-text-on-deep);
}

.sidebar-menu.el-menu--collapse :deep(.el-menu-item) {
  padding: 0 12px;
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
