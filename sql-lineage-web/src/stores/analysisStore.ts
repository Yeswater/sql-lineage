import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export const useAnalysisStore = defineStore('analysis', () => {
  const analyzeMode = ref('HYBRID')  // HYBRID | PARSER_ONLY | AI_ONLY
  const enableAiEnhance = ref(true)
  const currentAnalysisId = ref<number | string | null>(null)

  function setAnalyzeMode(mode: string) { analyzeMode.value = mode }
  function setCurrentAnalysis(id: number | string | null) { currentAnalysisId.value = id }
  function toggleAiEnhance() { enableAiEnhance.value = !enableAiEnhance.value }

  return { analyzeMode, enableAiEnhance, currentAnalysisId, setAnalyzeMode, setCurrentAnalysis, toggleAiEnhance }
})
