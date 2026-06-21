<template>
  <AliListPage title="菜单管理">
    <template #actions>
      <el-button v-hasPermi="['system:menu:add']" type="primary" @click="openDialog()">新增菜单</el-button>
    </template>
    <template #filter>
      <el-input
        v-model="keyword"
        placeholder="搜索菜单名称"
        clearable
        style="width: 220px"
        @keyup.enter="loadData"
      />
    </template>
    <template #filterActions>
      <el-button type="primary" @click="loadData">查询</el-button>
    </template>

    <div ref="tableWrapRef" class="menu-table-wrap" @dragover.prevent="onDragOver" @drop.prevent="onDrop">
      <TableScrollWrap>
        <el-table
          ref="tableRef"
          v-loading="loading"
          :data="filteredData"
          row-key="id"
          default-expand-all
          stripe
          size="small"
          style="width: 100%"
          :row-class-name="dragRowClass"
          @row-click="() => {}"
        >
          <el-table-column label="" width="40">
            <template #default="{ row }">
              <span
                class="menu-drag-handle"
                :draggable="true"
                :data-id="row.id"
                @dragstart.stop="onDragStart($event, row)"
              >⠿</span>
            </template>
          </el-table-column>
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
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <TableActionMenu v-bind="buildRowActions(row)" />
            </template>
          </el-table-column>
        </el-table>
      </TableScrollWrap>
    </div>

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
  </AliListPage>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import AliListPage from '../../../components/layout/ali/AliListPage.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import TableActionMenu from '../../../components/common/TableActionMenu.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { hasPermi } from '../../../shared/permission'
import { listMenuTree, createMenu, updateMenu, deleteMenu, type SysMenu } from '../../../api/system'

const loading = ref(false)
const saving = ref(false)
const tableRef = ref(null)
const tableWrapRef = ref<HTMLElement | null>(null)
const allTreeData = ref<SysMenu[]>([])
const keyword = ref('')
const menuTreeOptions = ref<SysMenu[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const dragId = ref<number | null>(null)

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

/** 按关键词过滤树（保留匹配节点及父级） */
const filteredData = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return allTreeData.value
  return filterTree(allTreeData.value, (node) =>
    node.menuName.toLowerCase().includes(kw)
  )
})

function filterTree(nodes: SysMenu[], predicate: (n: SysMenu) => boolean): SysMenu[] {
  return nodes
    .map((node) => {
      const children = node.children?.length
        ? filterTree(node.children, predicate)
        : undefined
      if (predicate(node) || (children && children.length > 0)) {
        return { ...node, children }
      }
      return null
    })
    .filter(Boolean) as SysMenu[]
}

function menuTypeLabel(type?: string) {
  return ({ M: '目录', C: '菜单', F: '按钮' } as Record<string, string>)[type || ''] || type
}

async function loadData() {
  loading.value = true
  try {
    const tree = await listMenuTree()
    allTreeData.value = tree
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

function buildRowActions(row: SysMenu) {
  const primary = hasPermi('system:menu:edit')
    ? { label: '编辑', onClick: () => openDialog(row) }
    : null
  const items = hasPermi('system:menu:remove')
    ? [{
        label: '删除',
        type: 'danger',
        confirm: `确认删除菜单「${row.menuName}」？`,
        onClick: () => handleDelete(row)
      }]
    : []
  return { primary, items }
}

async function handleDelete(row: SysMenu) {
  await deleteMenu(row.id!)
  ElMessage.success('删除成功')
  loadData()
}

/* ── 拖拽排序 ── */

function dragRowClass({ row }: { row: SysMenu }) {
  return dragId.value === row.id ? 'menu-dragging' : ''
}

/** 收集树中所有节点为 flat 列表 */
function flattenTree(nodes: SysMenu[]): SysMenu[] {
  const result: SysMenu[] = []
  function walk(list: SysMenu[]) {
    for (const node of list) {
      result.push(node)
      if (node.children?.length) walk(node.children)
    }
  }
  walk(nodes)
  return result
}

function onDragStart(event: DragEvent, row: SysMenu) {
  dragId.value = row.id
  event.dataTransfer?.setData('text/plain', String(row.id))
}

function onDragOver() {
  /* 阻止默认，容器可接收 drop */
}

function onDrop(event: DragEvent) {
  if (dragId.value == null) return
  const targetEl = (event.target as HTMLElement).closest('.el-table__row')
  if (!targetEl) return
  const targetId = Number(targetEl.getAttribute('data-row-key'))
  if (!targetId || targetId === dragId.value) {
    dragId.value = null
    return
  }

  const all = flattenTree(allTreeData.value)
  const dragged = all.find((m) => m.id === dragId.value)
  const target = all.find((m) => m.id === targetId)
  if (!dragged || !target) {
    dragId.value = null
    return
  }

  const siblings = all.filter(
    (m) => m.parentId === dragged.parentId && m.parentId === target.parentId
  )
  const group = siblings.length > 1 ? siblings : all.filter((m) => !m.parentId)
  const fromIdx = group.findIndex((m) => m.id === dragId.value)
  const toIdx = group.findIndex((m) => m.id === targetId)
  if (fromIdx < 0 || toIdx < 0) {
    dragId.value = null
    return
  }

  const [item] = group.splice(fromIdx, 1)
  group.splice(toIdx, 0, item)

  saving.value = true
  try {
    const updates = group.map((m, i) => ({
      id: m.id!,
      orderNum: (i + 1) * 1
    }))
    for (const u of updates) {
      await updateMenu(u.id, { orderNum: u.orderNum })
    }
    ElMessage.success('排序已保存')
    loadData()
  } catch {
    ElMessage.error('排序保存失败')
  } finally {
    saving.value = false
    dragId.value = null
  }
}

onMounted(loadData)
</script>

<style scoped>
.menu-table-wrap {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.menu-drag-handle {
  cursor: grab;
  font-size: 16px;
  color: var(--color-text-muted);
  user-select: none;
  display: inline-block;
  padding: 4px 0;
}

.menu-drag-handle:active {
  cursor: grabbing;
}

:deep(.menu-dragging) {
  opacity: 0.5;
}
</style>
