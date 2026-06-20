<template>
  <div class="page-container">
    <!-- 外观设置（新增） -->
    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header><strong>外观设置</strong></template>
      <el-form label-width="140px">
        <el-form-item label="主题模式">
          <el-switch
            v-model="isDark"
            active-text="暗色"
            inactive-text="亮色"
            @change="(val) => setTheme(val)"
          />
        </el-form-item>
        <el-form-item label="流程跟踪自动刷新">
          <el-switch v-model="flowTrackingAutoRefresh" active-text="开启" inactive-text="关闭" />
        </el-form-item>
        <el-collapse v-if="desc('flow_tracking_auto_refresh')" style="margin: -8px 0 0 140px">
          <el-collapse-item title="查看说明：流程跟踪自动刷新" name="flow_tracking_auto_refresh">
            <p class="config-desc">{{ desc('flow_tracking_auto_refresh') }}</p>
          </el-collapse-item>
        </el-collapse>

        <el-divider content-position="left">血缘图谱</el-divider>

        <el-form-item label="滚轮缩放">
          <el-switch
            v-model="lineageGraphWheelZoom"
            active-text="开启"
            inactive-text="关闭"
          />
        </el-form-item>
        <el-collapse v-if="desc('lineage_graph_wheel_zoom')" style="margin: -8px 0 0 140px">
          <el-collapse-item title="查看说明：滚轮缩放" name="lineage_graph_wheel_zoom">
            <p class="config-desc">{{ desc('lineage_graph_wheel_zoom') }}</p>
          </el-collapse-item>
        </el-collapse>

        <el-form-item label="缩放灵敏度">
          <div class="sensitivity-control">
            <el-slider
              v-model="lineageGraphWheelSensitivity"
              :min="sensitivityMin"
              :max="sensitivityMax"
              :step="0.1"
              show-input
              :format-tooltip="formatSensitivityTooltip"
            />
            <p class="sensitivity-hint">
              控制滚轮与工具栏 +/- 的缩放幅度；关闭滚轮缩放时仍作用于放大/缩小按钮
            </p>
          </div>
        </el-form-item>
        <el-collapse v-if="desc('lineage_graph_wheel_sensitivity')" style="margin: -8px 0 0 140px">
          <el-collapse-item title="查看说明：缩放灵敏度" name="lineage_graph_wheel_sensitivity">
            <p class="config-desc">{{ desc('lineage_graph_wheel_sensitivity') }}</p>
          </el-collapse-item>
        </el-collapse>
      </el-form>
    </el-card>

    <el-card shadow="never" style="margin-bottom: 16px">
      <template #header><strong>解析引擎配置</strong></template>
      <el-form label-width="140px">
        <el-form-item label="分析模式">
          <el-select v-model="analyzeMode" style="width: 280px">
            <el-option label="AI 仅模式" value="AI_ONLY" />
            <el-option label="传统解析器仅模式" value="PARSER_ONLY" />
            <el-option label="混合模式（推荐）" value="HYBRID" />
          </el-select>
        </el-form-item>
        <el-collapse v-if="desc('analyze_mode')" style="margin: -8px 0 16px 140px">
          <el-collapse-item title="查看说明：分析模式" name="analyze_mode">
            <p class="config-desc">{{ desc('analyze_mode') }}</p>
          </el-collapse-item>
        </el-collapse>

        <el-form-item label="AI 增强">
          <el-switch v-model="enableAiEnhance" />
        </el-form-item>
        <el-collapse v-if="desc('enable_ai_enhance')" style="margin: -8px 0 16px 140px">
          <el-collapse-item title="查看说明：AI 增强" name="enable_ai_enhance">
            <p class="config-desc">{{ desc('enable_ai_enhance') }}</p>
          </el-collapse-item>
        </el-collapse>

        <el-form-item label="解析引擎">
          <el-radio-group v-model="parseEngine" @change="onEngineChange">
            <el-radio-button value="jSqlParser">JSqlParser</el-radio-button>
            <el-radio-button value="sqlGlot">SQLGlot（推荐）</el-radio-button>
            <el-radio-button value="auto">自动选择</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-collapse v-if="desc('parse_engine')" style="margin: -8px 0 16px 140px">
          <el-collapse-item title="查看说明：解析引擎" name="parse_engine">
            <p class="config-desc">{{ desc('parse_engine') }}</p>
          </el-collapse-item>
        </el-collapse>

        <!-- JSqlParser 信息 -->
        <template v-if="parseEngine === 'jSqlParser'">
          <el-form-item label="引擎类型">
            <el-tag type="info" effect="plain">内置解析器（无需连接）</el-tag>
          </el-form-item>
          <el-form-item label="支持方言数">
            <el-tag type="primary" effect="plain">{{ jSqlParserDialects.length }} 种</el-tag>
          </el-form-item>
          <el-form-item label="方言列表">
            <div style="display: flex; flex-wrap: wrap; gap: 6px">
              <el-tag
                v-for="dialect in jSqlParserDialects"
                :key="dialect"
                size="small"
                effect="plain"
              >{{ dialect }}</el-tag>
            </div>
          </el-form-item>
        </template>

        <!-- SQLGlot Sidecar 信息 -->
        <template v-if="parseEngine === 'sqlGlot'">
          <el-form-item label="引擎类型">
            <el-tag type="warning" effect="plain">Sidecar 远程服务</el-tag>
          </el-form-item>
          <el-form-item label="Sidecar 状态">
            <el-tag :type="sidecarConnected ? 'success' : 'info'" effect="dark">
              <span style="display: inline-flex; align-items: center; gap: 4px">
                <span :style="{
                  width: '8px', height: '8px', borderRadius: '50%',
                  background: sidecarConnected ? '#67c23a' : '#bbb',
                  display: 'inline-block'
                }" />
                {{ sidecarConnected ? '已连接' : '未连接' }}
              </span>
            </el-tag>
            <span v-if="sidecarConnected" style="margin-left: 8px; font-size: 12px; color: var(--color-text-muted, #909399)">
              响应 {{ sidecarLatency }}　版本 {{ sidecarVersion || 'unknown' }}
            </span>
            <span v-else style="margin-left: 8px; font-size: 12px; color: var(--color-text-muted, #909399)">
              Sidecar 连接后 SQLGlot 引擎自动可用
            </span>
          </el-form-item>
          <el-form-item label="支持方言数">
            <el-tag type="primary" effect="plain">{{ sidecarDialectCount || '?' }} 种</el-tag>
          </el-form-item>
          <el-form-item label="方言列表">
            <div style="display: flex; flex-wrap: wrap; gap: 6px">
              <el-tag
                v-for="dialect in sqlGlotDialects"
                :key="dialect"
                size="small"
                effect="plain"
              >{{ dialect }}</el-tag>
            </div>
          </el-form-item>
          <el-form-item label="">
            <el-button type="primary" :loading="checking" @click="handleTestConnection">
              {{ checking ? '检查中...' : '测试连接' }}
            </el-button>
          </el-form-item>
        </template>

        <!-- 自动选择：展示汇总 -->
        <template v-if="parseEngine === 'auto'">
          <el-form-item label="引擎类型">
            <el-tag type="success" effect="plain">智能切换（JSqlParser + SQLGlot）</el-tag>
          </el-form-item>
          <el-form-item label="Sidecar 状态">
            <el-tag :type="sidecarConnected ? 'success' : 'info'" effect="dark">
              <span style="display: inline-flex; align-items: center; gap: 4px">
                <span :style="{
                  width: '8px', height: '8px', borderRadius: '50%',
                  background: sidecarConnected ? '#67c23a' : '#bbb',
                  display: 'inline-block'
                }" />
                {{ sidecarConnected ? '已连接' : '未连接' }}
              </span>
            </el-tag>
            <span style="margin-left: 8px; font-size: 12px; color: var(--color-text-muted, #909399)">
              SQLGlot 可用时优先处理非 PostgreSQL 方言
            </span>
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
    </el-card>

    <el-card shadow="never">
      <template #header><strong>AI 模型配置</strong></template>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="模型名称">deepseek-v4-flash</el-descriptions-item>
        <el-descriptions-item label="温度参数">0.1</el-descriptions-item>
        <el-descriptions-item label="API 地址">https://api.deepseek.com</el-descriptions-item>
        <el-descriptions-item label="状态"><el-tag type="success">已连接</el-tag></el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card shadow="never" style="margin-top: 16px">
      <template #header><strong>置信度颜色说明</strong></template>
      <div style="display: flex; flex-wrap: wrap; gap: 12px">
        <el-tag v-for="c in confidenceColors" :key="c.label"
          :style="{ backgroundColor: c.color, color: '#fff', border: 'none' }">
          {{ c.label }}
        </el-tag>
      </div>
    </el-card>

    <div style="margin-top: 16px">
      <McpSettings />
      <div style="margin-top: 12px">
        <el-button type="primary" link @click="$router.push('/settings/mcp-doc')">查看 MCP Server 接入文档</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useAnalysisStore } from '../stores/analysisStore'
import { getSidecarStatus } from '../api/system'
import { listSystemConfig } from '../api/systemConfig'
import { useTheme } from '../composables/useTheme'
import McpSettings from '../components/McpSettings.vue'
import { confidenceLegendItems } from '../shared/utils'
import {
  GRAPH_WHEEL_SENSITIVITY_MIN,
  GRAPH_WHEEL_SENSITIVITY_MAX
} from '../shared/graphZoomSettings'

const sensitivityMin = GRAPH_WHEEL_SENSITIVITY_MIN
const sensitivityMax = GRAPH_WHEEL_SENSITIVITY_MAX

const analysisStore = useAnalysisStore()
const { isDark, setTheme } = useTheme()
const configItems = ref([])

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
const flowTrackingAutoRefresh = computed({
  get: () => analysisStore.flowTrackingAutoRefresh,
  set: (v) => analysisStore.setFlowTrackingAutoRefresh(v)
})
const lineageGraphWheelZoom = computed({
  get: () => analysisStore.lineageGraphWheelZoom,
  set: (v) => analysisStore.setLineageGraphWheelZoom(v)
})
const lineageGraphWheelSensitivity = computed({
  get: () => analysisStore.lineageGraphWheelSensitivity,
  set: (v) => analysisStore.setLineageGraphWheelSensitivity(v)
})

function formatSensitivityTooltip(value) {
  return `${Number(value).toFixed(1)}×`
}

function desc(key) {
  return configItems.value.find(c => c.configKey === key)?.description || ''
}

/** Sidecar 状态 */
const sidecarConnected = ref(false)
const sidecarVersion = ref('')
const sidecarDialectCount = ref(0)
const sidecarLatency = ref('-')
const checking = ref(false)

/** JSqlParser 支持的方言（内置解析器，固定列表） */
const jSqlParserDialects = [
  'PostgreSQL', 'MySQL', 'Oracle', 'SQL Server', 'H2', 'HSQLDB',
]

/** SQLGlot 支持的方言（通过 Sidecar /dialects 接口动态获取，此处为兜底列表） */
const sqlGlotDialects = ref([
  'PostgreSQL', 'MySQL', 'SparkSQL', 'BigQuery', 'Hive',
  'Trino', 'Presto', 'ClickHouse', 'DuckDB', 'Snowflake',
  'SQLite', 'MSSQL', 'Oracle', 'Redshift', 'StarRocks',
  'Doris', 'Greenplum', 'Pinot', 'N1QL', 'Tableau',
  'Exasol', 'Vertica', 'SingleStore', 'Teradata', 'Materialize',
  'Athena', 'Databricks', 'RisingWave', 'CrateDB', 'ClickHouse',
])

/** 引擎切换时触发 */
function onEngineChange() {
  if (parseEngine.value === 'sqlGlot' || parseEngine.value === 'auto') {
    checkSidecarStatus()
  }
}

/** 页面加载时自动检查 Sidecar 状态 */
onMounted(async () => {
  try {
    configItems.value = await listSystemConfig() || []
  } catch {
    configItems.value = []
  }
  if (parseEngine.value === 'sqlGlot' || parseEngine.value === 'auto') {
    checkSidecarStatus()
  }
})

/** 检查 Sidecar 连接状态 */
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

/** 测试连接（仅 SQLGlot / 自动模式） */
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

const confidenceColors = confidenceLegendItems()
</script>

<style scoped>
.config-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}

.sensitivity-control {
  width: min(520px, 100%);
}

.sensitivity-hint {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}
</style>
