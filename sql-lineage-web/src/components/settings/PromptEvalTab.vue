<template>
  <div class="prompt-eval-tab">
    <div class="prompt-eval-tab__toolbar">
      <el-button type="primary" :loading="running" :disabled="!promptKey" @click="runEval">
        运行评测
      </el-button>
      <el-button @click="openCaseDialog()">新增用例</el-button>
      <el-button @click="loadData">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="cases" stripe size="small" style="width: 100%">
      <el-table-column type="index" label="#" :width="COL.seq" />
      <el-table-column prop="caseName" label="用例名称" min-width="140" show-overflow-tooltip />
      <el-table-column prop="inputText" label="输入" min-width="220" show-overflow-tooltip />
      <el-table-column prop="expectKeywords" label="期望关键词" width="160" show-overflow-tooltip />
      <el-table-column label="类型" width="88">
        <template #default="{ row }">
          <el-tag size="small" :type="row.builtin ? 'info' : ''">{{ row.builtin ? '内置' : '自定义' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" :width="COL.actions" fixed="right">
        <template #default="{ row }">
          <el-button text size="small" :disabled="row.builtin" @click="openCaseDialog(row)">编辑</el-button>
          <el-button text size="small" type="danger" :disabled="row.builtin" @click="removeCase(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div v-if="lastRun" class="prompt-eval-tab__result">
      <h4>最近评测：{{ lastRun.passedCount }}/{{ lastRun.totalCount }} 通过 · {{ lastRun.durationMs }}ms</h4>
      <el-table :data="lastRun.caseResults || []" stripe size="small" style="width: 100%">
        <el-table-column prop="caseName" label="用例" min-width="140" show-overflow-tooltip />
        <el-table-column label="结果" width="88">
          <template #default="{ row }">
            <el-tag size="small" :type="row.passed ? 'success' : 'danger'">{{ row.passed ? 'PASS' : 'FAIL' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="failReason" label="说明" min-width="220" show-overflow-tooltip />
        <el-table-column prop="durationMs" label="耗时(ms)" width="100" class-name="text-right" />
      </el-table>
    </div>

    <el-dialog v-model="caseDialogVisible" :title="editingCase ? '编辑用例' : '新增用例'" width="560px" destroy-on-close>
      <el-form label-width="96px">
        <el-form-item label="用例名称">
          <el-input v-model="caseForm.caseName" />
        </el-form-item>
        <el-form-item label="输入文本">
          <el-input v-model="caseForm.inputText" type="textarea" :rows="5" />
        </el-form-item>
        <el-form-item label="期望关键词">
          <el-input v-model="caseForm.expectKeywords" placeholder="逗号分隔，如：下游,影响,order" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="caseDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="caseSaving" @click="saveCase">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { COL } from '../../shared/tableColumns'
import {
  listPromptEvalCases,
  createPromptEvalCase,
  updatePromptEvalCase,
  deletePromptEvalCase,
  runPromptEval,
  listPromptEvalRuns,
  type PromptEvalCase,
  type PromptEvalRun
} from '../../api/prompt'

const props = defineProps<{ promptKey: string }>()

const loading = ref(false)
const running = ref(false)
const cases = ref<PromptEvalCase[]>([])
const lastRun = ref<PromptEvalRun | null>(null)

const caseDialogVisible = ref(false)
const caseSaving = ref(false)
const editingCase = ref<PromptEvalCase | null>(null)
const caseForm = reactive({ caseName: '', inputText: '', expectKeywords: '' })

async function loadData() {
  if (!props.promptKey) return
  loading.value = true
  try {
    cases.value = await listPromptEvalCases(props.promptKey) || []
    const runs = await listPromptEvalRuns(props.promptKey)
    lastRun.value = runs?.[0] || null
  } catch {
    ElMessage.error('加载评测数据失败')
  } finally {
    loading.value = false
  }
}

async function runEval() {
  running.value = true
  try {
    lastRun.value = await runPromptEval(props.promptKey)
    ElMessage.success(`评测完成：${lastRun.value.passedCount}/${lastRun.value.totalCount} 通过`)
  } catch {
    ElMessage.error('评测运行失败')
  } finally {
    running.value = false
  }
}

function openCaseDialog(row?: PromptEvalCase) {
  editingCase.value = row || null
  caseForm.caseName = row?.caseName || ''
  caseForm.inputText = row?.inputText || ''
  caseForm.expectKeywords = row?.expectKeywords || ''
  caseDialogVisible.value = true
}

async function saveCase() {
  if (!caseForm.caseName.trim() || !caseForm.inputText.trim()) {
    ElMessage.warning('用例名称与输入不能为空')
    return
  }
  caseSaving.value = true
  try {
    const payload = {
      caseName: caseForm.caseName,
      inputText: caseForm.inputText,
      expectKeywords: caseForm.expectKeywords
    }
    if (editingCase.value?.id) {
      await updatePromptEvalCase(props.promptKey, editingCase.value.id, payload)
    } else {
      await createPromptEvalCase(props.promptKey, payload)
    }
    caseDialogVisible.value = false
    await loadData()
    ElMessage.success('已保存')
  } catch {
    ElMessage.error('保存失败')
  } finally {
    caseSaving.value = false
  }
}

async function removeCase(row: PromptEvalCase) {
  try {
    await ElMessageBox.confirm(`确定删除用例「${row.caseName}」？`, '确认')
    await deletePromptEvalCase(props.promptKey, row.id!)
    await loadData()
  } catch {
    /* 取消或失败 */
  }
}

watch(() => props.promptKey, loadData, { immediate: true })
</script>

<style scoped>
.prompt-eval-tab__toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.prompt-eval-tab__result {
  margin-top: 20px;
}

.prompt-eval-tab__result h4 {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 600;
}
</style>
