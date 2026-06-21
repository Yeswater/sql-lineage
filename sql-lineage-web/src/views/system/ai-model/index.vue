<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <span class="page-title"><strong>AI 模型管理</strong></span>
        <el-button v-hasPermi="['system:aimodel:add']" type="primary" @click="openDialog()">新增模型</el-button>
      </div>
    </template>

    <el-alert
      v-if="apiUnavailable"
      title="AI 模型 API 尚未就绪，当前展示占位列表"
      type="info"
      show-icon
      :closable="false"
      class="api-hint"
    />

    <TableScrollWrap>
      <el-table v-loading="loading" :data="tableData" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="序号" :width="COL.seq" />
        <el-table-column prop="modelName" label="模型名称" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="provider" label="提供商" :width="COL.status" />
        <el-table-column prop="modelCode" label="模型编码" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="baseUrl" label="API 地址" :min-width="COL_MIN.summary" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" :width="COL.status">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
              {{ row.status === 'ACTIVE' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" :width="COL.actions" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPermi="['system:aimodel:edit']" text size="small" @click="openDialog(row)">编辑</el-button>
            <el-button v-hasPermi="['system:aimodel:remove']" text size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑模型' : '新增模型'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="模型名称" prop="modelName">
          <el-input v-model="form.modelName" />
        </el-form-item>
        <el-form-item label="提供商">
          <el-input v-model="form.provider" placeholder="OPENAI_COMPAT" />
        </el-form-item>
        <el-form-item label="模型编码">
          <el-input v-model="form.modelCode" />
        </el-form-item>
        <el-form-item label="API 地址">
          <el-input v-model="form.baseUrl" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" value="ACTIVE" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </PageShell>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import PageShell from '../../../components/layout/PageShell.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { listAiModelsPage, createAiModel, updateAiModel, deleteAiModel, type AiModel } from '../../../api/ai'

const loading = ref(false)
const saving = ref(false)
const apiUnavailable = ref(false)
const tableData = ref<AiModel[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<AiModel>({
  modelName: '',
  provider: 'OPENAI_COMPAT',
  modelCode: '',
  baseUrl: '',
  status: 'ACTIVE',
  remark: ''
})

const rules: FormRules = {
  modelName: [{ required: true, message: '请输入模型名称', trigger: 'blur' }]
}

const PLACEHOLDER: AiModel[] = [
  { id: 0, modelName: '示例模型（占位）', provider: 'OPENAI_COMPAT', modelCode: 'gpt-4o-mini', status: 'DISABLED' }
]

async function loadData() {
  loading.value = true
  apiUnavailable.value = false
  try {
    tableData.value = (await listAiModelsPage({ pageNum: 1, pageSize: 100 })).records || []
  } catch {
    apiUnavailable.value = true
    tableData.value = PLACEHOLDER
  } finally {
    loading.value = false
  }
}

function openDialog(row?: AiModel) {
  Object.assign(form, {
    id: undefined,
    modelName: '',
    provider: 'OPENAI_COMPAT',
    modelCode: '',
    baseUrl: '',
    status: 'ACTIVE',
    remark: '',
    ...row
  })
  dialogVisible.value = true
}

async function handleSave() {
  if (apiUnavailable.value) {
    ElMessage.info('API 未就绪，无法保存')
    return
  }
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) await updateAiModel(form.id, form)
    else await createAiModel(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: AiModel) {
  if (apiUnavailable.value || row.id === 0) {
    ElMessage.info('占位数据不可删除')
    return
  }
  await ElMessageBox.confirm(`确认删除模型「${row.modelName}」？`, '提示', { type: 'warning' })
  await deleteAiModel(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.header-row { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.page-title { font-size: 16px; }
.api-hint { margin-bottom: 12px; }
</style>
