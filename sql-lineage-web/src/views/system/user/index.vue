<template>
  <AliListPage title="用户管理">
    <template #actions>
      <el-button v-hasPermi="['system:user:add']" type="primary" @click="openDialog()">
        新增用户
      </el-button>
    </template>
    <template #filter>
      <el-input
        v-model="keyword"
        placeholder="搜索用户名 / 昵称"
        clearable
        style="width: 220px"
        @keyup.enter="loadData"
      />
    </template>
    <template #filterActions>
      <el-button type="primary" @click="loadData">查询</el-button>
    </template>

    <TableScrollWrap>
      <el-table v-loading="loading" :data="tableData" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="序号" :width="COL.seq" />
        <el-table-column prop="username" label="用户名" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="nickName" label="昵称" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="email" label="邮箱" :min-width="COL_MIN.summary" show-overflow-tooltip />
        <el-table-column prop="phone" label="手机号" :width="COL.time" />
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
      <AppPagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        @change="loadData"
      />
    </template>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新增用户'" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="昵称" prop="nickName">
          <el-input v-model="form.nickName" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="正常" value="ACTIVE" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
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
import {
  pageUsers, createUser, updateUser, deleteUser, type SysUser
} from '../../../api/system'

const loading = ref(false)
const saving = ref(false)
const tableData = ref<SysUser[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysUser>({
  username: '',
  password: '',
  nickName: '',
  email: '',
  phone: '',
  status: 'ACTIVE'
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageUsers(pageNum.value, pageSize.value, keyword.value)
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function openDialog(row?: SysUser) {
  Object.assign(form, {
    id: undefined,
    username: '',
    password: '',
    nickName: '',
    email: '',
    phone: '',
    status: 'ACTIVE',
    ...row
  })
  dialogVisible.value = true
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) {
      await updateUser(form.id, form)
    } else {
      await createUser(form)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

/** 构建行操作菜单 */
function buildRowActions(row: SysUser) {
  const primary = hasPermi('system:user:edit')
    ? { label: '编辑', onClick: () => openDialog(row) }
    : null
  const items = hasPermi('system:user:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除用户「${row.username}」？`,
        onClick: () => handleDelete(row)
      }]
    : []
  return { primary, items }
}

async function handleDelete(row: SysUser) {
  await deleteUser(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>
