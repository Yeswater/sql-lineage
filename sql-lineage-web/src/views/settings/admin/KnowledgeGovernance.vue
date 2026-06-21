<template>
  <div :class="{ 'knowledge-gov': !embedded, 'knowledge-gov--embedded': embedded }">
    <AliFormPanel
      :title="embedded ? '' : 'RAG 知识治理'"
      :description="embedded ? '' : '管理 Chat / 分析引用的知识片段，支持召回测试'"
    >
      <div class="knowledge-gov__toolbar">
        <el-button type="primary" @click="openEditor()">新增片段</el-button>
        <el-input v-model="testQuery" placeholder="召回测试 query" style="width: 240px" clearable />
        <el-button :loading="testing" @click="runRetrieveTest">召回测试</el-button>
      </div>

      <el-table v-loading="loading" :data="chunks" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="#" width="60" />
        <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
        <el-table-column prop="scope" label="范围" width="100" />
        <el-table-column prop="tags" label="标签" min-width="120" show-overflow-tooltip />
        <el-table-column prop="updatedAt" label="更新时间" width="160" />
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button text size="small" @click="openEditor(row)">编辑</el-button>
            <el-button text size="small" type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="testHits.length" class="knowledge-gov__hits">
        <h4>召回结果（{{ testHits.length }}）</h4>
        <el-table :data="testHits" stripe size="small" style="width: 100%">
          <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
          <el-table-column prop="content" label="内容摘要" min-width="240" show-overflow-tooltip />
        </el-table>
      </div>
    </AliFormPanel>

    <el-dialog v-model="editorVisible" :title="editing?.id ? '编辑片段' : '新增片段'" width="600px" destroy-on-close>
      <el-form label-width="88px">
        <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="范围">
          <el-select v-model="form.scope" style="width: 160px">
            <el-option v-for="s in scopeOptions" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="标签"><el-input v-model="form.tags" placeholder="逗号分隔" /></el-form-item>
        <el-form-item label="正文"><el-input v-model="form.content" type="textarea" :rows="8" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AliFormPanel from '../../../components/layout/ali/AliFormPanel.vue'
import {
  KnowledgeScope,
  createKnowledgeChunk,
  deleteKnowledgeChunk,
  listKnowledgeChunks,
  retrieveTestKnowledge,
  updateKnowledgeChunk,
  type KnowledgeChunk
} from '../../../api/ai'

defineProps({
  /** 嵌入 AI 平台 Hub 时压缩布局 */
  embedded: { type: Boolean, default: false }
})

const scopeOptions = [KnowledgeScope.CHAT, KnowledgeScope.LINEAGE, KnowledgeScope.AUDIT]
const loading = ref(false)
const saving = ref(false)
const testing = ref(false)
const chunks = ref<KnowledgeChunk[]>([])
const testQuery = ref('')
const testHits = ref<KnowledgeChunk[]>([])
const editorVisible = ref(false)
const editing = ref<KnowledgeChunk | null>(null)
const form = reactive({ title: '', content: '', tags: '', scope: KnowledgeScope.LINEAGE })

async function load() {
  loading.value = true
  try {
    chunks.value = await listKnowledgeChunks() || []
  } catch {
    ElMessage.error('加载失败')
  } finally {
    loading.value = false
  }
}

function openEditor(row?: KnowledgeChunk) {
  editing.value = row || null
  form.title = row?.title || ''
  form.content = row?.content || ''
  form.tags = row?.tags || ''
  form.scope = row?.scope || KnowledgeScope.LINEAGE
  editorVisible.value = true
}

async function save() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('标题与正文不能为空')
    return
  }
  saving.value = true
  try {
    const payload = { title: form.title, content: form.content, tags: form.tags, scope: form.scope }
    if (editing.value?.id) {
      await updateKnowledgeChunk(editing.value.id, payload)
    } else {
      await createKnowledgeChunk(payload)
    }
    editorVisible.value = false
    await load()
    ElMessage.success('已保存')
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
  }
}

async function remove(row: KnowledgeChunk) {
  try {
    await ElMessageBox.confirm(`删除「${row.title}」？`, '确认')
    await deleteKnowledgeChunk(row.id!)
    await load()
  } catch {
    /* cancel */
  }
}

async function runRetrieveTest() {
  if (!testQuery.value.trim()) {
    ElMessage.warning('请输入 query')
    return
  }
  testing.value = true
  try {
    const res = await retrieveTestKnowledge(testQuery.value, 5)
    testHits.value = res?.hits || []
  } catch {
    ElMessage.error('召回测试失败')
  } finally {
    testing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.knowledge-gov__toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.knowledge-gov__hits {
  margin-top: 20px;
}

.knowledge-gov__hits h4 {
  margin: 0 0 8px;
  font-size: 14px;
}
</style>
