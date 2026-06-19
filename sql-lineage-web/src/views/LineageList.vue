<template>
  <div class="page-container">
    <el-card shadow="never">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <div style="display: flex; align-items: center; gap: 12px">
            <span><strong>分析历史</strong></span>
            <ModeSelector v-model="entryMode" @change="onEntryModeChange" />
            <el-select v-if="entryMode === 'SQL'" v-model="analyzeMode" size="small" style="width: 120px">
              <el-option label="混合模式" value="HYBRID" />
              <el-option label="仅解析器" value="PARSER_ONLY" />
              <el-option label="仅 AI" value="AI_ONLY" />
            </el-select>
            <el-switch v-if="entryMode === 'SQL'" v-model="enableAiEnhance" active-text="AI增强" inactive-text="" size="small" />
          </div>
          <div style="display: flex; gap: 8px">
            <el-button @click="showImportDialog = true">
              <el-icon><Upload /></el-icon> 导入 Excel
            </el-button>
            <el-button @click="showJsonImportDialog = true">
              <el-icon><Upload /></el-icon> 导入 JSON
            </el-button>
            <el-button type="primary" @click="showDialog = true">
              <el-icon><Plus /></el-icon> 新分析
            </el-button>
          </div>
        </div>
      </template>

      <el-table :data="analyses" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="SQL 预览" min-width="400">
          <template #default="{ row }">
            <div class="sql-preview">{{ row.originalSql?.substring(0, 120) }}...</div>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="摘要" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createdAt) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="$router.push(`/analyses/${row.id}`)">
              <el-icon><View /></el-icon> 查看
            </el-button>
            <el-popconfirm title="确认删除此分析记录？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button size="small" type="danger" link>
                  <el-icon><Delete /></el-icon> 删除
                </el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div style="display: flex; justify-content: center; margin-top: 20px">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchData"
          @current-change="fetchData"
        />
      </div>

      <div v-if="!total && !loading" style="text-align: center; padding: 60px 0">
        <el-empty description="暂无分析记录，点击右上角开始新分析" />
      </div>
    </el-card>

    <!-- New SQL Analysis Dialog -->
    <el-dialog v-model="showDialog" title="SQL 血缘分析" width="700px">
      <el-input
        v-model="newSql"
        type="textarea"
        :rows="10"
        placeholder="请输入 SQL 语句..."
        style="margin-bottom: 16px"
      />
      <div v-if="analysisResult" style="margin-top: 12px">
        <el-divider />
        <h4>分析结果</h4>
        <p><strong>摘要：</strong>{{ analysisResult.summary }}</p>
        <p v-if="analysisResult.sourceTables?.length">
          <strong>源表：</strong>
          <el-tag v-for="t in analysisResult.sourceTables" :key="t.tableName" size="small" style="margin: 0 4px 4px 0">
            {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
          </el-tag>
        </p>
        <p v-if="analysisResult.targetTables?.length">
          <strong>目标表：</strong>
          <el-tag v-for="t in analysisResult.targetTables" :key="t.tableName" type="success" size="small" style="margin: 0 4px 4px 0">
            {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
          </el-tag>
        </p>
      </div>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" :loading="analyzing" @click="handleAnalyze">
          {{ analyzing ? '分析中...' : '开始分析' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- Stored Procedure Analysis Dialog -->
    <el-dialog v-model="showProcDialog" title="存储过程血缘分析" width="800px" @closed="resetProc">
      <el-input
        v-model="newProcedureText"
        type="textarea"
        :rows="12"
        placeholder="请输入存储过程 SQL 语句（如 CREATE OR REPLACE FUNCTION ...）"
        style="margin-bottom: 16px"
      />
      <div v-if="procError" style="margin-bottom: 12px">
        <el-alert :title="procError" type="error" show-icon :closable="false" />
      </div>
      <ProcResultPanel v-if="procResult" :data="procResult" />
      <template #footer>
        <el-button @click="showProcDialog = false">取消</el-button>
        <el-button type="primary" :loading="procAnalyzing" @click="handleProcedureAnalyze">
          {{ procAnalyzing ? '分析中...' : '开始分析' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- Excel Import Dialog -->
    <el-dialog v-model="showImportDialog" title="导入 Excel" width="750px" @closed="resetImport">
      <el-form label-width="100px">
        <el-form-item label="Excel 文件" required>
          <el-upload
            ref="uploadRef"
            :auto-upload="false"
            :limit="1"
            accept=".xlsx,.xls"
            :on-change="handleFileChange"
            :on-exceed="() => ElMessage.warning('仅支持单个文件')"
          >
            <el-button type="primary">
              <el-icon><FolderOpened /></el-icon> 选择文件
            </el-button>
            <template #tip>
              <span style="font-size: 12px; color: #999; margin-left: 8px">仅支持 .xlsx / .xls</span>
            </template>
          </el-upload>
        </el-form-item>
        <el-form-item label="表名">
          <el-input v-model="importTableName" placeholder="import_table" />
        </el-form-item>
        <el-form-item label="Sheet 名">
          <el-input v-model="importSheetName" placeholder="默认第一个 Sheet" />
        </el-form-item>
        <el-form-item label="Sheet 索引">
          <el-input-number v-model="importSheetIndex" :min="0" :disabled="!!importSheetName" />
        </el-form-item>
      </el-form>

      <!-- 导入结果 -->
      <template v-if="importResult">
        <el-divider />
        <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px">
          <h4 style="margin: 0">导入结果</h4>
          <el-button
            v-if="importResult.taskId"
            size="small"
            type="primary"
            @click="router.push('/flow-tracking')"
          >
            查看流程跟踪
          </el-button>
        </div>

        <!-- 解析元信息 -->
        <el-card shadow="never" style="margin-bottom: 12px">
          <template #header><strong>解析元信息</strong></template>
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="总行数">{{ importResult.excelResult?.totalRows ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="SQL 数量">{{ importResult.excelResult?.sqlStatements?.length ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="错误数">{{ importResult.excelResult?.errors?.length ?? 0 }}</el-descriptions-item>
            <el-descriptions-item label="血缘摘要">{{ lineageSummary }}</el-descriptions-item>
            <el-descriptions-item label="任务 ID" v-if="importResult.taskId">
              <el-tag size="small" type="info">{{ importResult.taskId }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </el-card>

        <!-- 表节点概览 -->
        <el-card shadow="never" style="margin-bottom: 12px" v-if="importResult.lineageResult">
          <template #header><strong>血缘分析结果</strong></template>
          <p><strong>摘要：</strong>{{ importResult.lineageResult.summary }}</p>
          <p v-if="importResult.lineageResult.sourceTables?.length">
            <strong>源表：</strong>
            <el-tag v-for="t in importResult.lineageResult.sourceTables" :key="t.tableName" size="small" style="margin: 0 4px 4px 0">
              {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
            </el-tag>
          </p>
          <p v-if="importResult.lineageResult.targetTables?.length">
            <strong>目标表：</strong>
            <el-tag v-for="t in importResult.lineageResult.targetTables" :key="t.tableName" type="success" size="small" style="margin: 0 4px 4px 0">
              {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
            </el-tag>
          </p>
          <p v-if="lineageColumns.length">
            <strong>列可选项：</strong>
            <el-tag
              v-for="col in lineageColumns" :key="col"
              size="small"
              type="info"
              style="margin: 0 4px 4px 0"
            >
              {{ col }}
            </el-tag>
          </p>
        </el-card>

        <!-- 错误列表 -->
        <el-alert
          v-if="importResult.excelResult?.errors?.length"
          :title="`解析过程中存在 ${importResult.excelResult.errors.length} 个错误`"
          type="warning"
          show-icon
          :description="importResult.excelResult.errors.join('; ')"
          style="margin-bottom: 12px"
        />

        <el-button type="primary" @click="showImportDialog = false" style="float: right">
          完成
        </el-button>
      </template>

      <template #footer v-if="!importResult">
        <el-button @click="showImportDialog = false">取消</el-button>
        <el-button type="primary" :loading="importing" :disabled="!importFile" @click="handleImport">
          {{ importing ? '导入中...' : '开始导入' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- JSON Import Dialog -->
    <JsonImportDialog v-model:visible="showJsonImportDialog" @imported="fetchData" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, View, Delete, Upload, FolderOpened } from '@element-plus/icons-vue'
import { listAnalyses, deleteAnalysis, analyzeSql, analyzeProcedure, importExcelLineage } from '../api/lineage'
import { useAnalysisStore } from '../stores/analysisStore'
import { ElMessage } from 'element-plus'
import JsonImportDialog from '../components/json/JsonImportDialog.vue'
import ModeSelector from '../components/ModeSelector.vue'
import ProcResultPanel from '../components/ProcResultPanel.vue'

const router = useRouter()
const analysisStore = useAnalysisStore()

const analyzeMode = computed({
  get: () => analysisStore.analyzeMode,
  set: (v) => analysisStore.setAnalyzeMode(v)
})
const enableAiEnhance = computed({
  get: () => analysisStore.enableAiEnhance,
  set: (v) => analysisStore.enableAiEnhance = v
})

// 分析入口模式：SQL / 存储过程
const entryMode = ref('SQL')

function onEntryModeChange(val) {
  if (val === 'PROCEDURE') {
    showProcDialog.value = true
  } else {
    showDialog.value = true
  }
}

// 加载状态带超时保护：若请求卡死，超时后自动关闭加载
const loading = ref(true)
let loadingTimeout = null

const analyses = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)

// SQL 分析
const showDialog = ref(false)
const newSql = ref('')
const analyzing = ref(false)
const analysisResult = ref(null)

// 存储过程分析
const showProcDialog = ref(false)
const newProcedureText = ref('')
const procAnalyzing = ref(false)
const procResult = ref(null)
const procError = ref('')

// Excel 导入
const showImportDialog = ref(false)
const importFile = ref(null)
const importTableName = ref('import_table')
const importSheetName = ref('')
const importSheetIndex = ref(0)
const importing = ref(false)
const importResult = ref(null)

// JSON 导入
const showJsonImportDialog = ref(false)

/**
 * 列可选项：从血缘分析结果的源表/目标表中提取所有不重复列
 */
const lineageColumns = computed(() => {
  if (!importResult.value?.lineageResult) return []
  const { sourceTables, targetTables } = importResult.value.lineageResult
  const cols = new Set()
  ;[...(sourceTables || []), ...(targetTables || [])].forEach((t) => {
    ;(t.columns || []).forEach((c) => cols.add(`${t.tableName}.${c}`))
  })
  return [...cols].sort()
})

/**
 * 血缘摘要
 */
const lineageSummary = computed(() => {
  return importResult.value?.lineageResult?.summary || '未分析'
})

function formatTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '-'
}

/**
 * 带超时保护的数据加载
 * - 15 秒超时自动关闭 loading，防止因请求卡死导致页面一直转圈
 * - 前后端 page 参数统一使用 1-indexed
 */
async function fetchData() {
  loading.value = true
  // 超时保护：15 秒后自动停止 loading，避免一直转圈
  if (loadingTimeout) clearTimeout(loadingTimeout)
  loadingTimeout = setTimeout(() => {
    loading.value = false
    ElMessage.warning('请求超时，请检查后端服务是否正常运行')
  }, 15000)

  try {
    const res = await listAnalyses(currentPage.value, pageSize.value)
    if (res && res.data) {
      analyses.value = res.data.records || []
      total.value = res.data.total || 0
    } else {
      analyses.value = []
      total.value = 0
    }
  } catch (e) {
    console.error('[fetchData] 加载分析历史失败:', e)
    analyses.value = []
    total.value = 0
  } finally {
    clearTimeout(loadingTimeout)
    loadingTimeout = null
    loading.value = false
  }
}

async function handleDelete(id) {
  try {
    await deleteAnalysis(id)
    ElMessage.success('已删除')
    fetchData()
  } catch (e) {
  }
}

async function handleAnalyze() {
  if (!newSql.value.trim()) {
    ElMessage.warning('请输入 SQL 语句')
    return
  }
  analyzing.value = true
  analysisResult.value = null
  try {
    const res = await analyzeSql(newSql.value)
    analysisResult.value = res.data
    analysisStore.setAnalyzeMode(analyzeMode.value)
    ElMessage.success('分析完成，已保存到数据库')
    fetchData()
  } catch (e) {
  } finally {
    analyzing.value = false
  }
}

// ---------- 存储过程分析 ----------

async function handleProcedureAnalyze() {
  if (!newProcedureText.value.trim()) {
    ElMessage.warning('请输入存储过程文本')
    return
  }
  procAnalyzing.value = true
  procResult.value = null
  procError.value = ''
  try {
    const res = await analyzeProcedure(newProcedureText.value)
    procResult.value = res.data
    ElMessage.success('存储过程分析完成')
    fetchData()
  } catch (e) {
    procError.value = e.message || '存储过程分析请求失败'
  } finally {
    procAnalyzing.value = false
  }
}

function resetProc() {
  newProcedureText.value = ''
  procResult.value = null
  procError.value = ''
  entryMode.value = 'SQL'
}

// ---------- Excel 导入 ----------

function handleFileChange(file) {
  importFile.value = file.raw
}

function resetImport() {
  importFile.value = null
  importResult.value = null
  importing.value = false
  importTableName.value = 'import_table'
  importSheetName.value = ''
  importSheetIndex.value = 0
}

async function handleImport() {
  if (!importFile.value) {
    ElMessage.warning('请先选择 Excel 文件')
    return
  }

  importing.value = true
  importResult.value = null
  try {
    const res = await importExcelLineage(
      importFile.value,
      importTableName.value,
      importSheetName.value,
      importSheetName.value ? null : importSheetIndex.value
    )
    importResult.value = res.data
    ElMessage.success('Excel 已提交到异步队列，正在分析中')
    fetchData()
  } catch (e) {
    ElMessage.error('导入失败: ' + (e.message || '请求错误'))
  } finally {
    importing.value = false
  }
}

onMounted(() => {
  fetchData()
})

onBeforeUnmount(() => {
  if (loadingTimeout) clearTimeout(loadingTimeout)
  loadingTimeout = null
})
</script>

<style scoped>
.sql-preview {
  font-family: 'SF Mono', Monaco, monospace;
  font-size: 12px;
  color: #555;
  background: #f5f5f5;
  padding: 4px 8px;
  border-radius: 4px;
  line-height: 1.5;
  max-height: 48px;
  overflow: hidden;
}
</style>
