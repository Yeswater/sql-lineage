<template>
  <AliFormPanel
    title="MCP 配置"
    description="管理 AI 分析链路可调用的 MCP 工具开关与运行状态。"
  >
    <McpSettings />
    <div class="mcp-doc-link">
      <el-button type="primary" link @click="$router.push('/settings/mcp-doc')">
        查看 MCP Server 接入文档
      </el-button>
    </div>
  </AliFormPanel>
</template>

<script setup>
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import McpSettings from '../../components/McpSettings.vue'
</script>

<style scoped>
@import './settings-shared.css';

.mcp-doc-link {
  margin-top: 12px;
}
</style>
