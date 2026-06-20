<template>
  <div class="page-container settings-layout">
    <div class="page-shell__breadcrumb">
      <AppBreadcrumb />
    </div>
    <div class="settings-layout__main">
      <nav class="settings-layout__nav">
        <el-menu
          :default-active="activeMenu"
          router
          class="settings-layout__menu"
        >
          <el-menu-item index="/settings/appearance">外观设置</el-menu-item>
          <el-menu-item index="/settings/parser">解析引擎</el-menu-item>
          <el-menu-item index="/settings/ai">AI 模型</el-menu-item>
          <el-menu-item index="/settings/mcp">MCP 配置</el-menu-item>
        </el-menu>
      </nav>
      <div class="settings-layout__content">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AppBreadcrumb from '../../components/layout/AppBreadcrumb.vue'

const route = useRoute()

/** 文档页仍高亮 MCP 配置菜单 */
const activeMenu = computed(() => {
  if (route.path.startsWith('/settings/mcp')) return '/settings/mcp'
  if (route.path.startsWith('/settings/confidence-doc')) return '/settings/appearance'
  return route.path
})
</script>
