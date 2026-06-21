<template>
  <div>
    <AiPlatformDocSection :doc="AI_PLATFORM_MCP_DOC" />
    <McpSettings />
    <div class="mcp-doc-link">
      <el-button type="primary" link @click="$router.push('/settings/mcp-doc')">
        查看 MCP Server 接入文档
      </el-button>
    </div>
  </div>
</template>

<script setup>
import McpSettings from '../../../components/McpSettings.vue'
import AiPlatformDocSection from '../../../components/settings/AiPlatformDocSection.vue'
import { AI_PLATFORM_MCP_DOC } from '../../../shared/aiPlatformDocs'
</script>

<style scoped>
.mcp-doc-link {
  margin-top: 12px;
}
</style>
