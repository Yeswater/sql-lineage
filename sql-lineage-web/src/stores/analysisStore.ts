import { defineStore } from 'pinia'
import { ref } from 'vue'
import { listSystemConfig, updateSystemConfig } from '../api/systemConfig'

export const useAnalysisStore = defineStore('analysis', () => {
  const analyzeMode = ref('HYBRID')
  const enableAiEnhance = ref(true)
  const parseEngine = ref('auto')
  const flowTrackingAutoRefresh = ref(false)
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
      }
    } catch {
      // 后端未就绪时使用默认值
    } finally {
      configLoaded.value = true
    }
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
    currentAnalysisId,
    configLoaded,
    setAnalyzeMode,
    setEnableAiEnhance,
    setParseEngine,
    setFlowTrackingAutoRefresh,
    setCurrentAnalysis,
    loadSystemConfig
  }
})
