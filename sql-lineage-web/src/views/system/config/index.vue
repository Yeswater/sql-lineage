<template>
  <AliListPage title="系统参数">
    <template #actions>
      <el-button v-hasPermi="['system:config:edit']" type="primary" :loading="saving" @click="handleSave">
        保存配置
      </el-button>
    </template>
    <template #filter>
      <el-input
        v-model="keyword"
        placeholder="搜索配置项 / 键名"
        clearable
        style="width: 240px"
        @keyup.enter="loadData"
      />
    </template>
    <template #filterActions>
      <el-button type="primary" @click="loadData">查询</el-button>
    </template>

    <TableScrollWrap>
      <el-table v-loading="loading" :data="pagedConfigList" stripe size="small" style="width: 100%">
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

    <template #footer>
      <AppPagination
        v-model:current-page="pageNum"
        v-model:page-size="pageSize"
        :total="pagedTotal"
        @change="onPageChange"
      />
    </template>
  </AliListPage>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import AliListPage from '../../../components/layout/ali/AliListPage.vue'
import TableScrollWrap from '../../../components/layout/TableScrollWrap.vue'
import AppPagination from '../../../components/common/AppPagination.vue'
import { COL, COL_MIN } from '../../../shared/tableColumns'
import { DEFAULT_PAGE_SIZE } from '../../../shared/pagination'
import { listSystemConfig, updateSystemConfig, type SystemConfigItem } from '../../../api/systemConfig'

const loading = ref(false)
const saving = ref(false)
const allConfigList = ref<SystemConfigItem[]>([])
const keyword = ref('')
const pageNum = ref(1)
const pageSize = ref(DEFAULT_PAGE_SIZE)

/** 按关键词过滤 */
const filteredConfigList = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) {
    return allConfigList.value
  }
  return allConfigList.value.filter(
    (item) =>
      item.label.toLowerCase().includes(kw) ||
      item.configKey.toLowerCase().includes(kw)
  )
})

/** 当前页数据 */
const pagedConfigList = computed(() => {
  const start = (pageNum.value - 1) * pageSize.value
  return filteredConfigList.value.slice(start, start + pageSize.value)
})

/** 分页总数 */
const pagedTotal = computed(() => filteredConfigList.value.length)

function onPageChange() {
  /* 分页变更时 computed 自动重算 */
}

async function loadData() {
  loading.value = true
  try {
    allConfigList.value = await listSystemConfig()
    pageNum.value = 1
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  saving.value = true
  try {
    const items = allConfigList.value.map((c) => ({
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
