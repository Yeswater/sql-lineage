<template>
  <AliFormPanel
    title="外观设置"
    description="主题、流程跟踪与血缘图谱的展示偏好，仅影响当前浏览器体验。"
  >
    <el-form label-width="120px" label-position="left">
      <div class="ali-form-panel__section-title">通用</div>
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
        <AliFieldHint :text="desc('flow_tracking_auto_refresh')" />
      </el-form-item>

      <div class="ali-form-panel__section-title">血缘图谱</div>
      <el-form-item label="滚轮缩放">
        <el-switch v-model="lineageGraphWheelZoom" active-text="开启" inactive-text="关闭" />
        <AliFieldHint :text="desc('lineage_graph_wheel_zoom')" />
      </el-form-item>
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
        </div>
        <AliFieldHint
          :text="desc('lineage_graph_wheel_sensitivity') || '控制滚轮与工具栏缩放幅度；关闭滚轮时仍作用于放大/缩小按钮'"
        />
      </el-form-item>
      <el-form-item label="展示边类型">
        <el-switch v-model="lineageGraphShowEdgeType" active-text="开启" inactive-text="关闭" />
        <AliFieldHint :text="desc('lineage_graph_show_edge_type')" />
      </el-form-item>
      <el-form-item label="节点全名">
        <el-switch v-model="lineageGraphNodeFullName" active-text="开启" inactive-text="关闭" />
        <AliFieldHint :text="desc('lineage_graph_node_full_name')" />
      </el-form-item>

      <div class="ali-form-panel__section-title">表格展示</div>
      <el-form-item label="表头对齐">
        <el-select v-model="tableHeaderAlign" style="width: 160px">
          <el-option
            v-for="opt in tableAlignOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
        <AliFieldHint :text="desc('ui_table_header_align')" />
      </el-form-item>
      <el-form-item label="表体对齐">
        <el-select v-model="tableBodyAlign" style="width: 160px">
          <el-option
            v-for="opt in tableAlignOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
        <AliFieldHint :text="desc('ui_table_body_align')" />
      </el-form-item>

      <div class="ali-form-panel__section-title">置信度图例</div>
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
    </el-form>
  </AliFormPanel>
</template>

<script setup>
import { computed } from 'vue'
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import AliFieldHint from '../../components/layout/ali/AliFieldHint.vue'
import { useAnalysisStore } from '../../stores/analysisStore'
import { useTheme } from '../../composables/useTheme'
import { useSettingsConfigDesc } from '../../composables/useSettingsConfigDesc'
import { confidenceLegendItems } from '../../shared/utils'
import {
  GRAPH_WHEEL_SENSITIVITY_MIN,
  GRAPH_WHEEL_SENSITIVITY_MAX
} from '../../shared/graphZoomSettings'
import { TABLE_TEXT_ALIGN_OPTIONS } from '../../shared/enums/tableTextAlign'

const tableAlignOptions = TABLE_TEXT_ALIGN_OPTIONS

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
const tableHeaderAlign = computed({
  get: () => analysisStore.tableHeaderAlign,
  set: (v) => analysisStore.setTableHeaderAlign(v)
})
const tableBodyAlign = computed({
  get: () => analysisStore.tableBodyAlign,
  set: (v) => analysisStore.setTableBodyAlign(v)
})

function formatSensitivityTooltip(value) {
  return `${Number(value).toFixed(1)}×`
}

const confidenceColors = confidenceLegendItems()
</script>

<style scoped>
@import './settings-shared.css';
</style>
