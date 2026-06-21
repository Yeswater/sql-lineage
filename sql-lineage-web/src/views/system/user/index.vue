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
        <el-table-column prop="deptName" label="部门" :min-width="COL_MIN.summary" show-overflow-tooltip />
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新增用户'" width="520px" destroy-on-close>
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
        <el-form-item label="部门">
          <el-tree-select
            v-model="form.deptId"
            :data="deptTreeOptions"
            :props="{ label: 'deptName', value: 'id', children: 'children' }"
            check-strictly
            clearable
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple clearable style="width: 100%">
            <el-option v-for="r in roleOptions" :key="r.id" :label="r.roleName" :value="r.id!" />
          </el-select>
        </el-form-item>
        <el-form-item label="岗位">
          <el-select v-model="form.postIds" multiple clearable style="width: 100%">
            <el-option v-for="p in postOptions" :key="p.id" :label="p.postName" :value="p.id!" />
          </el-select>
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
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import AliListPage from '../../../components/layout/ali/AliListPage.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import AppPagination from '../../../components/common/AppPagination.vue'
import TableActionMenu from '../../../components/common/TableActionMenu.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { hasPermi } from '../../../shared/permission'
import { DEFAULT_PAGE_SIZE } from '../../../shared/pagination'
import {
  pageUsers,
  getUserDetail,
  createUser,
  updateUser,
  deleteUser,
  listAllRoles,
  listAllPosts,
  listDepts,
  type SysUser,
  type SysUserSavePayload,
  type SysRole,
  type SysPost,
  type SysDept
} from '../../../api/system'

const loading = ref(false)
const saving = ref(false)
const tableData = ref<(SysUser & { deptName?: string })[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const roleOptions = ref<SysRole[]>([])
const postOptions = ref<SysPost[]>([])
const deptTreeOptions = ref<SysDept[]>([])
const deptNameMap = ref<Map<number, string>>(new Map())

const form = reactive<SysUserSavePayload & { id?: number }>({
  username: '',
  password: '',
  nickName: '',
  email: '',
  phone: '',
  status: 'ACTIVE',
  deptId: undefined,
  roleIds: [],
  postIds: []
})

const rules = computed<FormRules>(() => ({
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  ...(form.id
    ? {}
    : { password: [{ required: true, message: '请输入密码', trigger: 'blur' }] })
}))

function buildDeptTree(list: SysDept[]): SysDept[] {
  const map = new Map<number, SysDept>()
  list.forEach((d) => map.set(d.id!, { ...d, children: [] }))
  const roots: SysDept[] = []
  map.forEach((node) => {
    if (node.parentId && map.has(node.parentId)) {
      map.get(node.parentId)!.children!.push(node)
    } else {
      roots.push(node)
    }
  })
  return roots
}

async function loadReferenceData() {
  const [roles, posts, depts] = await Promise.all([listAllRoles(), listAllPosts(), listDepts()])
  roleOptions.value = roles
  postOptions.value = posts
  deptTreeOptions.value = buildDeptTree(depts)
  deptNameMap.value = new Map(depts.map((d) => [d.id!, d.deptName]))
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageUsers(pageNum.value, pageSize.value, keyword.value)
    tableData.value = res.records.map((u) => ({
      ...u,
      deptName: u.deptId ? deptNameMap.value.get(u.deptId) : undefined
    }))
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function openDialog(row?: SysUser) {
  await loadReferenceData()
  if (row?.id) {
    const detail = await getUserDetail(row.id)
    Object.assign(form, {
      id: detail.user.id,
      username: detail.user.username,
      password: '',
      nickName: detail.user.nickName,
      email: detail.user.email,
      phone: detail.user.phone,
      status: detail.user.status,
      deptId: detail.deptId,
      roleIds: detail.roleIds || [],
      postIds: detail.postIds || []
    })
  } else {
    Object.assign(form, {
      id: undefined,
      username: '',
      password: '',
      nickName: '',
      email: '',
      phone: '',
      status: 'ACTIVE',
      deptId: undefined,
      roleIds: [],
      postIds: []
    })
  }
  dialogVisible.value = true
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload: SysUserSavePayload = {
      username: form.username,
      nickName: form.nickName,
      email: form.email,
      phone: form.phone,
      status: form.status,
      deptId: form.deptId,
      roleIds: form.roleIds,
      postIds: form.postIds
    }
    if (!form.id) {
      payload.password = form.password
      await createUser(payload)
    } else {
      if (form.password) {
        payload.password = form.password
      }
      await updateUser(form.id, payload)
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

onMounted(async () => {
  await loadReferenceData()
  loadData()
})
</script>
