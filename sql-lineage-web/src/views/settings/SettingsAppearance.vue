<template>
  <div class="settings-section">
    <h3 class="settings-section__title">外观设置</h3>
    <el-form label-width="140px">
      <el-form-item label="主题模式">
        <el-switch
          v-model="isDark"
          active-text="暗色"
          inactive-text="亮色"
          @change="(val) => setTheme(val)"
        />
      </el-form-item>
      <el-form-item label="流程跟踪自动刷新">
        <el-switch v-model="flowTrackingAutoRefresh" active-text="开启" inactive-text="关闭" />
      </el-form-item>
      <el-collapse v-if="desc('flow_tracking_auto_refresh')" style="margin: -8px 0 0 140px">
        <el-collapse-item title="查看说明：流程跟踪自动刷新" name="flow_tracking_auto_refresh">
          <p class="config-desc">{{ desc('flow_tracking_auto_refresh') }}</p>
        </el-collapse-item>
      </el-collapse>

      <el-divider content-position="left">血缘图谱</el-divider>

      <el-form-item label="滚轮缩放">
        <el-switch v-model="lineageGraphWheelZoom" active-text="开启" inactive-text="关闭" />
      </el-form-item>
      <el-collapse v-if="desc('lineage_graph_wheel_zoom')" style="margin: -8px 0 0 140px">
        <el-collapse-item title="查看说明：滚轮缩放" name="lineage_graph_wheel_zoom">
          <p class="config-desc">{{ desc('lineage_graph_wheel_zoom') }}</p>
        </el-collapse-item>
      </el-collapse>

      <el-form-item label="缩放灵敏度">
        <div class="sensitivity-control">
          <el-slider
            v-model="lineageGraphWheelSensitivity"
            :min="sensitivityMin"
            :max="sensitivityMax"
            :step="0.1"
            show-input
            :format-tooltip="formatSensitivityTooltip"
          />
          <p class="sensitivity-hint">
            控制滚轮与工具栏 +/- 的缩放幅度；关闭滚轮缩放时仍作用于放大/缩小按钮
          </p>
        </div>
      </el-form-item>
      <el-collapse v-if="desc('lineage_graph_wheel_sensitivity')" style="margin: -8px 0 0 140px">
        <el-collapse-item title="查看说明：缩放灵敏度" name="lineage_graph_wheel_sensitivity">
          <p class="config-desc">{{ desc('lineage_graph_wheel_sensitivity') }}</p>
        </el-collapse-item>
      </el-collapse>

      <el-form-item label="展示边类型">
        <el-switch v-model="lineageGraphShowEdgeType" active-text="开启" inactive-text="关闭" />
      </el-form-item>
      <el-collapse v-if="desc('lineage_graph_show_edge_type')" style="margin: -8px 0 0 140px">
        <el-collapse-item title="查看说明：展示边类型" name="lineage_graph_show_edge_type">
          <p class="config-desc">{{ desc('lineage_graph_show_edge_type') }}</p>
        </el-collapse-item>
      </el-collapse>

      <el-form-item label="节点全名">
        <el-switch v-model="lineageGraphNodeFullName" active-text="开启" inactive-text="关闭" />
      </el-form-item>
      <el-collapse v-if="desc('lineage_graph_node_full_name')" style="margin: -8px 0 0 140px">
        <el-collapse-item title="查看说明：节点全名" name="lineage_graph_node_full_name">
          <p class="config-desc">{{ desc('lineage_graph_node_full_name') }}</p>
        </el-collapse-item>
      </el-collapse>
    </el-form>

    <el-divider />

    <h3 class="settings-section__title">置信度颜色说明</h3>
    <p class="confidence-intro">
      边/Tag 颜色按<strong>解析来源</strong>分色系：引擎蓝、AI 绿、混合紫、冲突红；同色系内深浅表示可靠程度。
    </p>
    <div class="confidence-tags">
      <el-tag
        v-for="c in confidenceColors"
        :key="c.label"
        :style="{ backgroundColor: c.color, color: '#fff', border: 'none' }"
      >
        {{ c.label }}
      </el-tag>
    </div>
    <div class="confidence-doc-link">
      <el-button type="primary" link @click="$router.push('/settings/confidence-doc')">
        查看置信度打分规则说明
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useAnalysisStore } from '../../stores/analysisStore'
import { useTheme } from '../../composables/useTheme'
import { useSettingsConfigDesc } from '../../composables/useSettingsConfigDesc'
import { confidenceLegendItems } from '../../shared/utils'
import {
  GRAPH_WHEEL_SENSITIVITY_MIN,
  GRAPH_WHEEL_SENSITIVITY_MAX
} from '../../shared/graphZoomSettings'

const sensitivityMin = GRAPH_WHEEL_SENSITIVITY_MIN
const sensitivityMax = GRAPH_WHEEL_SENSITIVITY_MAX

const analysisStore = useAnalysisStore()
const { isDark, setTheme } = useTheme()
const { desc } = useSettingsConfigDesc()

const flowTrackingAutoRefresh = computed({
  get: () => analysisStore.flowTrackingAutoRefresh,
  set: (v) => analysisStore.setFlowTrackingAutoRefresh(v)
})
const lineageGraphWheelZoom = computed({
  get: () => analysisStore.lineageGraphWheelZoom,
  set: (v) => analysisStore.setLineageGraphWheelZoom(v)
})
const lineageGraphWheelSensitivity = computed({
  get: () => analysisStore.lineageGraphWheelSensitivity,
  set: (v) => analysisStore.setLineageGraphWheelSensitivity(v)
})
const lineageGraphShowEdgeType = computed({
  get: () => analysisStore.lineageGraphShowEdgeType,
  set: (v) => analysisStore.setLineageGraphShowEdgeType(v)
})
const lineageGraphNodeFullName = computed({
  get: () => analysisStore.lineageGraphNodeFullName,
  set: (v) => analysisStore.setLineageGraphNodeFullName(v)
})

function formatSensitivityTooltip(value) {
  return `${Number(value).toFixed(1)}×`
}

const confidenceColors = confidenceLegendItems()
</script>

<style scoped>
@import './settings-shared.css';
</style>
