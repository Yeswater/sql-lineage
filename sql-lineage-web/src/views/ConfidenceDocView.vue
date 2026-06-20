<template>
  <PageShell layout="default" :show-breadcrumb="false">
    <template #header>
      <h2 class="doc-title">置信度与解析来源说明</h2>
    </template>
    <div v-loading="loading" class="doc-body">
      <MarkdownViewer v-if="content" :content="content" />
      <el-empty v-else-if="!loading" description="文档加载失败" />
    </div>
  </PageShell>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getConfidenceScoringDoc } from '../api/systemConfig'
import MarkdownViewer from '../components/common/MarkdownViewer.vue'
import PageShell from '../components/layout/PageShell.vue'

const loading = ref(true)
const content = ref('')

onMounted(async () => {
  try {
    content.value = await getConfidenceScoringDoc()
  } catch {
    content.value = ''
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.doc-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.doc-body {
  min-height: 200px;
}
</style>
