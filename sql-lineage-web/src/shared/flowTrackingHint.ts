import { ElNotification } from 'element-plus'
import type { Router } from 'vue-router'

/**
 * 异步分析已提交后提示用户前往流程跟踪（点击通知可跳转）
 */
export function notifyFlowTrackingSubmitted(router: Router, taskId?: string) {
  const idHint = taskId ? `（${taskId}）` : ''
  ElNotification({
    title: '分析任务已提交',
    message: `任务${idHint}已在后台执行，请点击此通知或侧栏「流程跟踪」查看 StateGraph 进展`,
    type: 'success',
    duration: 8000,
    onClick: () => {
      router.push(taskId ? { path: '/flow-tracking', query: { taskId } } : '/flow-tracking')
    }
  })
}
