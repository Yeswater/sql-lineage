<template>
  <el-sub-menu v-if="menu.children?.length" :index="submenuIndex">
    <template #title>
      <el-icon v-if="iconComponent"><component :is="iconComponent" /></el-icon>
      <span>{{ menu.meta?.title || menu.path }}</span>
    </template>
    <SidebarMenuItem
      v-for="child in menu.children"
      :key="child.id ?? child.path"
      :menu="child"
      :base-path="routeBasePath"
    />
  </el-sub-menu>
  <el-menu-item v-else :index="routePath">
    <el-icon v-if="iconComponent"><component :is="iconComponent" /></el-icon>
    <template #title>{{ menu.meta?.title || menu.path }}</template>
  </el-menu-item>
</template>

<script setup>
import { computed } from 'vue'
import * as Icons from '@element-plus/icons-vue'

/** 递归菜单项：须声明 name，模板内可自引用 */
defineOptions({ name: 'SidebarMenuItem' })

const props = defineProps({
  menu: { type: Object, required: true },
  basePath: { type: String, default: '' }
})

/** 传给子级的路由前缀（与 el-menu router 的 index 无关） */
const routeBasePath = computed(() => resolveRouteBase(props.menu.path, props.basePath))

/** 子菜单折叠用唯一 index（避免多个空 path 目录均为 `/`） */
const submenuIndex = computed(() => {
  if (props.menu.id != null) {
    return `submenu-${props.menu.id}`
  }
  const base = routeBasePath.value
  return base || `submenu-${props.menu.meta?.title || 'group'}`
})

/** 叶子菜单路由路径 */
const routePath = computed(() => resolveRoutePath(props.menu.path, props.basePath))

/**
 * 目录节点路由前缀
 *
 * @param path 菜单 path
 * @param base 父级路由前缀
 */
function resolveRouteBase(path, base) {
  const segment = (path || '').trim()
  if (!segment) {
    return base
  }
  if (segment.startsWith('/')) {
    return segment.replace(/\/+$/, '') || '/'
  }
  const baseNorm = base.endsWith('/') ? base.slice(0, -1) : base
  if (!baseNorm) {
    return `/${segment}`
  }
  return `${baseNorm}/${segment}`.replace(/\/+/g, '/')
}

/**
 * 叶子菜单路由（与 Vue Router 注册路径对齐）
 *
 * @param path 菜单 path
 * @param base 父级路由前缀
 */
function resolveRoutePath(path, base) {
  const segment = (path || '').trim()
  if (!segment || segment === '/') {
    return base ? resolveRouteBase(path, base) : '/dashboard'
  }
  if (segment.startsWith('/')) {
    return segment
  }
  const baseNorm = base.endsWith('/') ? base.slice(0, -1) : base
  if (!baseNorm) {
    return `/${segment}`
  }
  return `${baseNorm}/${segment}`.replace(/\/+/g, '/')
}

const iconComponent = computed(() => {
  const name = props.menu.meta?.icon
  if (!name) return null
  return Icons[name] || Icons.Menu
})
</script>
