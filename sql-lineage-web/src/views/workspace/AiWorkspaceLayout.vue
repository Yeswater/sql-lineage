<template>
  <div class="ai-workspace">
    <HorizontalSplitPane
      class="ai-workspace-outer"
      :default-ratio="0.22"
      storage-key="ai-workspace-outer-split"
      :min-left="220"
      :min-right="480"
    >
      <template #left>
        <aside class="ai-workspace-panel ai-workspace-panel--left">
          <VerticalSplitPane
            class="ai-workspace-left-split"
            :default-ratio="0.55"
            storage-key="ai-workspace-left-split"
            :min-top="100"
            :min-bottom="80"
          >
            <template #top>
              <WorkspaceSessionList
                :sessions="chat.sessions.value"
                :active-session-id="chat.activeSessionId.value"
                :sessions-loading="chat.sessionsLoading.value"
                @select="chat.selectSession"
                @create="onCreateSession"
                @delete="chat.removeSession"
              />
            </template>
            <template #bottom>
              <div class="panel-section">
                <div class="panel-section__head">
                  <span class="panel-section__title">快捷指令</span>
                </div>
                <div class="panel-section__body shortcuts">
                  <el-tag
                    v-for="cmd in slashCommands"
                    :key="cmd.command"
                    size="small"
                    type="info"
                    effect="plain"
                    class="shortcut-tag"
                    @click="onShortcut(cmd)"
                  >
                    {{ cmd.command }} {{ cmd.label }}
                  </el-tag>
                </div>
              </div>
            </template>
          </VerticalSplitPane>
        </aside>
      </template>

      <template #right>
        <main class="ai-workspace-panel ai-workspace-panel--center ai-workspace-panel--full">
          <WorkspaceChatPanel
            :messages="chat.messages.value"
            :is-thinking="chat.isThinking.value"
            :messages-loading="chat.messagesLoading.value"
            @pin-task="ctx.pinTask"
            @suggest="onSuggest"
          />
          <WorkspaceComposer
            ref="composerRef"
            :scene-mode="chat.sceneMode.value"
            :active-models="chat.activeModels.value"
            :selected-model-id="chat.selectedModelId.value"
            :analysis-id="chat.analysisId.value"
            :recent-analyses="recentAnalyses"
            :active-task-id="ctx.activeTaskId"
            :busy="chat.isThinking.value"
            :enter-to-submit="workspaceComposerEnterSubmit"
            @update:scene-mode="chat.sceneMode.value = $event"
            @update:selected-model-id="chat.selectedModelId.value = $event"
            @send-chat="chat.sendMessage"
            @submit-analyze="chat.submitSqlAnalysis"
            @bind-analysis="chat.bindAnalysis"
            @clear-analysis="chat.analysisId.value = null"
            @stop="chat.stopGeneration"
          >
            <template #context-actions>
              <div class="workspace-context-triggers">
                <button
                  type="button"
                  class="workspace-context-triggers__btn"
                  :class="{ 'is-active': contextDrawerOpen && rightTab === 'flow' }"
                  @click="openContext('flow')"
                >
                  流程
                </button>
                <button
                  type="button"
                  class="workspace-context-triggers__btn"
                  :class="{ 'is-active': contextDrawerOpen && rightTab === 'insight' }"
                  @click="openContext('insight')"
                >
                  洞察
                </button>
                <button
                  type="button"
                  class="workspace-context-triggers__btn"
                  :class="{ 'is-active': contextDrawerOpen && rightTab === 'tools' }"
                  @click="openContext('tools')"
                >
                  工具
                </button>
              </div>
            </template>
          </WorkspaceComposer>
        </main>
      </template>
    </HorizontalSplitPane>

    <ContextDrawer
      v-model="contextDrawerOpen"
      :title="contextDrawerTitle"
      size="min(92vw, 420px)"
      storage-key="ai-workspace-context-drawer-width"
      :destroy-on-close="false"
    >
      <WorkspaceFlowPanel
        v-if="rightTab === 'flow'"
        :task-id="ctx.activeTaskId"
        @diagnose-task="onDiagnoseTask"
      />
      <WorkspaceInsightPanel
        v-else-if="rightTab === 'insight'"
        :analysis-id="chat.analysisId.value ?? ctx.pinnedAnalysisId"
      />
      <WorkspaceToolsPanel v-else-if="rightTab === 'tools'" />
    </ContextDrawer>

    <OpsDiagnoseDialog ref="diagnoseDialogRef" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { listAnalyses } from '../../api/lineage'
import HorizontalSplitPane from '../../components/layout/HorizontalSplitPane.vue'
import VerticalSplitPane from '../../components/layout/VerticalSplitPane.vue'
import ContextDrawer from '../../components/layout/ContextDrawer.vue'
import WorkspaceSessionList from '../../components/workspace/WorkspaceSessionList.vue'
import WorkspaceChatPanel from '../../components/workspace/WorkspaceChatPanel.vue'
import WorkspaceComposer from '../../components/workspace/WorkspaceComposer.vue'
import WorkspaceFlowPanel from '../../components/workspace/WorkspaceFlowPanel.vue'
import WorkspaceInsightPanel from '../../components/workspace/WorkspaceInsightPanel.vue'
import WorkspaceToolsPanel from '../../components/workspace/WorkspaceToolsPanel.vue'
import OpsDiagnoseDialog from '../../components/ops/OpsDiagnoseDialog.vue'
import { useWorkspaceChat } from '../../composables/useWorkspaceChat'
import { useWorkspaceContextStore } from '../../stores/workspaceContext'
import { useAnalysisStore } from '../../stores/analysisStore'
import { WORKSPACE_SLASH_COMMANDS } from '../../shared/enums/workspaceSceneMode'

const chat = useWorkspaceChat()
const ctx = useWorkspaceContextStore()
const analysisStore = useAnalysisStore()
const { workspaceComposerEnterSubmit } = storeToRefs(analysisStore)
const composerRef = ref(null)
const diagnoseDialogRef = ref(null)
const rightTab = ref('flow')
const contextDrawerOpen = ref(false)
const recentAnalyses = ref([])
const slashCommands = WORKSPACE_SLASH_COMMANDS

const contextDrawerTitle = computed(() => {
  const map = { flow: '流程跟踪', insight: '洞察', tools: '工具面板' }
  return map[rightTab.value] || '上下文'
})

function openContext(tab) {
  rightTab.value = tab
  contextDrawerOpen.value = true
}

async function onCreateSession() {
  await chat.createSession()
}

function onShortcut(cmd) {
  chat.sceneMode.value = cmd.mode
  composerRef.value?.insertShortcut(cmd.template, cmd.mode)
}

function onSuggest(text, mode) {
  if (mode) {
    chat.sceneMode.value = mode
  }
  composerRef.value?.insertShortcut(text, mode)
}

function onDiagnoseTask(taskId) {
  diagnoseDialogRef.value?.open({ taskId })
}

onMounted(async () => {
  await chat.init()
  try {
    const res = await listAnalyses(1, 8, {})
    recentAnalyses.value = res?.records || []
  } catch {
    recentAnalyses.value = []
  }
})
</script>

<style scoped>
.ai-workspace {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.ai-workspace-outer,
.ai-workspace-left-split {
  height: 100%;
  min-height: 0;
}

.ai-workspace-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--color-bg-primary, #fff);
  border-radius: var(--radius-md, 6px);
  overflow: hidden;
}

.ai-workspace-panel--left {
  border-radius: var(--radius-md, 6px) 0 0 var(--radius-md, 6px);
}

.ai-workspace-panel--center {
  position: relative;
}

.ai-workspace-panel--full {
  border-radius: 0 var(--radius-md, 6px) var(--radius-md, 6px) 0;
  width: 100%;
}

.workspace-context-triggers {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.workspace-context-triggers__btn {
  height: 30px;
  padding: 0 10px;
  border: 1px solid var(--color-border-light, #e8eaed);
  border-radius: var(--radius-sm, 4px);
  background: var(--color-bg-page, #f7f8fa);
  color: var(--color-text-secondary, #606266);
  font-size: 12px;
  cursor: pointer;
  transition: background-color 150ms var(--ease-out), color 150ms var(--ease-out),
    border-color 150ms var(--ease-out), transform 160ms var(--ease-out);
}

.workspace-context-triggers__btn:hover {
  color: var(--color-text-primary, #303133);
}

.workspace-context-triggers__btn.is-active {
  background: rgba(59, 130, 246, 0.08);
  border-color: rgba(59, 130, 246, 0.24);
  color: var(--color-accent, #3b82f6);
  font-weight: 500;
}

.workspace-context-triggers__btn:active {
  transform: scale(0.97);
}

.panel-section {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.panel-section__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter, #fafafa);
}

.panel-section__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.panel-section__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 12px;
}

.shortcuts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-content: flex-start;
}

.shortcut-tag {
  cursor: pointer;
}
</style>
