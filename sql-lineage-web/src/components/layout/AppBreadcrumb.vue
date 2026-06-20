<template>
  <el-breadcrumb class="app-breadcrumb" separator="/">
    <el-breadcrumb-item
      v-for="(item, index) in items"
      :key="`${item.path || item.title}-${index}`"
      :to="item.path && index < items.length - 1 ? item.path : undefined"
    >
      {{ item.title }}
    </el-breadcrumb-item>
  </el-breadcrumb>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const items = computed(() => {
  const crumbs = []

  route.matched.forEach(record => {
    if (!record.meta?.title) return
    if (record.meta?.hideInBreadcrumb) return
    const path = record.path.includes(':') ? undefined : record.path
    crumbs.push({
      title: record.meta.title,
      path
    })
  })

  if (route.meta?.parent) {
    const parent = route.meta.parent
    const insertAt = Math.max(0, crumbs.length - 1)
    crumbs.splice(insertAt, 0, {
      title: parent.title,
      path: parent.path
    })
  }

  if (!crumbs.length && route.meta?.title) {
    crumbs.push({ title: route.meta.title })
  }

  return crumbs
})
</script>

<style scoped>
.app-breadcrumb {
  font-size: 13px;
  line-height: 1.4;
}
</style>
