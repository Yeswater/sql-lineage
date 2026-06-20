<template>
  <el-drawer v-model="visibleModel" title="数据源管理" size="640px" destroy-on-close @open="fetchData">
    <div class="drawer-toolbar">
      <el-button type="primary" @click="openCreateDialog">
        <el-icon><Plus /></el-icon> 新增数据源
      </el-button>
    </div>

    <el-table :data="datasources" v-loading="loading" stripe size="small">
      <el-table-column prop="name" label="名称" min-width="100" />
      <el-table-column prop="type" label="类型" width="100" />
      <el-table-column label="连接" min-width="160">
        <template #default="{ row }">{{ row.host }}:{{ row.port }}/{{ row.databaseName || '' }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="70">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ONLINE' ? 'success' : 'danger'" size="small">
            {{ row.status === 'ONLINE' ? '在线' : '离线' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button size="small" type="success" link :loading="syncingId === row.id" @click="handleSync(row)">同步</el-button>
          <el-button size="small" type="primary" link @click="openEditDialog(row)">编辑</el-button>
          <el-popconfirm title="确认删除此数据源？" @confirm="handleDelete(row.id)">
            <template #reference>
              <el-button size="small" type="danger" link>删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

    <el-empty v-if="!datasources.length && !loading" description="暂无数据源" />

    <el-dialog v-model="dialogVisible" :title="isEditing ? '编辑数据源' : '新增数据源'" width="520px" append-to-body>
      <el-form :model="form" label-width="100px">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="例如：生产库-PG" />
        </el-form-item>
        <el-form-item label="类型" required>
          <el-select v-model="form.type" style="width: 100%">
            <el-option label="PostgreSQL" value="PostgreSQL" />
            <el-option label="MySQL" value="MySQL" />
            <el-option label="ClickHouse" value="ClickHouse" />
          </el-select>
        </el-form-item>
        <el-form-item label="主机" required>
          <el-input v-model="form.host" placeholder="10.0.1.100" />
        </el-form-item>
        <el-form-item label="端口" required>
          <el-input-number v-model="form.port" :min="1" :max="65535" />
        </el-form-item>
        <el-form-item label="数据库名">
          <el-input v-model="form.databaseName" placeholder="dw" />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="form.username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<script setup>
import { ref, computed } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { listDatasources, createDatasource, updateDatasource, deleteDatasource, syncDatasourceMetadata } from '../../api/datasource'

const props = defineProps({
  visible: { type: Boolean, default: false }
})
const emit = defineEmits(['update:visible', 'changed', 'synced'])

const visibleModel = computed({
  get: () => props.visible,
  set: (v) => emit('update:visible', v)
})

const loading = ref(false)
const datasources = ref([])
const dialogVisible = ref(false)
const isEditing = ref(false)
const saving = ref(false)
const syncingId = ref(null)
const editingId = ref(null)
const form = ref({ name: '', type: 'PostgreSQL', host: '', port: 5432, databaseName: '', username: '', password: '' })

async function fetchData() {
  loading.value = true
  try {
    datasources.value = await listDatasources() || []
  } catch {
    datasources.value = []
  } finally {
    loading.value = false
  }
}

function openCreateDialog() {
  isEditing.value = false
  editingId.value = null
  form.value = { name: '', type: 'PostgreSQL', host: '', port: 5432, databaseName: '', username: '', password: '' }
  dialogVisible.value = true
}

function openEditDialog(row) {
  isEditing.value = true
  editingId.value = row.id
  form.value = {
    name: row.name,
    type: row.type,
    host: row.host,
    port: row.port,
    databaseName: row.databaseName || '',
    username: row.username || '',
    password: ''
  }
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.value.name || !form.value.host) {
    ElMessage.warning('请填写必要信息')
    return
  }
  saving.value = true
  try {
    if (isEditing.value) {
      await updateDatasource(editingId.value, form.value)
      ElMessage.success('已更新')
    } else {
      await createDatasource(form.value)
      ElMessage.success('已创建')
    }
    dialogVisible.value = false
    await fetchData()
    emit('changed')
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
  }
}

async function handleSync(row) {
  syncingId.value = row.id
  try {
    const result = await syncDatasourceMetadata(row.id)
    ElMessage.success(
      `同步完成：新增/更新 ${result.syncedTables} 表，未变更 ${result.unchangedTables ?? 0} 表`
    )
    emit('synced', { datasourceId: row.id, result })
  } catch (e) {
    ElMessage.error(e?.message || '同步失败')
  } finally {
    syncingId.value = null
  }
}

async function handleDelete(id) {
  try {
    await deleteDatasource(id)
    ElMessage.success('已删除')
    await fetchData()
    emit('changed')
  } catch {
    ElMessage.error('删除失败')
  }
}

defineExpose({ fetchData, datasources })
</script>

<style scoped>
.drawer-toolbar {
  margin-bottom: 12px;
}
</style>
