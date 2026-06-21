<template>
  <AliFormPanel
    title="AI 平台"
    description="统一管理 AI 运行偏好、模型、Prompt、知识库与 MCP 工具。"
  >
    <el-tabs v-model="activeTab" class="ai-platform-hub__tabs" @tab-change="onTabChange">
      <el-tab-pane
        v-for="tab in visibleTabs"
        :key="tab.value"
        :label="tab.label"
        :name="tab.value"
      />
    </el-tabs>

    <div class="ai-platform-hub__panel">
      <AiPlatformPreferencesPanel v-if="activeTab === AiPlatformTab.PREFERENCES" />
      <AiModelPage v-else-if="activeTab === AiPlatformTab.MODELS" embedded />
      <PromptStudio v-else-if="activeTab === AiPlatformTab.PROMPTS" embedded />
      <KnowledgeGovernance v-else-if="activeTab === AiPlatformTab.KNOWLEDGE" embedded />
      <AiPlatformMcpPanel v-else-if="activeTab === AiPlatformTab.MCP" />
      <AiPlatformQualityPanel v-else-if="activeTab === AiPlatformTab.QUALITY" />
    </div>
  </AliFormPanel>
</template>

<script setup>
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import AiPlatformPreferencesPanel from './ai-platform/AiPlatformPreferencesPanel.vue'
import AiPlatformQualityPanel from './ai-platform/AiPlatformQualityPanel.vue'
import AiPlatformMcpPanel from './ai-platform/AiPlatformMcpPanel.vue'
import AiModelPage from '../system/ai-model/index.vue'
import PromptStudio from './PromptStudio.vue'
import KnowledgeGovernance from './admin/KnowledgeGovernance.vue'
import { useAuthStore } from '../../stores/auth'
import {
  AiPlatformTab,
  AI_PLATFORM_TAB_DEFAULT,
  AI_PLATFORM_TAB_LABELS,
  parseAiPlatformTab,
  buildAiPlatformTabQuery
} from '../../shared/enums/aiPlatformTab'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

/** Tab 权限配置 */
const TAB_PERMISSIONS = {
  [AiPlatformTab.PREFERENCES]: () => true,
  [AiPlatformTab.MODELS]: () => auth.isAdmin || auth.permissions.includes('system:aimodel:list'),
  [AiPlatformTab.PROMPTS]: () => auth.isAdmin || auth.permissions.includes('system:config:list'),
  [AiPlatformTab.KNOWLEDGE]: () => auth.isAdmin || auth.permissions.includes('system:config:list'),
  [AiPlatformTab.MCP]: () => true,
  [AiPlatformTab.QUALITY]: () => true
}

const visibleTabs = computed(() =>
  Object.values(AiPlatformTab)
    .filter((value) => TAB_PERMISSIONS[value]())
    .map((value) => ({
      value,
      label: AI_PLATFORM_TAB_LABELS[value]
    }))
)

const activeTab = computed({
  get: () => {
    const parsed = parseAiPlatformTab(route.query.tab)
    if (visibleTabs.value.some((t) => t.value === parsed)) {
      return parsed
    }
    return visibleTabs.value[0]?.value || AI_PLATFORM_TAB_DEFAULT
  },
  set: (tab) => {
    router.replace({ query: buildAiPlatformTabQuery(tab) })
  }
})

function onTabChange(tab) {
  router.replace({ query: buildAiPlatformTabQuery(tab) })
}

watch(
  () => route.query.tab,
  () => {
    const parsed = parseAiPlatformTab(route.query.tab)
    if (!visibleTabs.value.some((t) => t.value === parsed) && visibleTabs.value.length) {
      router.replace({ query: buildAiPlatformTabQuery(visibleTabs.value[0].value) })
    }
  },
  { immediate: true }
)
</script>

<style scoped>
@import './settings-shared.css';

.ai-platform-hub__tabs {
  margin-bottom: 12px;
}

.ai-platform-hub__panel {
  min-height: 240px;
}
</style>
