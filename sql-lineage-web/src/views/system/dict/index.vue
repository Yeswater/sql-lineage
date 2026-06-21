<template>
  <AliListPage title="字典管理">
    <template #actions>
      <el-button v-hasPermi="['system:dict:add']" type="primary" @click="openTypeDialog()">新增类型</el-button>
    </template>
    <template #filter>
      <el-input v-model="keyword" placeholder="搜索字典名称 / 类型" clearable style="width: 240px" @keyup.enter="loadTypes" />
    </template>
    <template #filterActions>
      <el-button type="primary" @click="loadTypes">查询</el-button>
    </template>

    <div class="dict-layout">
      <TableScrollWrap class="dict-types">
        <el-table
          v-loading="loading"
          :data="typeList"
          stripe
          size="small"
          highlight-current-row
          style="width: 100%"
          @current-change="onTypeSelect"
        >
          <el-table-column prop="dictName" label="字典名称" :min-width="COL_MIN.name" show-overflow-tooltip />
          <el-table-column prop="dictType" label="字典类型" :min-width="COL_MIN.name" show-overflow-tooltip />
          <el-table-column prop="status" label="状态" :width="COL.status">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
                {{ row.status === 'ACTIVE' ? '正常' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <div @click.stop>
                <TableActionMenu v-bind="buildTypeActions(row)" />
              </div>
            </template>
          </el-table-column>
        </el-table>
        <AppPagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          @change="loadTypes"
        />
      </TableScrollWrap>

      <TableScrollWrap class="dict-data">
        <div class="dict-data-header">
          <span>字典数据{{ selectedType ? `：${selectedType.dictType}` : '' }}</span>
          <el-button
            v-if="selectedType"
            v-hasPermi="['system:dict:add']"
            size="small"
            type="primary"
            @click="openDataDialog()"
          >
            新增数据
          </el-button>
        </div>
        <el-table v-loading="dataLoading" :data="dataList" stripe size="small" style="width: 100%">
          <el-table-column prop="dictLabel" label="标签" :min-width="COL_MIN.name" show-overflow-tooltip />
          <el-table-column prop="dictValue" label="键值" :min-width="COL_MIN.name" show-overflow-tooltip />
          <el-table-column prop="orderNum" label="排序" :width="COL.seq" />
          <el-table-column prop="status" label="状态" :width="COL.status">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
                {{ row.status === 'ACTIVE' ? '正常' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <TableActionMenu v-bind="buildDataActions(row)" />
            </template>
          </el-table-column>
        </el-table>
      </TableScrollWrap>
    </div>

    <el-dialog v-model="typeDialogVisible" :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" width="480px" destroy-on-close>
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="90px">
        <el-form-item label="字典名称" prop="dictName">
          <el-input v-model="typeForm.dictName" />
        </el-form-item>
        <el-form-item label="字典类型" prop="dictType">
          <el-input v-model="typeForm.dictType" :disabled="!!typeForm.id" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="typeForm.status" style="width: 100%">
            <el-option label="正常" value="ACTIVE" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSaveType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dataDialogVisible" :title="dataForm.id ? '编辑字典数据' : '新增字典数据'" width="480px" destroy-on-close>
      <el-form ref="dataFormRef" :model="dataForm" :rules="dataRules" label-width="90px">
        <el-form-item label="标签" prop="dictLabel">
          <el-input v-model="dataForm.dictLabel" />
        </el-form-item>
        <el-form-item label="键值" prop="dictValue">
          <el-input v-model="dataForm.dictValue" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="dataForm.orderNum" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="dataForm.status" style="width: 100%">
            <el-option label="正常" value="ACTIVE" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSaveData">保存</el-button>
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
import {
  pageDictTypes, listDictData, createDictType, updateDictType, deleteDictType,
  createDictData, updateDictData, deleteDictData,
  type SysDictType, type SysDictData
} from '../../../api/system'

const loading = ref(false)
const dataLoading = ref(false)
const saving = ref(false)
const typeList = ref<SysDictType[]>([])
const dataList = ref<SysDictData[]>([])
const selectedType = ref<SysDictType | null>(null)
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')

const typeDialogVisible = ref(false)
const dataDialogVisible = ref(false)
const typeFormRef = ref<FormInstance>()
const dataFormRef = ref<FormInstance>()

const typeForm = reactive<SysDictType>({ dictName: '', dictType: '', status: 'ACTIVE' })
const dataForm = reactive<SysDictData>({ dictType: '', dictLabel: '', dictValue: '', orderNum: 0, status: 'ACTIVE' })

const typeRules: FormRules = {
  dictName: [{ required: true, message: '请输入字典名称', trigger: 'blur' }],
  dictType: [{ required: true, message: '请输入字典类型', trigger: 'blur' }]
}
const dataRules: FormRules = {
  dictLabel: [{ required: true, message: '请输入标签', trigger: 'blur' }],
  dictValue: [{ required: true, message: '请输入键值', trigger: 'blur' }]
}

async function loadTypes() {
  loading.value = true
  try {
    const res = await pageDictTypes(pageNum.value, pageSize.value, keyword.value)
    typeList.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function onTypeSelect(row: SysDictType | null) {
  selectedType.value = row
  if (!row?.dictType) {
    dataList.value = []
    return
  }
  dataLoading.value = true
  try {
    dataList.value = await listDictData(row.dictType)
  } finally {
    dataLoading.value = false
  }
}

function openTypeDialog(row?: SysDictType) {
  Object.assign(typeForm, { id: undefined, dictName: '', dictType: '', status: 'ACTIVE', ...row })
  typeDialogVisible.value = true
}

function openDataDialog(row?: SysDictData) {
  if (!selectedType.value) return
  Object.assign(dataForm, {
    id: undefined,
    dictType: selectedType.value.dictType,
    dictLabel: '',
    dictValue: '',
    orderNum: 0,
    status: 'ACTIVE',
    ...row
  })
  dataDialogVisible.value = true
}

async function handleSaveType() {
  const valid = await typeFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (typeForm.id) await updateDictType(typeForm.id, typeForm)
    else await createDictType(typeForm)
    ElMessage.success('保存成功')
    typeDialogVisible.value = false
    loadTypes()
  } finally {
    saving.value = false
  }
}

async function handleSaveData() {
  const valid = await dataFormRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (dataForm.id) await updateDictData(dataForm.id, dataForm)
    else await createDictData(dataForm)
    ElMessage.success('保存成功')
    dataDialogVisible.value = false
    onTypeSelect(selectedType.value)
  } finally {
    saving.value = false
  }
}

/** 构建字典类型行操作菜单 */
function buildTypeActions(row: SysDictType) {
  const primary = hasPermi('system:dict:edit')
    ? { label: '编辑', onClick: () => openTypeDialog(row) }
    : null
  const items = hasPermi('system:dict:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除字典类型「${row.dictName}」？`,
        onClick: () => handleDeleteType(row)
      }]
    : []
  return { primary, items }
}

/** 构建字典数据行操作菜单 */
function buildDataActions(row: SysDictData) {
  const primary = hasPermi('system:dict:edit')
    ? { label: '编辑', onClick: () => openDataDialog(row) }
    : null
  const items = hasPermi('system:dict:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除字典数据「${row.dictLabel}」？`,
        onClick: () => handleDeleteData(row)
      }]
    : []
  return { primary, items }
}

async function handleDeleteType(row: SysDictType) {
  await deleteDictType(row.id!)
  ElMessage.success('删除成功')
  loadTypes()
}

async function handleDeleteData(row: SysDictData) {
  await deleteDictData(row.id!)
  ElMessage.success('删除成功')
  onTypeSelect(selectedType.value)
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-layout { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; min-height: 0; flex: 1; }
.dict-data-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; font-size: 13px; font-weight: 600; }
</style>
