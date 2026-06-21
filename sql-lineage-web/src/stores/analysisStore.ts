import { defineStore } from 'pinia'
import { ref } from 'vue'
import { listSystemConfig, updateSystemConfig } from '../api/systemConfig'
import {
  GRAPH_WHEEL_SENSITIVITY_DEFAULT,
  clampGraphWheelSensitivity,
  parseGraphWheelSensitivity
} from '../shared/graphZoomSettings'
import {
  LINEAGE_GRAPH_NODE_FULL_NAME_DEFAULT,
  LINEAGE_GRAPH_SHOW_EDGE_TYPE_DEFAULT,
  parseBooleanConfigValue
} from '../shared/lineageGraphDisplaySettings'
import {
  TABLE_BODY_ALIGN_DEFAULT,
  TABLE_HEADER_ALIGN_DEFAULT,
  applyTableAlignSettings,
  parseTableTextAlign,
  type TableTextAlign
} from '../shared/enums/tableTextAlign'
import {
  UI_TABLE_BEHAVIOR_CONFIG_KEY,
  createDefaultTableBehaviorConfig,
  parseTableBehaviorConfig,
  type TableBehaviorConfigRoot
} from '../shared/tableBehavior'
import {
  WORKSPACE_COMPOSER_ENTER_SUBMIT_DEFAULT,
  WORKSPACE_COMPOSER_ENTER_SUBMIT_KEY
} from '../shared/enums/workspaceComposerSettings'

export const useAnalysisStore = defineStore('analysis', () => {
  const analyzeMode = ref('HYBRID')
  const enableAiEnhance = ref(true)
  const parseEngine = ref('auto')
  const flowTrackingAutoRefresh = ref(false)
  /** 血缘图谱是否启用滚轮缩放 */
  const lineageGraphWheelZoom = ref(false)
  /** 血缘图谱滚轮/按钮缩放灵敏度 */
  const lineageGraphWheelSensitivity = ref(GRAPH_WHEEL_SENSITIVITY_DEFAULT)
  /** 血缘图谱是否在边上展示关系类型 */
  const lineageGraphShowEdgeType = ref(LINEAGE_GRAPH_SHOW_EDGE_TYPE_DEFAULT)
  /** 血缘图谱节点是否默认展示 schema.table 全名 */
  const lineageGraphNodeFullName = ref(LINEAGE_GRAPH_NODE_FULL_NAME_DEFAULT)
  /** 表格表头默认对齐 */
  const tableHeaderAlign = ref<TableTextAlign>(TABLE_HEADER_ALIGN_DEFAULT)
  /** 表格表体默认对齐 */
  const tableBodyAlign = ref<TableTextAlign>(TABLE_BODY_ALIGN_DEFAULT)
  /** 全站表格行为配置 */
  const tableBehaviorConfig = ref<TableBehaviorConfigRoot>(createDefaultTableBehaviorConfig())
  /** AI 输入 SQL 最大长度（字符） */
  const aiMaxInputSqlLength = ref(20000)
  /** AI 工作区：Enter 键是否发送消息 */
  const workspaceComposerEnterSubmit = ref(WORKSPACE_COMPOSER_ENTER_SUBMIT_DEFAULT)
  const currentAnalysisId = ref<number | string | null>(null)
  const configLoaded = ref(false)

  function setAnalyzeMode(mode: string) {
    analyzeMode.value = mode
    persistConfig('analyze_mode', mode)
  }

  function setEnableAiEnhance(value: boolean) {
    enableAiEnhance.value = value
    persistConfig('enable_ai_enhance', String(value))
  }

  function setParseEngine(engine: string) {
    parseEngine.value = engine
    persistConfig('parse_engine', engine)
  }

  function setFlowTrackingAutoRefresh(value: boolean) {
    flowTrackingAutoRefresh.value = value
    persistConfig('flow_tracking_auto_refresh', String(value))
  }

  function setLineageGraphWheelZoom(value: boolean) {
    lineageGraphWheelZoom.value = value
    persistConfig('lineage_graph_wheel_zoom', String(value))
  }

  function setLineageGraphWheelSensitivity(value: number) {
    const clamped = clampGraphWheelSensitivity(value)
    lineageGraphWheelSensitivity.value = clamped
    persistConfig('lineage_graph_wheel_sensitivity', clamped.toFixed(1))
  }

  function setLineageGraphShowEdgeType(value: boolean) {
    lineageGraphShowEdgeType.value = value
    persistConfig('lineage_graph_show_edge_type', String(value))
  }

  function setLineageGraphNodeFullName(value: boolean) {
    lineageGraphNodeFullName.value = value
    persistConfig('lineage_graph_node_full_name', String(value))
  }

  function syncTableAlignCss() {
    applyTableAlignSettings(tableHeaderAlign.value, tableBodyAlign.value)
  }

  function setTableHeaderAlign(value: TableTextAlign) {
    tableHeaderAlign.value = value
    syncTableAlignCss()
    persistConfig('ui_table_header_align', value)
  }

  function setTableBodyAlign(value: TableTextAlign) {
    tableBodyAlign.value = value
    syncTableAlignCss()
    persistConfig('ui_table_body_align', value)
  }

  function setAiMaxInputSqlLength(value: number) {
    aiMaxInputSqlLength.value = value
    persistConfig('ai_max_input_sql_length', String(value))
  }

  function setWorkspaceComposerEnterSubmit(value: boolean) {
    workspaceComposerEnterSubmit.value = value
    persistConfig(WORKSPACE_COMPOSER_ENTER_SUBMIT_KEY, String(value))
  }

  function setCurrentAnalysis(id: number | string | null) {
    currentAnalysisId.value = id
  }

  async function loadSystemConfig() {
    try {
      const items = await listSystemConfig()
      for (const item of items || []) {
        if (item.configKey === 'analyze_mode') analyzeMode.value = item.configValue
        if (item.configKey === 'enable_ai_enhance') enableAiEnhance.value = item.configValue === 'true'
        if (item.configKey === 'parse_engine') parseEngine.value = item.configValue
        if (item.configKey === 'flow_tracking_auto_refresh') {
          flowTrackingAutoRefresh.value = item.configValue === 'true'
        }
        if (item.configKey === 'lineage_graph_wheel_zoom') {
          lineageGraphWheelZoom.value = item.configValue === 'true'
        }
        if (item.configKey === 'lineage_graph_wheel_sensitivity') {
          lineageGraphWheelSensitivity.value = parseGraphWheelSensitivity(item.configValue)
        }
        if (item.configKey === 'lineage_graph_show_edge_type') {
          lineageGraphShowEdgeType.value = parseBooleanConfigValue(
            item.configValue,
            LINEAGE_GRAPH_SHOW_EDGE_TYPE_DEFAULT
          )
        }
        if (item.configKey === 'lineage_graph_node_full_name') {
          lineageGraphNodeFullName.value = parseBooleanConfigValue(
            item.configValue,
            LINEAGE_GRAPH_NODE_FULL_NAME_DEFAULT
          )
        }
        if (item.configKey === 'ai_max_input_sql_length') {
          const parsed = parseInt(item.configValue, 10)
          if (!Number.isNaN(parsed) && parsed >= 4096) {
            aiMaxInputSqlLength.value = parsed
          }
        }
        if (item.configKey === 'ui_table_header_align') {
          tableHeaderAlign.value = parseTableTextAlign(item.configValue, TABLE_HEADER_ALIGN_DEFAULT)
        }
        if (item.configKey === 'ui_table_body_align') {
          tableBodyAlign.value = parseTableTextAlign(item.configValue, TABLE_BODY_ALIGN_DEFAULT)
        }
        if (item.configKey === UI_TABLE_BEHAVIOR_CONFIG_KEY) {
          tableBehaviorConfig.value = parseTableBehaviorConfig(item.configValue)
        }
        if (item.configKey === WORKSPACE_COMPOSER_ENTER_SUBMIT_KEY) {
          workspaceComposerEnterSubmit.value = parseBooleanConfigValue(
            item.configValue,
            WORKSPACE_COMPOSER_ENTER_SUBMIT_DEFAULT
          )
        }
      }
      syncTableAlignCss()
    } catch {
      // 后端未就绪时使用默认值
    } finally {
      configLoaded.value = true
    }
  }

  async function saveTableBehaviorConfig() {
    await persistConfig(UI_TABLE_BEHAVIOR_CONFIG_KEY, JSON.stringify(tableBehaviorConfig.value))
  }

  async function persistConfig(key: string, value: string) {
    if (!configLoaded.value) return
    try {
      await updateSystemConfig([{ configKey: key, configValue: value }])
    } catch {
      // 静默失败，避免打断用户操作
    }
  }

  return {
    analyzeMode,
    enableAiEnhance,
    parseEngine,
    flowTrackingAutoRefresh,
    lineageGraphWheelZoom,
    lineageGraphWheelSensitivity,
    lineageGraphShowEdgeType,
    lineageGraphNodeFullName,
    tableHeaderAlign,
    tableBodyAlign,
    tableBehaviorConfig,
    aiMaxInputSqlLength,
    workspaceComposerEnterSubmit,
    currentAnalysisId,
    configLoaded,
    setAnalyzeMode,
    setEnableAiEnhance,
    setParseEngine,
    setFlowTrackingAutoRefresh,
    setLineageGraphWheelZoom,
    setLineageGraphWheelSensitivity,
    setLineageGraphShowEdgeType,
    setLineageGraphNodeFullName,
    setTableHeaderAlign,
    setTableBodyAlign,
    saveTableBehaviorConfig,
    setAiMaxInputSqlLength,
    setWorkspaceComposerEnterSubmit,
    setCurrentAnalysis,
    loadSystemConfig
  }
})
