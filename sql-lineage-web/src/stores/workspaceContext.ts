import { defineStore } from 'pinia'
import { ref } from 'vue'

/**
 * AI 工作区上下文：当前跟踪的任务与分析
 */
export const useWorkspaceContextStore = defineStore('workspaceContext', () => {
  /** 右栏 pin 的批次 taskId */
  const activeTaskId = ref<string | null>(null)
  /** 绑定的分析 ID（@ # 提及） */
  const pinnedAnalysisId = ref<number | null>(null)

  function pinTask(taskId: string | null) {
    activeTaskId.value = taskId
  }

  function pinAnalysis(analysisId: number | null) {
    pinnedAnalysisId.value = analysisId
  }

  return {
    activeTaskId,
    pinnedAnalysisId,
    pinTask,
    pinAnalysis
  }
})
