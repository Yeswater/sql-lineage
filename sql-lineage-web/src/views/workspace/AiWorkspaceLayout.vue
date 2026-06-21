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
        <HorizontalSplitPane
          class="ai-workspace-inner"
          :default-ratio="0.68"
          storage-key="ai-workspace-inner-split"
          :min-left="360"
          :min-right="280"
        >
          <template #left>
            <main class="ai-workspace-panel ai-workspace-panel--center">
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
                :busy="chat.isThinking.value"
                @update:scene-mode="chat.sceneMode.value = $event"
                @update:selected-model-id="chat.selectedModelId.value = $event"
                @send-chat="chat.sendMessage"
                @submit-analyze="chat.submitSqlAnalysis"
                @bind-analysis="chat.bindAnalysis"
                @clear-analysis="chat.analysisId.value = null"
              />
            </main>
          </template>

          <template #right>
            <aside class="ai-workspace-panel ai-workspace-panel--context">
              <el-tabs v-model="rightTab" class="workspace-right-tabs">
                <el-tab-pane label="流程" name="flow">
                  <WorkspaceFlowPanel :task-id="ctx.activeTaskId" @diagnose-task="onDiagnoseTask" />
                </el-tab-pane>
                <el-tab-pane label="洞察" name="insight">
                  <WorkspaceInsightPanel
                    :analysis-id="chat.analysisId.value ?? ctx.pinnedAnalysisId"
                  />
                </el-tab-pane>
                <el-tab-pane label="工具" name="tools">
                  <WorkspaceToolsPanel />
                </el-tab-pane>
              </el-tabs>
            </aside>
          </template>
        </HorizontalSplitPane>
      </template>
    </HorizontalSplitPane>
    <OpsDiagnoseDialog ref="diagnoseDialogRef" />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import HorizontalSplitPane from '../../components/layout/HorizontalSplitPane.vue'
import VerticalSplitPane from '../../components/layout/VerticalSplitPane.vue'
import WorkspaceSessionList from '../../components/workspace/WorkspaceSessionList.vue'
import WorkspaceChatPanel from '../../components/workspace/WorkspaceChatPanel.vue'
import WorkspaceComposer from '../../components/workspace/WorkspaceComposer.vue'
import WorkspaceFlowPanel from '../../components/workspace/WorkspaceFlowPanel.vue'
import WorkspaceInsightPanel from '../../components/workspace/WorkspaceInsightPanel.vue'
import WorkspaceToolsPanel from '../../components/workspace/WorkspaceToolsPanel.vue'
import OpsDiagnoseDialog from '../../components/ops/OpsDiagnoseDialog.vue'
import { useWorkspaceChat } from '../../composables/useWorkspaceChat'
import { useWorkspaceContextStore } from '../../stores/workspaceContext'
import { WORKSPACE_SLASH_COMMANDS } from '../../shared/enums/workspaceSceneMode'

const chat = useWorkspaceChat()
const ctx = useWorkspaceContextStore()
const composerRef = ref(null)
const diagnoseDialogRef = ref(null)
const rightTab = ref('flow')
const slashCommands = WORKSPACE_SLASH_COMMANDS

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

onMounted(() => {
  chat.init()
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
.ai-workspace-inner,
.ai-workspace-left-split {
  height: 100%;
  min-height: 0;
}

.ai-workspace-panel {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--el-bg-color, #fff);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  overflow: hidden;
}

.ai-workspace-panel--left {
  border-radius: 8px 0 0 8px;
}

.ai-workspace-panel--center {
  border-radius: 0;
}

.ai-workspace-panel--context {
  border-radius: 0 8px 8px 0;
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

.workspace-right-tabs {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.workspace-right-tabs :deep(.el-tabs__header) {
  margin: 0;
  padding: 0 12px;
  flex-shrink: 0;
}

.workspace-right-tabs :deep(.el-tabs__content) {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.workspace-right-tabs :deep(.el-tab-pane) {
  height: 100%;
}
</style>
