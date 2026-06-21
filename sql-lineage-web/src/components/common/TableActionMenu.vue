<template>
  <div class="table-action-menu">
    <el-button
      v-if="primary"
      type="primary"
      link
      size="small"
      :disabled="primary.disabled"
      @click="primary.onClick?.()"
    >
      {{ primary.label }}
    </el-button>
    <el-dropdown v-if="menuItems.length" trigger="click" @command="onCommand">
      <el-button link size="small" type="primary">
        更多<el-icon class="el-icon--right"><ArrowDown /></el-icon>
      </el-button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item
            v-for="item in menuItems"
            :key="item.key ?? item.label"
            :command="item"
            :disabled="item.disabled"
            :divided="item.divided"
          >
            <span :class="item.type ? `text-${item.type}` : ''">{{ item.label }}</span>
          </el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { ArrowDown } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'

const props = defineProps({
  /** 主操作：{ label, onClick, disabled? } */
  primary: { type: Object, default: null },
  /** 更多菜单项：{ label, onClick, disabled?, confirm?, type?, divided?, key? } */
  items: { type: Array, default: () => [] }
})

const menuItems = computed(() => props.items.filter(Boolean))

async function onCommand(item) {
  if (item.disabled) return
  if (item.confirm) {
    try {
      await ElMessageBox.confirm(item.confirm, '确认', {
        type: 'warning',
        confirmButtonText: '确定',
        cancelButtonText: '取消'
      })
    } catch {
      return
    }
  }
  item.onClick?.()
}
</script>

<style scoped>
.table-action-menu {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  white-space: nowrap;
}

.text-warning {
  color: var(--el-color-warning);
}

.text-danger {
  color: var(--el-color-danger);
}
</style>
