<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <span class="page-title"><strong>角色管理</strong></span>
        <el-button v-hasPermi="['system:role:add']" type="primary" @click="openDialog()">新增角色</el-button>
      </div>
      <div class="filter-row">
        <el-input v-model="keyword" placeholder="搜索角色名" clearable style="width: 220px" @keyup.enter="loadData" />
        <el-button type="primary" @click="loadData">查询</el-button>
      </div>
    </template>

    <TableScrollWrap>
      <el-table v-loading="loading" :data="tableData" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="序号" :width="COL.seq" />
        <el-table-column prop="roleName" label="角色名称" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="roleKey" label="权限字符" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="orderNum" label="排序" :width="COL.seq" class-name="text-right" />
        <el-table-column prop="status" label="状态" :width="COL.status">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
              {{ row.status === 'ACTIVE' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" :width="COL.actions" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPermi="['system:role:edit']" text size="small" @click="openDialog(row)">编辑</el-button>
            <el-button v-hasPermi="['system:role:remove']" text size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <template #footer>
      <AppPagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" @change="loadData" />
    </template>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑角色' : '新增角色'" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" />
        </el-form-item>
        <el-form-item label="权限字符" prop="roleKey">
          <el-input v-model="form.roleKey" />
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
  </PageShell>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import PageShell from '../../../components/layout/PageShell.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import AppPagination from '../../../components/common/AppPagination.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { DEFAULT_PAGE_SIZE } from '../../../shared/pagination'
import { pageRoles, createRole, updateRole, deleteRole, type SysRole } from '../../../api/system'

const loading = ref(false)
const saving = ref(false)
const tableData = ref<SysRole[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysRole>({
  roleName: '',
  roleKey: '',
  orderNum: 0,
  status: 'ACTIVE',
  remark: ''
})

const rules: FormRules = {
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  roleKey: [{ required: true, message: '请输入权限字符', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageRoles(pageNum.value, pageSize.value, keyword.value)
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: SysRole) {
  Object.assign(form, { id: undefined, roleName: '', roleKey: '', orderNum: 0, status: 'ACTIVE', remark: '', ...row })
  dialogVisible.value = true
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) await updateRole(form.id, form)
    else await createRole(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: SysRole) {
  await ElMessageBox.confirm(`确认删除角色「${row.roleName}」？`, '提示', { type: 'warning' })
  await deleteRole(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.header-row { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.filter-row { display: flex; gap: 8px; }
.page-title { font-size: 16px; }
</style>
