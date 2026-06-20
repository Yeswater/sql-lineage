<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <strong>MCP Server 接入文档</strong>
          <el-button @click="$router.push('/settings')">返回设置</el-button>
        </div>
      </template>
      <div v-loading="loading">
        <MarkdownViewer v-if="content" :content="content" />
        <el-empty v-else-if="!loading" description="文档加载失败" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getMcpIntegrationDoc } from '../api/systemConfig'
import MarkdownViewer from '../components/common/MarkdownViewer.vue'

const loading = ref(true)
const content = ref('')

onMounted(async () => {
  try {
    content.value = await getMcpIntegrationDoc()
  } catch {
    content.value = ''
  } finally {
    loading.value = false
  }
})
</script>
