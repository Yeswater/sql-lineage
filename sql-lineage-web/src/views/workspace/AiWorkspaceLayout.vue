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
                    v-for="item in shortcuts"
                    :key="item"
                    size="small"
                    type="info"
                    effect="plain"
                    class="shortcut-tag"
                    @click="chat.sendMessage(item)"
                  >
                    {{ item }}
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
                :active-models="chat.activeModels.value"
                :selected-model-id="chat.selectedModelId.value"
                :analysis-id="chat.analysisId.value"
                :is-thinking="chat.isThinking.value"
                :messages-loading="chat.messagesLoading.value"
                @send="chat.sendMessage"
                @update:selected-model-id="chat.selectedModelId.value = $event"
                @clear-analysis="chat.analysisId.value = null"
              />
            </main>
          </template>

          <template #right>
            <aside class="ai-workspace-panel ai-workspace-panel--context">
              <div class="panel-section panel-section--fill">
                <div class="panel-section__head">
                  <span class="panel-section__title">上下文</span>
                </div>
                <div class="panel-section__body panel-section__body--empty">
                  <el-empty description="选中会话或工具调用后将在此展示上下文" :image-size="56" />
                </div>
              </div>
            </aside>
          </template>
        </HorizontalSplitPane>
      </template>
    </HorizontalSplitPane>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import HorizontalSplitPane from '../../components/layout/HorizontalSplitPane.vue'
import VerticalSplitPane from '../../components/layout/VerticalSplitPane.vue'
import WorkspaceSessionList from '../../components/workspace/WorkspaceSessionList.vue'
import WorkspaceChatPanel from '../../components/workspace/WorkspaceChatPanel.vue'
import { useWorkspaceChat } from '../../composables/useWorkspaceChat'

const chat = useWorkspaceChat()

/** 快捷指令占位（US914 接入真实指令） */
const shortcuts = ['解释 SQL', '影响分析', '优化建议', '导入预检']

async function onCreateSession() {
  await chat.createSession()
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

.ai-workspace-panel--context {
  border-radius: 0 8px 8px 0;
}

.panel-section {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.panel-section--fill {
  flex: 1;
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

.panel-section__body--empty {
  display: flex;
  align-items: center;
  justify-content: center;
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
