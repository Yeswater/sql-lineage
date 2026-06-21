<template>
  <AliListPage title="岗位管理" :embedded="embedded">
    <template #actions>
      <el-button v-hasPermi="['system:post:add']" type="primary" @click="openDialog()">新增岗位</el-button>
    </template>
    <template #filter>
      <el-input v-model="keyword" placeholder="搜索岗位" clearable style="width: 220px" @keyup.enter="loadData" />
    </template>
    <template #filterActions>
      <el-button type="primary" @click="loadData">查询</el-button>
    </template>

    <TableScrollWrap>
      <el-table v-loading="loading" :data="tableData" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="序号" :width="COL.seq" />
        <el-table-column prop="postCode" label="岗位编码" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="postName" label="岗位名称" :min-width="COL_MIN.name" show-overflow-tooltip />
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
            <TableActionMenu v-bind="buildRowActions(row)" />
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <template #footer>
      <AppPagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" @change="loadData" />
    </template>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑岗位' : '新增岗位'" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="岗位编码" prop="postCode">
          <el-input v-model="form.postCode" />
        </el-form-item>
        <el-form-item label="岗位名称" prop="postName">
          <el-input v-model="form.postName" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.orderNum" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="正常" value="ACTIVE" />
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
import { pagePosts, createPost, updatePost, deletePost, type SysPost } from '../../../api/system'

defineProps({
  /** 嵌入权限管理 Hub 时隐藏页头 */
  embedded: { type: Boolean, default: false }
})

const loading = ref(false)
const saving = ref(false)
const tableData = ref<SysPost[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysPost>({
  postCode: '',
  postName: '',
  orderNum: 0,
  status: 'ACTIVE',
  remark: ''
})

const rules: FormRules = {
  postCode: [{ required: true, message: '请输入岗位编码', trigger: 'blur' }],
  postName: [{ required: true, message: '请输入岗位名称', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const res = await pagePosts(pageNum.value, pageSize.value, keyword.value)
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: SysPost) {
  Object.assign(form, { id: undefined, postCode: '', postName: '', orderNum: 0, status: 'ACTIVE', remark: '', ...row })
  dialogVisible.value = true
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) await updatePost(form.id, form)
    else await createPost(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

/** 构建行操作菜单 */
function buildRowActions(row: SysPost) {
  const primary = hasPermi('system:post:edit')
    ? { label: '编辑', onClick: () => openDialog(row) }
    : null
  const items = hasPermi('system:post:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除岗位「${row.postName}」？`,
        onClick: () => handleDelete(row)
      }]
    : []
  return { primary, items }
}

async function handleDelete(row: SysPost) {
  await deletePost(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>
