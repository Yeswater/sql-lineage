<!--
  JSON 导入对话框
  功能：上传 JSON → 树形路径选择器 → 数据预览 → 确认提交分析
-->
<template>
  <el-dialog v-model="visible" title="JSON 导入" width="820px" top="3vh" @closed="resetDialog" destroy-on-close>
    <!-- 步骤 1：上传文件 -->
    <div v-if="currentStep === 'upload'">
      <el-form label-width="100px">
        <el-form-item label="JSON 文件" required>
          <el-upload ref="uploadRef" :auto-upload="false" :limit="1" accept=".json"
            :on-change="handleFileChange"
            :on-exceed="() => ElMessage.warning('仅支持单个文件')">
            <el-button type="primary">
              <el-icon><FolderOpened /></el-icon> 选择文件
            </el-button>
            <template #tip>
              <span>仅支持 .json 文件</span>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
    </div>

    <!-- 步骤 2：选择路径 + 预览 -->
    <div v-if="currentStep === 'select'">
      <div style="margin-bottom: 12px; font-size: 13px; color: #606266">
        选择数据路径（点击左侧树节点，选择包含数据的数组作为数据源）
      </div>
      <div class="structure-panel">
        <div class="tree-section">
          <el-input v-model="pathFilter" placeholder="搜索路径..." size="small" clearable style="margin-bottom: 8px">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-tree ref="treeRef" :data="treeData" :props="treeProps" node-key="path"
            :highlight-current="true" :expand-on-click-node="true" default-expand-all
            :filter-node-method="filterTreeNode" @node-click="handleTreeNodeClick">
            <template #default="{ data }">
              <span :class="['tree-node-label', { 'selectable-array': data.selectable, 'non-selectable': !data.selectable }]"
                :title="data.path">
                <el-icon v-if="data.selectable" style="color: #409eff"><List /></el-icon>
                <el-icon v-if="!data.selectable && data.type === 'OBJECT'" style="color: #e6a23c"><Folder /></el-icon>
                <el-icon v-if="!data.selectable && data.type !== 'OBJECT'" style="color: #909399"><Document /></el-icon>
                {{ data.label }}
              </span>
            </template>
          </el-tree>
        </div>
        <div class="preview-section">
          <el-breadcrumb v-if="selectedPath" separator="›" style="margin-bottom: 10px; font-size: 13px">
            <el-breadcrumb-item v-for="(seg, idx) in breadcrumbSegments" :key="idx">
              {{ seg }}
            </el-breadcrumb-item>
          </el-breadcrumb>
          <div v-if="!selectedPath" style="color: #909399; font-size: 13px; margin-bottom: 10px">
            请在左侧选择一个数组路径
          </div>
          <div v-if="selectedNode" style="margin-bottom: 10px; font-size: 12px; color: #909399">
            <span style="color: #409eff; font-weight: bold">{{ selectedNode.path }}</span>
            · 共 {{ selectedNode.itemCount }} 条记录 · 字段：{{ selectedNode.sampleKeys?.join(', ') || '无' }}
          </div>
          <el-table v-if="previewRows.length" :data="previewRows" max-height="320" stripe size="small" border style="width: 100%">
            <el-table-column v-for="col in previewColumns" :key="col" :prop="col" :label="col" min-width="100" show-overflow-tooltip />
          </el-table>
          <el-empty v-if="!previewRows.length && selectedPath" description="该路径没有可预览的数据" />
          <el-empty v-if="!previewRows.length && !selectedPath" description="选择左侧路径以预览数据" />
        </div>
      </div>
      <el-divider />
      <el-form :model="config" label-width="80px" size="small">
        <el-form-item label="表名">
          <el-input v-model="config.tableName" placeholder="import_json_data" />
        </el-form-item>
        <el-form-item label="已选路径">
          <el-tag v-if="selectedPath" type="primary" closable @close="clearSelection">{{ selectedPath }}</el-tag>
          <span v-else style="color: #999">请先选择数据路径</span>
        </el-form-item>
        <el-form-item label="SQL 字段" v-if="showSqlFieldSelector">
          <el-select v-model="config.sqlTextField" placeholder="选择包含 SQL 的字段" style="width: 100%">
            <el-option
              v-for="field in sqlFieldOptions"
              :key="field"
              :label="field"
              :value="field"
            />
          </el-select>
          <div style="font-size: 11px; color: #909399; margin-top: 4px">
            选择包含完整 SQL 语句的字段，将直接提取 SQL 文本进行分析（而非转为 INSERT）
          </div>
        </el-form-item>
      </el-form>
    </div>

    <!-- 步骤 3：导入结果 -->
    <div v-if="currentStep === 'result' && importResult">
      <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px">
        <h4 style="margin: 0">导入结果</h4>
        <el-button v-if="importResult.taskId" size="small" type="primary" @click="router.push('/flow-tracking')">
          查看流程跟踪
        </el-button>
      </div>
      <el-card shadow="never" style="margin-bottom: 12px">
        <template #header><strong>解析元信息</strong></template>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="数据路径">{{ importResult.jsonResult?.selectedPath || '-' }}</el-descriptions-item>
          <el-descriptions-item label="总记录数">{{ importResult.jsonResult?.totalRows ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="SQL 数量">{{ importResult.jsonResult?.sqlStatements?.length ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="错误数">{{ importResult.jsonResult?.errors?.length ?? 0 }}</el-descriptions-item>
        </el-descriptions>
      </el-card>
      <el-alert v-if="importResult.jsonResult?.errors?.length" type="warning" show-icon
        :title="`解析错误 ${importResult.jsonResult.errors.length} 个`"
        :description="importResult.jsonResult.errors.join('; ')" style="margin-bottom: 12px" />
      <el-tag v-if="importResult.taskId" size="small" type="info" style="margin-bottom: 12px">
        任务 ID: {{ importResult.taskId }}
      </el-tag>
      <el-button type="primary" @click="handleDone">完成</el-button>
    </div>

    <!-- 加载遮罩 -->
    <div v-if="discovering" class="loading-overlay">
      <span>正在分析 JSON 结构...</span>
    </div>

    <!-- 统一的底部操作栏（作为 el-dialog 的直接子元素） -->
    <template #footer>
      <span v-if="currentStep === 'upload'">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="discovering" :disabled="!jsonFile" @click="handleDiscover">
          {{ discovering ? '分析结构中...' : '下一步' }}
        </el-button>
      </span>
      <span v-if="currentStep === 'select'">
        <el-button @click="currentStep = 'upload'">上一步</el-button>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="importing" :disabled="!selectedPath" @click="handleImport">
          {{ importing ? '导入中...' : '开始导入' }}
        </el-button>
      </span>
      <span v-if="currentStep === 'result' && importResult">
        <el-button @click="visible = false">关闭</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { useRouter } from 'vue-router'
import { FolderOpened, Search, List, Folder, Document, Loading } from '@element-plus/icons-vue'
import { discoverJsonStructure, importJsonLineage } from '../../api/lineage'
import { ElMessage } from 'element-plus'

const router = useRouter()
const visible = defineModel('visible', { type: Boolean, default: false })
const emit = defineEmits(['imported'])

const treeRef = ref(null)
const currentStep = ref('upload')
const jsonFile = ref(null)
const discovering = ref(false)
const structureResult = ref(null)
const selectedPath = ref('')
const selectedNode = ref(null)
const pathFilter = ref('')
const importing = ref(false)
const importResult = ref(null)
const config = ref({ tableName: 'import_json_data', sqlTextField: '' })

const treeData = computed(() => {
  if (!structureResult.value?.structureTree) return []
  return [structureResult.value.structureTree]
})

const treeProps = { children: 'children', label: 'label' }

const breadcrumbSegments = computed(() => {
  if (!selectedPath.value) return []
  return selectedPath.value.replace(/^\$\.?/, '').split('.').filter(Boolean)
})

const previewColumns = computed(() => selectedNode.value?.sampleKeys || [])
const previewRows = computed(() => selectedNode.value?.previewRows || [])

/** 是否显示 SQL 字段选择器：仅对象数组需用户指定哪个字段存有 SQL */
const showSqlFieldSelector = computed(() => {
  return selectedNode.value?.elementType === 'OBJECT'
})

/** SQL 字段选项：排除 id、index、_id 等非 SQL 字段 */
const sqlFieldOptions = computed(() => {
  if (!selectedNode.value?.sampleKeys) return []
  const exclude = new Set(['id', 'index', '_id', 'taskId', 'task_id', 'priority', 'status', 'createdAt', 'updatedAt'])
  return selectedNode.value.sampleKeys.filter(k => !exclude.has(k))
})

watch(pathFilter, (val) => { treeRef.value?.filter(val) })

function filterTreeNode(value, data) {
  if (!value) return true
  return data.path?.toLowerCase().includes(value.toLowerCase()) ||
    data.label?.toLowerCase().includes(value.toLowerCase())
}

function handleFileChange(file) { jsonFile.value = file.raw }

async function handleDiscover() {
  if (!jsonFile.value) { ElMessage.warning('请先选择 JSON 文件'); return }
  discovering.value = true
  structureResult.value = null
  selectedPath.value = ''
  selectedNode.value = null
  try {
    const res = await discoverJsonStructure(jsonFile.value)
    structureResult.value = res.data
    if (res.data.paths?.length === 1) {
      selectedPath.value = res.data.paths[0].path
      selectedNode.value = res.data.paths[0]
    }
    currentStep.value = 'select'
    ElMessage.success(`发现 ${res.data.totalSelectable || 0} 个可选数据源`)
  } catch (e) {
    ElMessage.error('结构分析失败: ' + (e.message || '请求错误'))
  } finally { discovering.value = false }
}

function handleTreeNodeClick(data) {
  if (data.selectable) {
    selectedPath.value = data.path
    selectedNode.value = data
  } else if (data.children?.length) {
    treeRef.value?.toggle(data)
  }
}

function clearSelection() {
  selectedPath.value = ''
  selectedNode.value = null
}

async function handleImport() {
  if (!jsonFile.value) { ElMessage.warning('文件已丢失，请重新上传'); currentStep.value = 'upload'; return }
  if (!selectedPath.value) { ElMessage.warning('请先选择一个数据路径'); return }
  importing.value = true
  importResult.value = null
  try {
    const res = await importJsonLineage(
      jsonFile.value,
      selectedPath.value,
      config.value.tableName,
      config.value.sqlTextField || ''
    )
    importResult.value = res.data
    currentStep.value = 'result'
    ElMessage.success('JSON 已提交到异步队列，正在分析中')
    emit('imported')
  } catch (e) {
    ElMessage.error('导入失败: ' + (e.message || '请求错误'))
  } finally { importing.value = false }
}

function handleDone() { visible.value = false }

function resetDialog() {
  currentStep.value = 'upload'
  jsonFile.value = null
  discovering.value = false
  structureResult.value = null
  selectedPath.value = ''
  selectedNode.value = null
  pathFilter.value = ''
  importing.value = false
  importResult.value = null
  config.value = { tableName: 'import_json_data', sqlTextField: '' }
}
</script>

<style scoped>
.structure-panel { display: flex; gap: 16px; min-height: 380px; }
.tree-section { width: 260px; flex-shrink: 0; border: 1px solid #e4e7ed; border-radius: 4px; padding: 8px; overflow-y: auto; max-height: 420px; background: #fafafa; }
.preview-section { flex: 1; min-width: 0; border: 1px solid #e4e7ed; border-radius: 4px; padding: 10px; overflow: auto; max-height: 420px; background: #fff; }
.tree-node-label { font-size: 13px; display: flex; align-items: center; gap: 4px; }
.selectable-array { color: #409eff; font-weight: 600; cursor: pointer; }
.non-selectable { color: #909399; }
.loading-overlay { padding: 40px; text-align: center; color: #409eff; }
:deep(.el-table__header-wrapper th) { font-weight: 600; background: #f5f7fa; }
</style>
