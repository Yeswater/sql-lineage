<template>
  <AliFormPanel
    title="权限管理"
    description="统一管理角色、部门、岗位与菜单，配置 RBAC 授权关系。"
  >
    <el-tabs v-model="activeTab" class="permission-hub__tabs" @tab-change="onTabChange">
      <el-tab-pane
        v-for="tab in visibleTabs"
        :key="tab.value"
        :label="tab.label"
        :name="tab.value"
      />
    </el-tabs>

    <div class="permission-hub__panel">
      <RolePage v-if="activeTab === PermissionHubTab.ROLES" embedded />
      <DeptPage v-else-if="activeTab === PermissionHubTab.DEPTS" embedded />
      <PostPage v-else-if="activeTab === PermissionHubTab.POSTS" embedded />
      <MenuPage v-else-if="activeTab === PermissionHubTab.MENUS" embedded />
    </div>
  </AliFormPanel>
</template>

<script setup>
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AliFormPanel from '../../components/layout/ali/AliFormPanel.vue'
import RolePage from '../system/role/index.vue'
import DeptPage from '../system/dept/index.vue'
import PostPage from '../system/post/index.vue'
import MenuPage from '../system/menu/index.vue'
import { useAuthStore } from '../../stores/auth'
import {
  PermissionHubTab,
  PERMISSION_HUB_TAB_DEFAULT,
  PERMISSION_HUB_TAB_LABELS,
  parsePermissionHubTab,
  buildPermissionHubTabQuery
} from '../../shared/enums/permissionHubTab'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

/** Tab 权限配置 */
const TAB_PERMISSIONS = {
  [PermissionHubTab.ROLES]: () => auth.isAdmin || auth.permissions.includes('system:role:list'),
  [PermissionHubTab.DEPTS]: () => auth.isAdmin || auth.permissions.includes('system:dept:list'),
  [PermissionHubTab.POSTS]: () => auth.isAdmin || auth.permissions.includes('system:post:list'),
  [PermissionHubTab.MENUS]: () => auth.isAdmin || auth.permissions.includes('system:menu:list')
}

const visibleTabs = computed(() =>
  Object.values(PermissionHubTab)
    .filter((value) => TAB_PERMISSIONS[value]())
    .map((value) => ({
      value,
      label: PERMISSION_HUB_TAB_LABELS[value]
    }))
)

const activeTab = computed({
  get: () => {
    const parsed = parsePermissionHubTab(route.query.tab)
    if (visibleTabs.value.some((t) => t.value === parsed)) {
      return parsed
    }
    return visibleTabs.value[0]?.value || PERMISSION_HUB_TAB_DEFAULT
  },
  set: (tab) => {
    router.replace({ query: buildPermissionHubTabQuery(tab) })
  }
})

function onTabChange(tab) {
  router.replace({ query: buildPermissionHubTabQuery(tab) })
}

watch(
  () => route.query.tab,
  () => {
    const parsed = parsePermissionHubTab(route.query.tab)
    if (!visibleTabs.value.some((t) => t.value === parsed) && visibleTabs.value.length) {
      router.replace({ query: buildPermissionHubTabQuery(visibleTabs.value[0].value) })
    }
  },
  { immediate: true }
)
</script>

<style scoped>
@import './settings-shared.css';

.permission-hub__tabs {
  margin-bottom: 12px;
}

.permission-hub__panel {
  min-height: 240px;
}
</style>
