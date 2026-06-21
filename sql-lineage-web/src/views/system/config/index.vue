<template>
  <PageShell layout="table">
    <template #header>
      <div class="header-row">
        <span class="page-title"><strong>参数设置</strong></span>
        <el-button v-hasPermi="['system:config:edit']" type="primary" :loading="saving" @click="handleSave">
          保存配置
        </el-button>
      </div>
    </template>

    <TableScrollWrap>
      <el-table v-loading="loading" :data="configList" stripe size="small" style="width: 100%">
        <el-table-column prop="label" label="配置项" :min-width="COL_MIN.name" show-overflow-tooltip />
        <el-table-column prop="configKey" label="键名" :min-width="COL_MIN.summary" show-overflow-tooltip />
        <el-table-column prop="category" label="分类" :width="COL.status" />
        <el-table-column label="值" :min-width="COL_MIN.desc">
          <template #default="{ row }">
            <el-input v-if="row.valueType === 'BOOLEAN'" v-model="row.configValue">
              <template #append>
                <el-switch
                  :model-value="row.configValue === 'true'"
                  @change="(v: boolean) => { row.configValue = v ? 'true' : 'false' }"
                />
              </template>
            </el-input>
            <el-input v-else v-model="row.configValue" />
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" :min-width="COL_MIN.desc" show-overflow-tooltip />
      </el-table>
    </TableScrollWrap>
  </PageShell>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import PageShell from '../../../components/layout/PageShell.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { listSystemConfig, updateSystemConfig, type SystemConfigItem } from '../../../api/systemConfig'

const loading = ref(false)
const saving = ref(false)
const configList = ref<SystemConfigItem[]>([])

async function loadData() {
  loading.value = true
  try {
    configList.value = await listSystemConfig()
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  saving.value = true
  try {
    const items = configList.value.map((c) => ({
      configKey: c.configKey,
      configValue: c.configValue
    }))
    await updateSystemConfig(items)
    ElMessage.success('配置已保存')
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.header-row { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.page-title { font-size: 16px; }
</style>
