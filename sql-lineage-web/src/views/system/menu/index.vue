<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <span class="page-title"><strong>菜单管理</strong></span>
        <el-button v-hasPermi="['system:menu:add']" type="primary" @click="openDialog()">新增菜单</el-button>
      </div>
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
        <el-table-column prop="menuName" label="菜单名称" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="icon" label="图标" :width="COL.status" />
        <el-table-column prop="orderNum" label="排序" :width="COL.seq" />
        <el-table-column prop="path" label="路由" :min-width="COL_MIN.summary" show-overflow-tooltip />
        <el-table-column prop="component" label="组件" :min-width="COL_MIN.summary" show-overflow-tooltip />
        <el-table-column prop="menuType" label="类型" :width="COL.status">
          <template #default="{ row }">
            <el-tag size="small">{{ menuTypeLabel(row.menuType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" :width="COL.status">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
              {{ row.status === 'ACTIVE' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" :width="COL.actions" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPermi="['system:menu:edit']" text size="small" @click="openDialog(row)">编辑</el-button>
            <el-button v-hasPermi="['system:menu:remove']" text size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TableScrollWrap>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑菜单' : '新增菜单'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级菜单">
          <el-tree-select
            v-model="form.parentId"
            :data="menuTreeOptions"
            :props="{ label: 'menuName', value: 'id', children: 'children' }"
            check-strictly
            clearable
            placeholder="根菜单"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="菜单名称" prop="menuName">
          <el-input v-model="form.menuName" />
        </el-form-item>
        <el-form-item label="菜单类型">
          <el-radio-group v-model="form.menuType">
            <el-radio value="M">目录</el-radio>
            <el-radio value="C">菜单</el-radio>
            <el-radio value="F">按钮</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="路由地址">
          <el-input v-model="form.path" />
        </el-form-item>
        <el-form-item v-if="form.menuType === 'C'" label="组件路径">
          <el-input v-model="form.component" placeholder="如 system/user/index" />
        </el-form-item>
        <el-form-item label="权限标识">
          <el-input v-model="form.perms" />
        </el-form-item>
        <el-form-item label="图标">
          <el-input v-model="form.icon" placeholder="Element Plus 图标名" />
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
import { listMenuTree, createMenu, updateMenu, deleteMenu, type SysMenu } from '../../../api/system'

const loading = ref(false)
const saving = ref(false)
const tableData = ref<SysMenu[]>([])
const menuTreeOptions = ref<SysMenu[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysMenu>({
  parentId: 0,
  menuName: '',
  menuType: 'C',
  path: '',
  component: '',
  perms: '',
  icon: '',
  orderNum: 0,
  status: 'ACTIVE',
  visible: true
})

const rules: FormRules = {
  menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }]
}

function menuTypeLabel(type?: string) {
  return ({ M: '目录', C: '菜单', F: '按钮' } as Record<string, string>)[type || ''] || type
}

async function loadData() {
  loading.value = true
  try {
    const tree = await listMenuTree()
    tableData.value = tree
    menuTreeOptions.value = [{ id: 0, menuName: '根目录', children: tree }]
  } finally {
    loading.value = false
  }
}

function openDialog(row?: SysMenu) {
  Object.assign(form, {
    id: undefined,
    parentId: 0,
    menuName: '',
    menuType: 'C',
    path: '',
    component: '',
    perms: '',
    icon: '',
    orderNum: 0,
    status: 'ACTIVE',
    visible: true,
    ...row
  })
  dialogVisible.value = true
}

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (form.id) await updateMenu(form.id, form)
    else await createMenu(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: SysMenu) {
  await ElMessageBox.confirm(`确认删除菜单「${row.menuName}」？`, '提示', { type: 'warning' })
  await deleteMenu(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.header-row { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.page-title { font-size: 16px; }
</style>
