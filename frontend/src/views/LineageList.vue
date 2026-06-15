<template>
  <el-main>
    <el-card shadow="never">
      <template #header>
        <div style="display: flex; align-items: center; justify-content: space-between">
          <span><strong>分析历史</strong></span>
          <el-button type="primary" @click="showDialog = true">
            <el-icon><Plus /></el-icon> 新分析
          </el-button>
        </div>
      </template>

      <el-table :data="analyses" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="SQL 预览" min-width="400">
          <template #default="{ row }">
            <div class="sql-preview">{{ row.originalSql?.substring(0, 120) }}...</div>
          </template>
        </el-table-column>
        <el-table-column prop="summary" label="摘要" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="时间" width="180">
          <template #default="{ row }">
            {{ formatTime(row.createdAt) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="$router.push(`/detail/${row.id}`)">
              <el-icon><View /></el-icon> 查看
            </el-button>
            <el-popconfirm title="确认删除此分析记录？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button size="small" type="danger" link>
                  <el-icon><Delete /></el-icon> 删除
                </el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div style="display: flex; justify-content: center; margin-top: 20px">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchData"
          @current-change="fetchData"
        />
      </div>

      <div v-if="!total && !loading" style="text-align: center; padding: 60px 0">
        <el-empty description="暂无分析记录，点击右上角开始新分析" />
      </div>
    </el-card>

    <!-- New Analysis Dialog -->
    <el-dialog v-model="showDialog" title="SQL 血缘分析" width="700px">
      <el-input
        v-model="newSql"
        type="textarea"
        :rows="10"
        placeholder="请输入 SQL 语句..."
        style="margin-bottom: 16px"
      />
      <div v-if="analysisResult" style="margin-top: 12px">
        <el-divider />
        <h4>分析结果</h4>
        <p><strong>摘要：</strong>{{ analysisResult.summary }}</p>
        <p v-if="analysisResult.sourceTables?.length">
          <strong>源表：</strong>
          <el-tag v-for="t in analysisResult.sourceTables" :key="t.tableName" size="small" style="margin: 0 4px 4px 0">
            {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
          </el-tag>
        </p>
        <p v-if="analysisResult.targetTables?.length">
          <strong>目标表：</strong>
          <el-tag v-for="t in analysisResult.targetTables" :key="t.tableName" type="success" size="small" style="margin: 0 4px 4px 0">
            {{ t.tableName }}{{ t.alias ? ` (${t.alias})` : '' }}
          </el-tag>
        </p>
      </div>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" :loading="analyzing" @click="handleAnalyze">
          {{ analyzing ? '分析中...' : '开始分析' }}
        </el-button>
      </template>
    </el-dialog>
  </el-main>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, View, Delete } from '@element-plus/icons-vue'
import { listAnalyses, deleteAnalysis, analyzeSql } from '../api/lineage'
import { ElMessage } from 'element-plus'

const router = useRouter()
const loading = ref(true)
const analyses = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const showDialog = ref(false)
const newSql = ref('')
const analyzing = ref(false)
const analysisResult = ref(null)

function formatTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '-'
}

async function fetchData() {
  loading.value = true
  try {
    const res = await listAnalyses(currentPage.value - 1, pageSize.value)
    // Page format: { content: [...], totalElements: ..., ... }
    if (res.data) {
      analyses.value = res.data.content || res.data
      total.value = res.data.totalElements || (Array.isArray(res.data) ? res.data.length : 0)
    }
  } catch (e) {
    // 错误已在拦截器中处理
    analyses.value = []
  } finally {
    loading.value = false
  }
}

async function handleDelete(id) {
  try {
    await deleteAnalysis(id)
    ElMessage.success('已删除')
    fetchData()
  } catch (e) {
    // 错误已在拦截器中处理
  }
}

async function handleAnalyze() {
  if (!newSql.value.trim()) {
    ElMessage.warning('请输入 SQL 语句')
    return
  }
  analyzing.value = true
  analysisResult.value = null
  try {
    const res = await analyzeSql(newSql.value)
    analysisResult.value = res.data
    ElMessage.success('分析完成，已保存到数据库')
    fetchData()
  } catch (e) {
    // 错误已在拦截器中处理
  } finally {
    analyzing.value = false
  }
}

onMounted(fetchData)
</script>

<style scoped>
.sql-preview {
  font-family: 'SF Mono', Monaco, monospace;
  font-size: 12px;
  color: #555;
  background: #f5f5f5;
  padding: 4px 8px;
  border-radius: 4px;
  line-height: 1.5;
  max-height: 48px;
  overflow: hidden;
}
</style>
