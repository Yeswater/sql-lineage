<template>
  <AliFormPanel
    title="解析引擎"
    description="分析模式、解析器选型与 Sidecar 连接，变更后立即作用于新建分析任务。"
  >
    <el-form label-width="120px" label-position="left">
      <el-form-item label="分析模式">
        <el-select v-model="analyzeMode" style="width: 280px">
          <el-option label="AI 仅模式" value="AI_ONLY" />
          <el-option label="传统解析器仅模式" value="PARSER_ONLY" />
          <el-option label="混合模式（推荐）" value="HYBRID" />
          <el-option label="自动路由（按 SQL 复杂度）" value="AUTO" />
        </el-select>
        <AliFieldHint :text="desc('analyze_mode')" />
      </el-form-item>
      <el-form-item label="AI 增强">
        <el-switch v-model="enableAiEnhance" />
        <AliFieldHint :text="desc('enable_ai_enhance')" />
      </el-form-item>
      <el-form-item label="解析引擎">
        <el-radio-group v-model="parseEngine" @change="onEngineChange">
          <el-radio-button value="jSqlParser">JSqlParser</el-radio-button>
          <el-radio-button value="sqlGlot">SQLGlot（推荐）</el-radio-button>
          <el-radio-button value="auto">自动选择</el-radio-button>
        </el-radio-group>
        <AliFieldHint :text="desc('parse_engine')" />
      </el-form-item>

      <template v-if="parseEngine === 'jSqlParser'">
        <el-form-item label="引擎类型">
          <el-tag type="info" effect="plain">内置解析器（无需连接）</el-tag>
        </el-form-item>
        <el-form-item label="支持方言数">
          <el-tag type="primary" effect="plain">{{ jSqlParserDialects.length }} 种</el-tag>
        </el-form-item>
        <el-form-item label="方言列表">
          <div class="dialect-tags">
            <el-tag v-for="dialect in jSqlParserDialects" :key="dialect" size="small" effect="plain">
              {{ dialect }}
            </el-tag>
          </div>
        </el-form-item>
      </template>

      <template v-if="parseEngine === 'sqlGlot'">
        <el-form-item label="引擎类型">
          <el-tag type="warning" effect="plain">Sidecar 远程服务</el-tag>
        </el-form-item>
        <el-form-item label="Sidecar 状态">
          <SidecarStatusTag
            :connected="sidecarConnected"
            :latency="sidecarLatency"
            :version="sidecarVersion"
            mode="sqlglot"
          />
        </el-form-item>
        <el-form-item label="支持方言数">
          <el-tag type="primary" effect="plain">{{ sidecarDialectCount || '?' }} 种</el-tag>
        </el-form-item>
        <el-form-item label="方言列表">
          <div class="dialect-tags">
            <el-tag v-for="dialect in sqlGlotDialects" :key="dialect" size="small" effect="plain">
              {{ dialect }}
            </el-tag>
          </div>
        </el-form-item>
        <el-form-item label="">
          <el-button type="primary" :loading="checking" @click="handleTestConnection">
            {{ checking ? '检查中...' : '测试连接' }}
          </el-button>
        </el-form-item>
      </template>

      <template v-if="parseEngine === 'auto'">
        <el-form-item label="引擎类型">
          <el-tag type="success" effect="plain">智能切换（JSqlParser + SQLGlot）</el-tag>
        </el-form-item>
        <el-form-item label="Sidecar 状态">
          <SidecarStatusTag
            :connected="sidecarConnected"
            :latency="sidecarLatency"
            :version="sidecarVersion"
            mode="auto"
          />
        </el-form-item>
        <el-form-item label="支持方言数">
          <el-tag type="primary" effect="plain">{{ (sidecarDialectCount || 6) + jSqlParserDialects.length }} 种（联合）</el-tag>
        </el-form-item>
        <el-form-item label="">
          <el-button type="primary" :loading="checking" @click="handleTestConnection">
            {{ checking ? '检查中...' : '测试 Sidecar 连接' }}
          </el-button>
        </el-form-item>
      </template>
    </el-form>
  </AliFormPanel>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import AliFieldHint from '../../components/layout/ali/AliFieldHint.vue'
import { useAnalysisStore } from '../../stores/analysisStore'
import { useSettingsConfigDesc } from '../../composables/useSettingsConfigDesc'
import { getSidecarStatus } from '../../api/system'
import SidecarStatusTag from './SidecarStatusTag.vue'

const analysisStore = useAnalysisStore()
const { desc } = useSettingsConfigDesc()

const analyzeMode = computed({
  get: () => analysisStore.analyzeMode,
  set: (v) => analysisStore.setAnalyzeMode(v)
})
const enableAiEnhance = computed({
  get: () => analysisStore.enableAiEnhance,
  set: (v) => analysisStore.setEnableAiEnhance(v)
})
const parseEngine = computed({
  get: () => analysisStore.parseEngine,
  set: (v) => analysisStore.setParseEngine(v)
})

const sidecarConnected = ref(false)
const sidecarVersion = ref('')
const sidecarDialectCount = ref(0)
const sidecarLatency = ref('-')
const checking = ref(false)

const jSqlParserDialects = [
  'PostgreSQL', 'MySQL', 'Oracle', 'SQL Server', 'H2', 'HSQLDB'
]

const sqlGlotDialects = ref([
  'PostgreSQL', 'MySQL', 'SparkSQL', 'BigQuery', 'Hive',
  'Trino', 'Presto', 'ClickHouse', 'DuckDB', 'Snowflake',
  'SQLite', 'MSSQL', 'Oracle', 'Redshift', 'StarRocks',
  'Doris', 'Greenplum', 'Pinot', 'N1QL', 'Tableau',
  'Exasol', 'Vertica', 'SingleStore', 'Teradata', 'Materialize',
  'Athena', 'Databricks', 'RisingWave', 'CrateDB', 'ClickHouse'
])

function onEngineChange() {
  if (parseEngine.value === 'sqlGlot' || parseEngine.value === 'auto') {
    checkSidecarStatus()
  }
}

async function checkSidecarStatus() {
  checking.value = true
  try {
    const data = await getSidecarStatus()
    sidecarConnected.value = data.connected
    sidecarVersion.value = data.version || ''
    sidecarDialectCount.value = data.dialectCount || 0
    sidecarLatency.value = data.latencyMs > 0 ? `${data.latencyMs}ms` : '-'
  } catch {
    sidecarConnected.value = false
  } finally {
    checking.value = false
  }
}

async function handleTestConnection() {
  checking.value = true
  try {
    const data = await getSidecarStatus()
    if (data.connected) {
      sidecarConnected.value = true
      sidecarVersion.value = data.version || ''
      sidecarDialectCount.value = data.dialectCount || 0
      sidecarLatency.value = data.latencyMs > 0 ? `${data.latencyMs}ms` : '-'
      ElMessage.success(`SQLGlot Sidecar 已连接（版本 ${data.version || 'unknown'}，${data.dialectCount || 0} 种方言，延迟 ${data.latencyMs || '?'}ms）`)
    } else {
      sidecarConnected.value = false
      ElMessage.warning('Sidecar 未连接，请确保 SQLGlot Sidecar 服务已启动（默认端口 8081）')
    }
  } catch {
    sidecarConnected.value = false
    ElMessage.error('检查 Sidecar 连接失败，请确认网络和后端服务正常')
  } finally {
    checking.value = false
  }
}

onMounted(() => {
  if (parseEngine.value === 'sqlGlot' || parseEngine.value === 'auto') {
    checkSidecarStatus()
  }
})
</script>

<style scoped>
@import './settings-shared.css';
</style>
