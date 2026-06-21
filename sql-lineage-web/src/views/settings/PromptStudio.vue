<template>
  <div class="prompt-studio">
    <HorizontalSplitPane
      class="prompt-studio-split"
      :default-ratio="0.28"
      storage-key="prompt-studio-split"
      :min-left="200"
      :min-right="360"
    >
      <template #left>
        <aside class="prompt-studio__list">
          <div class="prompt-studio__list-head">Prompt 模板</div>
          <div v-loading="listLoading" class="prompt-studio__list-body">
            <div
              v-for="item in templates"
              :key="item.promptKey"
              class="prompt-item"
              :class="{ 'prompt-item--active': item.promptKey === activeKey }"
              @click="selectTemplate(item.promptKey)"
            >
              <span class="prompt-item__label">{{ item.label }}</span>
              <span class="prompt-item__key">{{ item.promptKey }}</span>
            </div>
          </div>
        </aside>
      </template>
      <template #right>
        <AliFormPanel
          v-loading="detailLoading"
          title="Prompt 工程台"
          :description="activeMeta?.label ? `编辑 ${activeMeta.label}（${activeMeta.promptKey}）` : '选择左侧模板开始编辑'"
        >
          <template v-if="activeKey">
            <el-tabs v-model="studioTab">
              <el-tab-pane label="编辑" name="edit">
                <el-form label-width="88px" label-position="left">
                  <el-form-item label="配置键">
                    <el-input :model-value="activeKey" disabled />
                  </el-form-item>
                  <el-form-item label="版本">
                    <el-input v-model="form.version" style="width: 160px" :disabled="!canEdit" />
                  </el-form-item>
                  <el-form-item label="状态">
                    <el-select v-model="form.status" style="width: 160px" :disabled="!canEdit">
                      <el-option label="启用" value="ACTIVE" />
                      <el-option label="停用" value="INACTIVE" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="正文">
                    <el-input
                      v-model="form.content"
                      type="textarea"
                      :rows="18"
                      :disabled="!canEdit"
                      placeholder="System Prompt 正文"
                    />
                    <AliFieldHint :text="variableHint" />
                  </el-form-item>
                </el-form>
                <div class="prompt-studio__actions">
                  <el-button v-if="canEdit" type="primary" :loading="saving" @click="save">
                    保存
                  </el-button>
                  <el-tag v-else size="small" type="info">只读（需管理员权限）</el-tag>
                </div>
              </el-tab-pane>
              <el-tab-pane v-if="canEdit" label="评测" name="eval">
                <PromptEvalTab :prompt-key="activeKey" />
              </el-tab-pane>
            </el-tabs>
          </template>
          <el-empty v-else description="请选择 Prompt 模板" :image-size="72" />
        </AliFormPanel>
      </template>
    </HorizontalSplitPane>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import HorizontalSplitPane from '../../components/layout/HorizontalSplitPane.vue'
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import AliFieldHint from '../../components/layout/ali/AliFieldHint.vue'
import PromptEvalTab from '../../components/settings/PromptEvalTab.vue'
import { useAuthStore } from '../../stores/auth'
import {
  getPromptTemplate,
  listPromptTemplates,
  updatePromptTemplate,
  type PromptTemplate
} from '../../api/prompt'

const auth = useAuthStore()
const canEdit = computed(() => auth.isAdmin)

const templates = ref<PromptTemplate[]>([])
const activeKey = ref<string | null>(null)
const listLoading = ref(false)
const detailLoading = ref(false)
const saving = ref(false)
const studioTab = ref('edit')

const form = reactive({
  content: '',
  version: 'v1',
  status: 'ACTIVE'
})

const activeMeta = computed(() => templates.value.find(t => t.promptKey === activeKey.value) || null)

const variableHint =
  '纯文本 System Prompt。对话类 Prompt 可在正文中说明工具使用与回答风格；保存后立即生效（热更新缓存）。'

async function loadList() {
  listLoading.value = true
  try {
    const res = await listPromptTemplates()
    templates.value = res?.templates || []
    if (!activeKey.value && templates.value.length) {
      await selectTemplate(templates.value[0].promptKey)
    }
  } catch {
    ElMessage.error('加载 Prompt 列表失败')
  } finally {
    listLoading.value = false
  }
}

async function selectTemplate(key: string) {
  activeKey.value = key
  detailLoading.value = true
  try {
    const detail = await getPromptTemplate(key)
    form.content = detail.content || ''
    form.version = detail.version || 'v1'
    form.status = detail.status || 'ACTIVE'
  } catch {
    ElMessage.error('加载 Prompt 详情失败')
  } finally {
    detailLoading.value = false
  }
}

async function save() {
  if (!activeKey.value || !form.content.trim()) {
    ElMessage.warning('正文不能为空')
    return
  }
  saving.value = true
  try {
    await updatePromptTemplate(activeKey.value, {
      content: form.content,
      version: form.version,
      status: form.status
    })
    ElMessage.success('已保存')
    await loadList()
    await selectTemplate(activeKey.value)
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(loadList)
</script>

<style scoped>
.prompt-studio {
  height: 100%;
  min-height: 480px;
}

.prompt-studio-split {
  height: 100%;
  min-height: 480px;
}

.prompt-studio__list {
  height: 100%;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-bg-color);
  overflow: hidden;
}

.prompt-studio__list-head {
  padding: 10px 12px;
  font-size: 13px;
  font-weight: 600;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter);
}

.prompt-studio__list-body {
  flex: 1;
  overflow: auto;
  padding: 6px;
}

.prompt-item {
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 4px;
}

.prompt-item:hover {
  background: var(--el-fill-color-light);
}

.prompt-item--active {
  background: var(--el-color-primary-light-9);
}

.prompt-item__label {
  display: block;
  font-size: 13px;
  font-weight: 500;
}

.prompt-item__key {
  display: block;
  font-size: 11px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}

.prompt-studio__actions {
  margin-top: 12px;
}
</style>
