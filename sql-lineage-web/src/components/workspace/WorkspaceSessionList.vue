<template>
  <div class="session-list">
    <div class="session-list__head">
      <span class="session-list__title">会话</span>
      <el-button text size="small" :loading="sessionsLoading" @click="onCreate">
        新建
      </el-button>
    </div>
    <div v-loading="sessionsLoading" class="session-list__body">
      <el-empty v-if="!sessions.length" description="暂无会话" :image-size="56" />
      <ul v-else class="session-items">
        <li
          v-for="item in sessions"
          :key="item.id"
          class="session-item"
          :class="{ 'session-item--active': item.id === activeSessionId }"
          @click="emit('select', item.id)"
        >
          <span class="session-item__title" :title="item.title">{{ item.title || '未命名会话' }}</span>
          <el-button
            class="session-item__delete"
            text
            size="small"
            :icon="Delete"
            @click.stop="onDelete(item.id)"
          />
        </li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { Delete } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'

defineProps({
  sessions: { type: Array, default: () => [] },
  activeSessionId: { type: Number, default: null },
  sessionsLoading: { type: Boolean, default: false }
})

const emit = defineEmits(['select', 'create', 'delete'])

function onCreate() {
  emit('create')
}

async function onDelete(sessionId) {
  try {
    await ElMessageBox.confirm('确定删除该会话？消息将无法恢复。', '删除会话', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
    emit('delete', sessionId)
  } catch {
    /* 用户取消 */
  }
}
</script>

<style scoped>
.session-list {
  height: 100%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.session-list__head {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  background: var(--el-fill-color-lighter, #fafafa);
}

.session-list__title {
  font-size: 13px;
  font-weight: 600;
}

.session-list__body {
  flex: 1;
  min-height: 0;
  overflow: auto;
}

.session-items {
  list-style: none;
  margin: 0;
  padding: 6px;
}

.session-item {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
}

.session-item:hover {
  background: var(--el-fill-color-light);
}

.session-item--active {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}

.session-item__title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-item__delete {
  flex-shrink: 0;
  opacity: 0;
}

.session-item:hover .session-item__delete,
.session-item--active .session-item__delete {
  opacity: 1;
}
</style>
