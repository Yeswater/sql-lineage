<template>
  <AliListPage :title="embedded ? '模型资源' : 'AI 模型管理'" :embedded="embedded">
    <template #actions>
      <el-button v-hasPermi="['system:aimodel:add']" type="primary" @click="openDialog()">新增模型</el-button>
    </template>
    <template #filter>
      <el-input
        v-model="keyword"
        placeholder="搜索模型名称 / 编码"
        clearable
        style="width: 200px"
        @keyup.enter="onSearch"
      />
      <el-select
        v-model="statusFilter"
        placeholder="状态"
        clearable
        style="width: 120px"
        @change="onSearch"
      >
        <el-option label="启用" :value="AiModelStatus.ACTIVE" />
        <el-option label="停用" :value="AiModelStatus.DISABLED" />
      </el-select>
    </template>
    <template #filterActions>
      <el-button type="primary" @click="onSearch">查询</el-button>
      <el-button @click="onResetFilter">重置</el-button>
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
            <el-tag size="small" :type="row.status === AiModelStatus.ACTIVE ? 'success' : 'info'">
              {{ row.status === AiModelStatus.ACTIVE ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <TableActionMenu v-bind="buildRowActions(row)" />
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <template #footer>
      <AppPagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        @change="loadData"
      />
    </template>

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
            <el-option label="启用" :value="AiModelStatus.ACTIVE" />
            <el-option label="停用" :value="AiModelStatus.DISABLED" />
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
  </AliListPage>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import AliListPage from '../../../components/layout/ali/AliListPage.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import AppPagination from '../../../components/common/AppPagination.vue'
import TableActionMenu from '../../../components/common/TableActionMenu.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { hasPermi } from '../../../shared/permission'
import { DEFAULT_PAGE_SIZE } from '../../../shared/pagination'
import { listAiModelsPage, createAiModel, updateAiModel, deleteAiModel, type AiModel } from '../../../api/ai'
import { AiModelStatus } from '../../../shared/enums/aiModelStatus'

const props = defineProps({
  /** 嵌入 AI 平台 Hub 时隐藏页头 */
  embedded: { type: Boolean, default: false }
})

const loading = ref(false)
const saving = ref(false)
const apiUnavailable = ref(false)
const tableData = ref<AiModel[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')
const statusFilter = ref<string | undefined>(undefined)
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
    const res = await listAiModelsPage({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value || undefined,
      status: statusFilter.value || undefined
    })
    tableData.value = res.records || []
    total.value = res.total || 0
  } catch {
    apiUnavailable.value = true
    tableData.value = PLACEHOLDER
    total.value = 0
  } finally {
    loading.value = false
  }
}

function onSearch() {
  pageNum.value = 1
  loadData()
}

function onResetFilter() {
  keyword.value = ''
  statusFilter.value = undefined
  pageNum.value = 1
  loadData()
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

/** 构建行操作菜单 */
function buildRowActions(row: AiModel) {
  const primary = hasPermi('system:aimodel:edit')
    ? { label: '编辑', onClick: () => openDialog(row) }
    : null
  const items = hasPermi('system:aimodel:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除模型「${row.modelName}」？`,
        onClick: () => handleDelete(row)
      }]
    : []
  return { primary, items }
}

async function handleDelete(row: AiModel) {
  if (apiUnavailable.value || row.id === 0) {
    ElMessage.info('占位数据不可删除')
    return
  }
  await deleteAiModel(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.api-hint { margin-bottom: 12px; }
</style>
