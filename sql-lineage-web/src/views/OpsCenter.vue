<script setup>
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'

/** 旧 /ops Tab 页兼容：重定向到独立菜单路由 */
const route = useRoute()
const router = useRouter()

onMounted(() => {
  const tab = route.query.tab
  if (tab === 'monitoring' || tab === 'health' || tab === 'thread-pool') {
    router.replace({ path: '/ops/monitoring' })
    return
  }
  router.replace({ path: '/ops/error-logs' })
})
</script>

<template>
  <div class="ops-redirect-placeholder" />
</template>
