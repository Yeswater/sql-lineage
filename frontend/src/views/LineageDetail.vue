<template>
  <el-main>
    <el-button style="margin-bottom: 16px" @click="$router.push('/')">
      <el-icon><ArrowLeft /></el-icon> 返回列表
    </el-button>

    <el-row :gutter="16" v-loading="loading">
      <!-- Left: SQL & Summary -->
      <el-col :span="24" :lg="8">
        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header><strong>SQL 语句</strong></template>
          <pre class="sql-code">{{ detail.analysis?.originalSql }}</pre>
        </el-card>

        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header><strong>摘要</strong></template>
          <p>{{ detail.analysis?.summary || '无摘要' }}</p>
          <p style="font-size: 12px; color: #999">
            分析时间：{{ formatTime(detail.analysis?.createdAt) }}
          </p>
        </el-card>

        <el-card shadow="never" style="margin-bottom: 16px">
          <template #header>
            <strong>表节点 ({{ detail.nodes?.length || 0 }})</strong>
          </template>
          <el-table :data="detail.nodes || []" size="small" stripe>
            <el-table-column prop="tableName" label="表名" />
            <el-table-column prop="alias" label="别名" width="80" />
            <el-table-column prop="nodeType" label="类型" width="80">
              <template #default="{ row }">
                <el-tag :type="row.nodeType === 'source' ? '' : 'success'" size="small">
                  {{ row.nodeType }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="columns" label="列" min-width="120" show-overflow-tooltip />
          </el-table>
        </el-card>

        <el-card shadow="never">
          <template #header>
            <strong>字段关系 ({{ detail.relations?.length || 0 }})</strong>
          </template>
          <el-table :data="detail.relations || []" size="small" stripe>
            <el-table-column prop="sourceTable" label="源表" width="120" />
            <el-table-column prop="sourceColumn" label="源列" width="100" />
            <el-table-column label="" width="30">
              <template #default><el-icon><Right /></el-icon></template>
            </el-table-column>
            <el-table-column prop="targetTable" label="目标表" width="120" />
            <el-table-column prop="targetColumn" label="目标列" width="100" />
            <el-table-column prop="relationType" label="类型" width="80">
              <template #default="{ row }">
                <el-tag :type="relationTagType(row.relationType)" size="small">
                  {{ row.relationType }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- Right: Graph -->
      <el-col :span="24" :lg="16">
        <el-card shadow="never">
          <template #header>
            <div style="display: flex; align-items: center; justify-content: space-between">
              <strong>血缘图谱</strong>
              <div>
                <el-tag size="small" style="margin-right: 8px">🔵 源表</el-tag>
                <el-tag type="success" size="small">🟢 目标表</el-tag>
              </div>
            </div>
          </template>
          <LineageGraph
            :nodes="detail.nodes || []"
            :relations="detail.relations || []"
            :height="700"
          />
        </el-card>
      </el-col>
    </el-row>
  </el-main>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, Right } from '@element-plus/icons-vue'
import { getAnalysisDetail } from '../api/lineage'
import LineageGraph from '../components/LineageGraph.vue'
import { ElMessage } from 'element-plus'

const route = useRoute()
const loading = ref(true)
const detail = ref({})

function formatTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '-'
}

function relationTagType(type) {
  const types = { select: '', join: 'warning', where: 'danger', insert: 'success', update: 'danger', delete: 'danger', expression: 'info' }
  return types[type] || 'info'
}

onMounted(async () => {
  try {
    const res = await getAnalysisDetail(route.params.id)
    detail.value = res.data || {}
  } catch (e) {
    ElMessage.error('加载分析详情失败')
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.sql-code {
  font-family: 'SF Mono', Monaco, 'Courier New', monospace;
  font-size: 12px;
  background: #f5f5f5;
  padding: 12px;
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 400px;
  overflow: auto;
  line-height: 1.6;
}
</style>
