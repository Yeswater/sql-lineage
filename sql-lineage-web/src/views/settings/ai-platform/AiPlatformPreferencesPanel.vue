<template>
  <el-form label-width="140px" label-position="left">
    <el-form-item label="AI 输入 SQL 上限">
      <el-input-number
        v-model="aiMaxInputSqlLength"
        :min="4096"
        :max="65536"
        :step="1024"
        style="width: 200px"
        @change="onAiMaxSqlLengthChange"
      />
      <span class="form-unit">字符</span>
      <AliFieldHint :text="desc('ai_max_input_sql_length')" />
    </el-form-item>

    <el-form-item label="Enter 键发送消息">
      <el-switch
        v-model="workspaceComposerEnterSubmit"
        active-text="开启"
        inactive-text="关闭"
      />
      <AliFieldHint :text="desc('workspace_composer_enter_submit')" />
    </el-form-item>

    <div class="ali-form-panel__section-title">当前默认模型</div>
    <el-descriptions v-loading="modelsLoading" :column="2" border size="small">
      <el-descriptions-item label="模型名称">
        {{ defaultModel?.modelName || '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="提供商">
        {{ defaultModel?.provider || '—' }}
      </el-descriptions-item>
      <el-descriptions-item label="API 地址" :span="2">
        {{ defaultModel?.baseUrl || '—' }}
      </el-descriptions-item>
    </el-descriptions>
    <p v-if="!defaultModel && !modelsLoading" class="panel-hint">
      暂无启用模型，请在「模型资源」Tab 中配置。
    </p>
  </el-form>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import AliFieldHint from '../../../components/layout/ali/AliFieldHint.vue'
import { listActiveAiModels } from '../../../api/ai'
import { useAnalysisStore } from '../../../stores/analysisStore'
import { useSettingsConfigDesc } from '../../../composables/useSettingsConfigDesc'

const analysisStore = useAnalysisStore()
const { aiMaxInputSqlLength } = storeToRefs(analysisStore)
const { desc } = useSettingsConfigDesc()

const workspaceComposerEnterSubmit = computed({
  get: () => analysisStore.workspaceComposerEnterSubmit,
  set: (v) => analysisStore.setWorkspaceComposerEnterSubmit(v)
})

const modelsLoading = ref(false)
const defaultModel = ref(null)

function onAiMaxSqlLengthChange(value) {
  if (value == null) return
  analysisStore.setAiMaxInputSqlLength(value)
}

async function loadDefaultModel() {
  modelsLoading.value = true
  try {
    const list = await listActiveAiModels()
    defaultModel.value = list?.[0] || null
  } catch {
    defaultModel.value = null
  } finally {
    modelsLoading.value = false
  }
}

onMounted(loadDefaultModel)
</script>

<style scoped>
@import '../settings-shared.css';

.form-unit {
  margin-left: 8px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.panel-hint {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
