<template>
  <div class="settings-section">
    <h3 class="settings-section__title">MCP 配置</h3>
    <McpSettings />
    <div class="mcp-doc-link">
      <el-button type="primary" link @click="$router.push('/settings/mcp-doc')">
        查看 MCP Server 接入文档
      </el-button>
    </div>
  </div>
</template>

<script setup>
import McpSettings from '../../components/McpSettings.vue'
</script>

<style scoped>
@import './settings-shared.css';

.mcp-doc-link {
  margin-top: 12px;
}
</style>
