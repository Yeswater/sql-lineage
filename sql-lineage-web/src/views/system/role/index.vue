<template>
  <AliListPage title="角色管理" :embedded="embedded">
    <template #actions>
      <el-button v-hasPermi="['system:role:add']" type="primary" @click="openDialog()">新增角色</el-button>
    </template>
    <template #filter>
      <el-input v-model="keyword" placeholder="搜索角色名" clearable style="width: 220px" @keyup.enter="loadData" />
    </template>
    <template #filterActions>
      <el-button type="primary" @click="loadData">查询</el-button>
    </template>

    <TableScrollWrap>
      <el-table v-loading="loading" :data="tableData" stripe size="small" style="width: 100%">
        <el-table-column type="index" label="序号" :width="COL.seq" />
        <el-table-column prop="roleName" label="角色名称" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="roleKey" label="权限字符" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="dataScope" label="数据权限" :width="120">
          <template #default="{ row }">
            <span>{{ dataScopeLabel(row.dataScope) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="orderNum" label="排序" :width="COL.seq" class-name="text-right" />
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

    <el-drawer v-model="menuDrawerVisible" title="分配菜单" size="420px" destroy-on-close>
      <div class="role-auth-drawer">
        <el-checkbox v-model="menuCheckStrictly" label="菜单父子关联" />
        <el-tree
          ref="menuTreeRef"
          :data="menuTreeData"
          node-key="id"
          show-checkbox
          :check-strictly="menuCheckStrictly"
          :props="{ label: 'menuName', children: 'children' }"
          default-expand-all
          class="role-auth-tree"
        />
      </div>
      <template #footer>
        <el-button @click="menuDrawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="authSaving" @click="saveMenuAuth">保存</el-button>
      </template>
    </el-drawer>

    <el-drawer v-model="scopeDrawerVisible" title="数据权限" size="420px" destroy-on-close>
      <div class="role-auth-drawer">
        <el-form label-width="90px">
          <el-form-item label="数据范围">
            <el-select v-model="scopeForm.dataScope" style="width: 100%">
              <el-option
                v-for="opt in DATA_SCOPE_OPTIONS"
                :key="opt.value"
                :label="opt.label"
                :value="opt.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item v-if="scopeForm.dataScope === DataScope.CUSTOM" label="部门">
            <el-tree
              ref="deptTreeRef"
              :data="deptTreeData"
              node-key="id"
              show-checkbox
              :props="{ label: 'deptName', children: 'children' }"
              default-expand-all
              class="role-auth-tree"
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="scopeDrawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="authSaving" @click="saveDataScope">保存</el-button>
      </template>
    </el-drawer>
  </AliListPage>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import type ElTree from 'element-plus/es/components/tree/src/tree.vue'
import AliListPage from '../../../components/layout/ali/AliListPage.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import AppPagination from '../../../components/common/AppPagination.vue'
import TableActionMenu from '../../../components/common/TableActionMenu.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { hasPermi } from '../../../shared/permission'
import { DEFAULT_PAGE_SIZE } from '../../../shared/pagination'
import { DataScope, DATA_SCOPE_OPTIONS } from '../../../shared/enums/dataScope'
import {
  pageRoles,
  createRole,
  updateRole,
  deleteRole,
  getRoleDetail,
  assignRoleMenus,
  assignRoleDataScope,
  listMenuTree,
  listDepts,
  type SysRole,
  type SysMenu,
  type SysDept
} from '../../../api/system'

defineProps({
  /** 嵌入权限管理 Hub 时隐藏页头 */
  embedded: { type: Boolean, default: false }
})

const loading = ref(false)
const saving = ref(false)
const authSaving = ref(false)
const tableData = ref<SysRole[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)
const keyword = ref('')
const dialogVisible = ref(false)
const menuDrawerVisible = ref(false)
const scopeDrawerVisible = ref(false)
const formRef = ref<FormInstance>()
const menuTreeRef = ref<InstanceType<typeof ElTree>>()
const deptTreeRef = ref<InstanceType<typeof ElTree>>()
const menuTreeData = ref<SysMenu[]>([])
const deptTreeData = ref<SysDept[]>([])
const menuCheckStrictly = ref(true)
const authRoleId = ref<number>()

const form = reactive<SysRole>({
  roleName: '',
  roleKey: '',
  orderNum: 0,
  status: 'ACTIVE',
  remark: ''
})

const scopeForm = reactive({
  dataScope: DataScope.ALL as string
})

const rules: FormRules = {
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  roleKey: [{ required: true, message: '请输入权限字符', trigger: 'blur' }]
}

function dataScopeLabel(value?: string) {
  return DATA_SCOPE_OPTIONS.find((o) => o.value === value)?.label || value || '—'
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

async function openMenuDrawer(row: SysRole) {
  authRoleId.value = row.id
  menuCheckStrictly.value = row.menuCheckStrictly ?? true
  if (!menuTreeData.value.length) {
    menuTreeData.value = await listMenuTree()
  }
  const detail = await getRoleDetail(row.id!)
  menuDrawerVisible.value = true
  requestAnimationFrame(() => {
    menuTreeRef.value?.setCheckedKeys(detail.menuIds || [], false)
  })
}

async function openScopeDrawer(row: SysRole) {
  authRoleId.value = row.id
  const detail = await getRoleDetail(row.id!)
  scopeForm.dataScope = detail.role.dataScope || DataScope.ALL
  if (!deptTreeData.value.length) {
    const list = await listDepts()
    deptTreeData.value = buildDeptTree(list)
  }
  scopeDrawerVisible.value = true
  if (scopeForm.dataScope === DataScope.CUSTOM) {
    requestAnimationFrame(() => {
      deptTreeRef.value?.setCheckedKeys(detail.deptIds || [], false)
    })
  }
}

function collectMenuIds(): number[] {
  const tree = menuTreeRef.value
  if (!tree) return []
  const checked = tree.getCheckedKeys() as number[]
  if (menuCheckStrictly.value) {
    return checked
  }
  const half = tree.getHalfCheckedKeys() as number[]
  return [...new Set([...checked, ...half])]
}

async function saveMenuAuth() {
  if (!authRoleId.value) return
  authSaving.value = true
  try {
    await assignRoleMenus(authRoleId.value, {
      menuIds: collectMenuIds(),
      menuCheckStrictly: menuCheckStrictly.value
    })
    ElMessage.success('菜单授权已保存')
    menuDrawerVisible.value = false
    loadData()
  } finally {
    authSaving.value = false
  }
}

async function saveDataScope() {
  if (!authRoleId.value) return
  authSaving.value = true
  try {
    const deptIds =
      scopeForm.dataScope === DataScope.CUSTOM
        ? ((deptTreeRef.value?.getCheckedKeys() as number[]) || [])
        : []
    await assignRoleDataScope(authRoleId.value, {
      dataScope: scopeForm.dataScope,
      deptIds
    })
    ElMessage.success('数据权限已保存')
    scopeDrawerVisible.value = false
    loadData()
  } finally {
    authSaving.value = false
  }
}

/** 构建行操作菜单 */
function buildRowActions(row: SysRole) {
  const primary = hasPermi('system:role:edit')
    ? { label: '编辑', onClick: () => openDialog(row) }
    : null
  const items = []
  if (hasPermi('system:role:edit')) {
    items.push({ label: '分配菜单', onClick: () => openMenuDrawer(row) })
    items.push({ label: '数据权限', onClick: () => openScopeDrawer(row) })
  }
  if (hasPermi('system:role:remove')) {
    items.push({
      label: '删除',
      type: 'danger',
      confirm: `确认删除角色「${row.roleName}」？`,
      onClick: () => handleDelete(row)
    })
  }
  return { primary, items }
}

async function handleDelete(row: SysRole) {
  await deleteRole(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.role-auth-drawer {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 0 4px;
}

.role-auth-tree {
  max-height: calc(100vh - 220px);
  overflow-y: auto;
}
</style>
