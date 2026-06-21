<template>
  <AliFormPanel
    title="表格行为"
    description="配置各列表页的列顺序、列宽、表格尺寸、枚举展示与搜索框触发方式。保存后全站生效。"
  >
    <el-form label-width="120px" label-position="left">
      <el-form-item label="目标页面">
        <el-select v-model="selectedPageKey" style="width: 220px" @change="onPageChange">
          <el-option
            v-for="opt in TABLE_PAGE_OPTIONS"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>

      <div class="ali-form-panel__section-title">表格尺寸</div>
      <el-form-item label="表格高度">
        <el-radio-group v-model="localConfig.tableHeightMode">
          <el-radio value="fill">填满内容区</el-radio>
          <el-radio value="fixed">固定高度</el-radio>
        </el-radio-group>
        <el-input-number
          v-if="localConfig.tableHeightMode === 'fixed'"
          v-model="localConfig.tableHeight"
          :min="240"
          :max="1200"
          :step="20"
          style="margin-left: 12px; width: 140px"
        />
      </el-form-item>
      <el-form-item label="表格宽度">
        <el-radio-group v-model="localConfig.tableWidthMode">
          <el-radio value="full">100% 铺满</el-radio>
          <el-radio value="content">按内容</el-radio>
          <el-radio value="fixed">固定宽度</el-radio>
        </el-radio-group>
        <el-input-number
          v-if="localConfig.tableWidthMode === 'fixed'"
          v-model="localConfig.tableWidth"
          :min="640"
          :max="2400"
          :step="40"
          style="margin-left: 12px; width: 140px"
        />
      </el-form-item>
      <el-form-item label="搜索框行为">
        <el-select v-model="localConfig.searchMode" style="width: 200px">
          <el-option
            v-for="opt in TABLE_SEARCH_MODE_OPTIONS"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>

      <div class="ali-form-panel__section-title">
        列配置
        <span class="table-behavior-hint">拖动左侧手柄调整顺序</span>
      </div>

      <div class="table-behavior-columns">
        <div
          v-for="(col, index) in localConfig.columns"
          :key="col.key"
          class="table-behavior-column"
          draggable="true"
          @dragstart="onDragStart(index)"
          @dragover.prevent
          @drop="onDrop(index)"
        >
          <span class="table-behavior-column__handle" aria-hidden="true">⋮⋮</span>
          <el-checkbox v-model="col.visible">{{ col.label }}</el-checkbox>
          <el-input v-model="col.label" size="small" style="width: 120px" />
          <el-input-number
            v-if="col.minWidth == null"
            v-model="col.width"
            size="small"
            :min="48"
            :max="600"
            :step="4"
            style="width: 110px"
            placeholder="列宽"
          />
          <el-input-number
            v-else
            v-model="col.minWidth"
            size="small"
            :min="80"
            :max="800"
            :step="8"
            style="width: 110px"
            placeholder="最小宽"
          />
          <el-select v-model="col.format" size="small" style="width: 100px">
            <el-option
              v-for="opt in TABLE_COLUMN_FORMAT_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
          <el-select
            v-if="col.format === 'enum' || col.format === 'tag'"
            v-model="col.enumDisplay"
            size="small"
            style="width: 110px"
          >
            <el-option
              v-for="opt in ENUM_DISPLAY_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </div>
      </div>

      <el-form-item class="table-behavior-actions">
        <el-button type="primary" :loading="saving" @click="saveConfig">保存配置</el-button>
        <el-button @click="resetPage">恢复本页默认</el-button>
      </el-form-item>
    </el-form>
  </AliFormPanel>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import AliFormPanel from '../../../components/layout/ali/AliFormPanel.vue'
import { useAnalysisStore } from '../../../stores/analysisStore'
import {
  TABLE_PAGE_OPTIONS,
  TABLE_COLUMN_FORMAT_OPTIONS,
  ENUM_DISPLAY_OPTIONS,
  TABLE_SEARCH_MODE_OPTIONS,
  TablePageKey,
  createDefaultTableBehaviorConfig,
  getTablePageBehavior,
  type TablePageBehavior
} from '../../../shared/tableBehavior'

const analysisStore = useAnalysisStore()
const saving = ref(false)
const selectedPageKey = ref<TablePageKey>(TablePageKey.LINEAGE)
const dragFromIndex = ref<number | null>(null)

/** 本地可变副本（避免 computed 只读限制） */
const localConfig = reactive<TablePageBehavior>(
  clonePage(getTablePageBehavior(analysisStore.tableBehaviorConfig, selectedPageKey.value))
)

function clonePage(page: TablePageBehavior): TablePageBehavior {
  return JSON.parse(JSON.stringify(page)) as TablePageBehavior
}

/** 从 Store 同步到本地 */
function syncFromStore() {
  const src = getTablePageBehavior(analysisStore.tableBehaviorConfig, selectedPageKey.value)
  Object.assign(localConfig, clonePage(src))
}

/** 从本地同步回 Store */
function syncToStore() {
  analysisStore.tableBehaviorConfig.pages[selectedPageKey.value] = clonePage(localConfig)
}

/** 确保 Store 中存在该页配置 */
function ensurePageInStore() {
  if (!analysisStore.tableBehaviorConfig.pages[selectedPageKey.value]) {
    analysisStore.tableBehaviorConfig.pages[selectedPageKey.value] = clonePage(
      createDefaultTableBehaviorConfig().pages[selectedPageKey.value]
    )
  }
}

function onPageChange() {
  ensurePageInStore()
  syncFromStore()
}

function onDragStart(index: number) {
  dragFromIndex.value = index
}

function onDrop(index: number) {
  if (dragFromIndex.value == null || dragFromIndex.value === index) {
    return
  }
  const cols = [...localConfig.columns]
  const [moved] = cols.splice(dragFromIndex.value, 1)
  cols.splice(index, 0, moved)
  localConfig.columns = cols
  dragFromIndex.value = null
}

function resetPage() {
  const defaults = createDefaultTableBehaviorConfig().pages[selectedPageKey.value]
  Object.assign(localConfig, clonePage(defaults))
}

async function saveConfig() {
  saving.value = true
  try {
    syncToStore()
    await analysisStore.saveTableBehaviorConfig()
    ElMessage.success('表格行为配置已保存')
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.table-behavior-hint {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
  color: var(--color-text-secondary);
}

.table-behavior-columns {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 16px;
}

.table-behavior-column {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 12px;
  background: #f5f6f8;
  border-radius: var(--radius-md, 6px);
  cursor: grab;
}

.table-behavior-column__handle {
  color: var(--color-text-muted);
  font-size: 14px;
  user-select: none;
}

.table-behavior-actions {
  margin-top: 8px;
}
</style>
