import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export const useAnalysisStore = defineStore('analysis', () => {
  const analyzeMode = ref('HYBRID')  // HYBRID | PARSER_ONLY | AI_ONLY
  const enableAiEnhance = ref(true)
  const currentAnalysisId = ref(null)

  function setAnalyzeMode(mode) { analyzeMode.value = mode }
  function setCurrentAnalysis(id) { currentAnalysisId.value = id }
  function toggleAiEnhance() { enableAiEnhance.value = !enableAiEnhance.value }

  return { analyzeMode, enableAiEnhance, currentAnalysisId, setAnalyzeMode, setCurrentAnalysis, toggleAiEnhance }
})
