<template>
  <AliListPage title="部门管理" :embedded="embedded">
    <template #actions>
      <el-button v-hasPermi="['system:dept:add']" type="primary" @click="openDialog()">新增部门</el-button>
    </template>

    <TableScrollWrap>
      <el-table
        v-loading="loading"
        :data="tableData"
        row-key="id"
        default-expand-all
        stripe
        size="small"
        style="width: 100%"
      >
        <el-table-column prop="deptName" label="部门名称" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="orderNum" label="排序" :width="COL.seq" />
        <el-table-column prop="leader" label="负责人" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="phone" label="联系电话" :width="COL.time" />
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑部门' : '新增部门'" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="deptTreeOptions"
            :props="{ label: 'deptName', value: 'id', children: 'children' }"
            check-strictly
            clearable
            placeholder="根部门"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.orderNum" :min="0" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-input v-model="form.leader" />
        </el-form-item>
        <el-form-item label="联系电话">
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
import TableActionMenu from '../../../components/common/TableActionMenu.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { hasPermi } from '../../../shared/permission'
import { listDepts, createDept, updateDept, deleteDept, type SysDept } from '../../../api/system'

defineProps({
  /** 嵌入权限管理 Hub 时隐藏页头 */
  embedded: { type: Boolean, default: false }
})

const loading = ref(false)
const saving = ref(false)
const tableData = ref<SysDept[]>([])
const deptTreeOptions = ref<SysDept[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysDept>({
  parentId: 0,
  deptName: '',
  orderNum: 0,
  leader: '',
  phone: '',
  status: 'ACTIVE'
})

const rules: FormRules = {
  deptName: [{ required: true, message: '请输入部门名称', trigger: 'blur' }]
}

async function loadData() {
  loading.value = true
  try {
    const list = await listDepts()
    tableData.value = buildTree(list)
    deptTreeOptions.value = [{ id: 0, deptName: '根部门', children: tableData.value }]
  } finally {
    loading.value = false
  }
}

function buildTree(list: SysDept[]): SysDept[] {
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

function openDialog(row?: SysDept) {
  Object.assign(form, {
    id: undefined,
    parentId: 0,
    deptName: '',
    orderNum: 0,
    leader: '',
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
    if (form.id) await updateDept(form.id, form)
    else await createDept(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

/** 构建行操作菜单 */
function buildRowActions(row: SysDept) {
  const primary = hasPermi('system:dept:edit')
    ? { label: '编辑', onClick: () => openDialog(row) }
    : null
  const items = hasPermi('system:dept:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除部门「${row.deptName}」？`,
        onClick: () => handleDelete(row)
      }]
    : []
  return { primary, items }
}

async function handleDelete(row: SysDept) {
  await deleteDept(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>
