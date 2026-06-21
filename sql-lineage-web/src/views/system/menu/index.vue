<template>
  <AliListPage title="菜单管理" :embedded="embedded">
    <template #actions>
      <el-button v-hasPermi="['system:menu:add']" type="primary" @click="openDialog()">新增菜单</el-button>
    </template>
    <template #filter>
      <el-input
        v-model="keyword"
        placeholder="搜索菜单名称"
        clearable
        style="width: 220px"
        @keyup.enter="onSearch"
      />
      <el-select
        v-model="menuTypeFilter"
        placeholder="菜单类型"
        clearable
        style="width: 120px"
        @change="onSearch"
      >
        <el-option
          v-for="opt in MENU_MANAGE_TYPE_OPTIONS"
          :key="opt.value"
          :label="opt.label"
          :value="opt.value"
        />
      </el-select>
    </template>
    <template #filterActions>
      <el-button type="primary" @click="onSearch">查询</el-button>
    </template>

    <div
      ref="tableWrapRef"
      class="menu-table-wrap"
      @dragover.prevent="onTableDragOver"
      @dragleave="onTableDragLeave"
      @drop.prevent="onDrop"
    >
      <p v-if="dragId != null" class="menu-drag-hint">
        拖到<strong>目录</strong>行可变为子级；拖到同级行可调整顺序（排序号自动重算）
      </p>
      <TableScrollWrap v-slot="{ tableHeight }">
        <el-table
          ref="tableRef"
          v-loading="loading"
          :data="tableData"
          row-key="id"
          stripe
          size="small"
          style="width: 100%"
          :height="tableHeight"
          :tree-props="{ children: 'children' }"
          :row-class-name="dragRowClass"
        >
          <!-- 首列：树形 + 拖拽柄（柄位于展开图标左侧） -->
          <el-table-column
            prop="menuName"
            label="菜单名称"
            :min-width="COL_MIN.name"
            show-overflow-tooltip
            class-name="menu-name-col"
          >
            <template #default="{ row }">
              <span
                class="menu-drag-handle"
                :data-row-id="row.id"
                draggable="true"
                title="拖动排序或变更层级"
                @dragstart.stop="onDragStart($event, row)"
                @mousedown.stop
              >⠿</span>
              <span class="menu-name-text">{{ row.menuName }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="icon" label="图标" :width="COL.status" class-name="text-center">
            <template #default="{ row }">
              <el-tooltip v-if="row.icon" :content="row.icon" placement="top">
                <el-icon class="menu-table-icon">
                  <component :is="resolveElementPlusIcon(row.icon) || MenuFallbackIcon" />
                </el-icon>
              </el-tooltip>
              <span v-else class="menu-icon-empty">—</span>
            </template>
          </el-table-column>
          <el-table-column prop="orderNum" label="排序" :width="COL.seq" class-name="text-right" />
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

    <template #footer>
      <AppPagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="total"
        @change="loadData"
      />
    </template>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑菜单' : '新增菜单'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级菜单">
          <el-tree-select
            v-model="form.parentId"
            :data="menuTreeOptions"
            :props="{ label: 'menuName', value: 'id', children: 'children' }"
            check-strictly
            clearable
            placeholder="根目录"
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
          <ElementIconSelect v-model="form.icon" />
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
import { ref, reactive, onMounted, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Menu as MenuFallbackIcon } from '@element-plus/icons-vue'
import AliListPage from '@/components/layout/ali/AliListPage.vue'
import TableScrollWrap from '@/components/layout/TableScrollWrap.vue'
import TableActionMenu from '@/components/common/TableActionMenu.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import ElementIconSelect from '@/components/common/ElementIconSelect.vue'
import { COL, COL_MIN } from '@/shared/tableColumns'
import { hasPermi } from '@/shared/permission'
import { MENU_MANAGE_TYPE_OPTIONS } from '@/shared/enums/menuManageType'
import { MENU_MANAGE_PAGE_SIZE } from '@/shared/sidebarMenuIds'
import { resolveElementPlusIcon } from '@/shared/elementPlusIcons'
import {
  buildMenuOrderPatches,
  flattenMenuTree,
  isMenuDescendant,
  nextOrderNum,
  resolveDragSiblingOrder
} from '@/shared/menuDragOrder'
import { pageMenus, listMenuTree, createMenu, updateMenu, deleteMenu, type SysMenu } from '@/api/system'
import { useAuthStore } from '@/stores/auth'

defineProps({
  /** 嵌入权限管理 Hub 时隐藏页头 */
  embedded: { type: Boolean, default: false }
})

const authStore = useAuthStore()

const loading = ref(false)
const saving = ref(false)
const tableRef = ref(null)
const tableWrapRef = ref<HTMLElement | null>(null)
const tableData = ref<SysMenu[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(MENU_MANAGE_PAGE_SIZE)
const keyword = ref('')
const menuTypeFilter = ref('')
const menuTreeOptions = ref<SysMenu[]>([])
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const dragId = ref<number | null>(null)
const dropTargetId = ref<number | null>(null)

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
  return ({ M: '目录', C: '菜单' } as Record<string, string>)[type || ''] || type
}

/** 上级菜单选择器：仅展示目录节点 */
function filterDirectoryTree(nodes: SysMenu[]): SysMenu[] {
  return nodes
    .filter((node) => node.menuType === 'M')
    .map((node) => ({
      ...node,
      children: node.children?.length ? filterDirectoryTree(node.children) : undefined
    }))
}

async function refreshSidebarMenus() {
  await authStore.fetchRouters()
}

function onSearch() {
  pageNum.value = 1
  loadData()
}

async function loadMenuTreeOptions() {
  const tree = await listMenuTree()
  const directories = filterDirectoryTree(tree)
  menuTreeOptions.value = [{ id: 0, menuName: '根目录', menuType: 'M', children: directories }]
}

async function loadData() {
  loading.value = true
  try {
    const res = await pageMenus(pageNum.value, pageSize.value, keyword.value, '', menuTypeFilter.value)
    tableData.value = res.records
    total.value = res.total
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
  if (!row?.id) {
    void applyNextOrderNum(form.parentId ?? 0)
  }
}

/** 新增菜单时按同级自动计算排序号 */
async function applyNextOrderNum(parentId: number) {
  const tree = await listMenuTree()
  form.orderNum = nextOrderNum(parentId, flattenMenuTree(tree))
}

watch(
  () => form.parentId,
  (parentId) => {
    if (!dialogVisible.value || form.id) {
      return
    }
    void applyNextOrderNum(parentId ?? 0)
  }
)

async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload: Partial<SysMenu> = {
      ...form,
      visible: form.status === 'ACTIVE'
    }
    if (form.id) await updateMenu(form.id, payload)
    else await createMenu(payload as SysMenu)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await loadMenuTreeOptions()
    await refreshSidebarMenus()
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
  await loadMenuTreeOptions()
  await refreshSidebarMenus()
  loadData()
}

/* ── 拖拽排序 / 层级（排序号自动重算） ── */

function dragRowClass({ row }: { row: SysMenu }) {
  const classes = ['menu-table-row']
  if (dragId.value === row.id) {
    classes.push('menu-dragging')
  }
  if (dropTargetId.value === row.id && dragId.value !== row.id) {
    classes.push('menu-drop-target')
  }
  return classes.join(' ')
}

/** 从 DOM 行解析菜单 ID（data-row-id 挂在拖拽柄上） */
function resolveRowIdFromEvent(event: DragEvent): number | null {
  const tr = (event.target as HTMLElement | null)?.closest('tr.el-table__row')
  if (!tr) return null
  const handle = tr.querySelector('.menu-drag-handle')
  const raw = handle?.getAttribute('data-row-id')
  if (!raw) return null
  const id = Number(raw)
  return Number.isFinite(id) && id > 0 ? id : null
}

function onDragStart(event: DragEvent, row: SysMenu) {
  dragId.value = row.id ?? null
  event.dataTransfer?.setData('text/plain', String(row.id))
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
  }
}

function onTableDragOver(event: DragEvent) {
  if (dragId.value == null) return
  const targetId = resolveRowIdFromEvent(event)
  dropTargetId.value = targetId
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = 'move'
  }
}

function onTableDragLeave(event: DragEvent) {
  const wrap = tableWrapRef.value
  if (!wrap) return
  const related = event.relatedTarget as Node | null
  if (related && wrap.contains(related)) return
  dropTargetId.value = null
}

async function onDrop(event: DragEvent) {
  const targetId = resolveRowIdFromEvent(event)
  dropTargetId.value = null

  if (dragId.value == null || !targetId || targetId === dragId.value) {
    dragId.value = null
    return
  }

  const fullTree = await listMenuTree()
  const all = flattenMenuTree(fullTree)
  const dragged = all.find((m) => m.id === dragId.value)
  const target = all.find((m) => m.id === targetId)
  if (!dragged || !target) {
    dragId.value = null
    return
  }

  if (isMenuDescendant(dragged.id!, target.id!, all)) {
    ElMessage.warning('不能移动到自身或子节点下')
    dragId.value = null
    return
  }

  const resolved = resolveDragSiblingOrder(dragged, target, all)
  if (!resolved) {
    dragId.value = null
    return
  }

  const patches = buildMenuOrderPatches(dragged, resolved.newParentId, resolved.siblings, all)

  saving.value = true
  try {
    for (const patch of patches) {
      const body: Partial<SysMenu> = { orderNum: patch.orderNum }
      if (patch.parentId != null) {
        body.parentId = patch.parentId
      }
      await updateMenu(patch.id, body)
    }
    ElMessage.success('层级与排序已自动保存')
    await refreshSidebarMenus()
    await loadMenuTreeOptions()
    loadData()
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
    dragId.value = null
  }
}

onMounted(() => {
  loadMenuTreeOptions()
  loadData()
})
</script>

<style scoped>
.menu-table-wrap {
  flex: 1;
  min-height: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.menu-table-wrap :deep(.table-scroll-wrap) {
  flex: 1;
  min-height: 0;
}

.menu-drag-hint {
  margin: 0;
  font-size: var(--font-hint, 12px);
  color: var(--color-text-muted, #909399);
  flex-shrink: 0;
}

:deep(.menu-name-col .cell) {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 4px;
}

:deep(.menu-name-col .menu-drag-handle) {
  order: -2;
  flex-shrink: 0;
}

:deep(.menu-name-col .el-table__indent) {
  order: -1;
  flex-shrink: 0;
}

:deep(.menu-name-col .el-table__expand-icon),
:deep(.menu-name-col .el-table__placeholder) {
  order: 0;
  flex-shrink: 0;
}

:deep(.menu-name-col .menu-name-text) {
  order: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}

.menu-drag-handle {
  cursor: grab;
  font-size: 18px;
  line-height: 1;
  color: var(--color-text-muted, #909399);
  user-select: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: var(--radius-sm, 4px);
  transition: background-color 150ms var(--ease-out, cubic-bezier(0.16, 1, 0.3, 1)),
    color 150ms var(--ease-out, cubic-bezier(0.16, 1, 0.3, 1));
}

.menu-drag-handle:hover {
  background: rgba(64, 158, 255, 0.08);
  color: var(--el-color-primary);
}

.menu-drag-handle:active {
  cursor: grabbing;
}

:deep(.el-table__expand-icon) {
  width: 16px;
  height: 16px;
  margin-right: 4px;
  vertical-align: middle;
}

:deep(.el-table__expand-icon .el-icon) {
  font-size: 12px;
}

:deep(.el-table__placeholder) {
  display: inline-block;
  width: 16px;
  margin-right: 4px;
}

:deep(.menu-dragging) {
  opacity: 0.45;
}

:deep(.menu-drop-target) {
  background-color: rgba(64, 158, 255, 0.08) !important;
}

:deep(.menu-drop-target td) {
  border-top: 2px solid var(--el-color-primary);
}

@media (prefers-reduced-motion: reduce) {
  .menu-drag-handle {
    transition: none;
  }
}

.menu-table-icon {
  font-size: 18px;
  color: var(--color-text-secondary, #606266);
  vertical-align: middle;
}

.menu-icon-empty {
  color: var(--color-text-muted, #909399);
}
</style>
