<template>
  <el-sub-menu v-if="menu.children?.length" :index="menuIndex">
    <template #title>
      <el-icon v-if="iconComponent"><component :is="iconComponent" /></el-icon>
      <span>{{ menu.meta?.title || menu.path }}</span>
    </template>
    <SidebarMenuItem
      v-for="child in menu.children"
      :key="child.id ?? child.path"
      :menu="child"
      :base-path="menuIndex"
    />
  </el-sub-menu>
  <el-menu-item v-else :index="menuIndex">
    <el-icon v-if="iconComponent"><component :is="iconComponent" /></el-icon>
    <template #title>{{ menu.meta?.title || menu.path }}</template>
  </el-menu-item>
</template>

<script setup>
import { computed } from 'vue'
import * as Icons from '@element-plus/icons-vue'

const props = defineProps({
  menu: { type: Object, required: true },
  basePath: { type: String, default: '' }
})

const menuIndex = computed(() => resolveMenuPath(props.menu.path, props.basePath))

function resolveMenuPath(path, base) {
  if (!path) return base || '/'
  if (path.startsWith('/')) return path
  const baseNorm = base.endsWith('/') ? base.slice(0, -1) : base
  return `${baseNorm}/${path}`.replace(/\/+/g, '/')
}

const iconComponent = computed(() => {
  const name = props.menu.meta?.icon
  if (!name) return null
  return Icons[name] || Icons.Menu
})
</script>

<script>
import SidebarMenuItem from './SidebarMenuItem.vue'
export default {
  name: 'SidebarMenuItem',
  components: { SidebarMenuItem }
}
</script>
