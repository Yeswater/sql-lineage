<template>
  <el-card shadow="never" class="preflight-card">
    <template #header>
      <span>导入预检</span>
      <el-tag size="small" type="info" style="margin-left: 8px">方言：{{ result.dialectGuess }}</el-tag>
      <el-tag size="small" style="margin-left: 4px">约 {{ result.estimatedStatements }} 条语句</el-tag>
    </template>
    <p class="preflight-recommendation">{{ result.recommendation }}</p>
    <ul v-if="result.issues?.length" class="preflight-issues">
      <li v-for="(issue, i) in result.issues" :key="i">
        <el-tag size="small" :type="levelTag(issue.level)">{{ issue.level }}</el-tag>
        {{ issue.message }}
      </li>
    </ul>
  </el-card>
</template>

<script setup>
import { ImportPreflightIssueLevel } from '../../api/ai'

defineProps({
  result: { type: Object, required: true }
})

function levelTag(level) {
  return {
    [ImportPreflightIssueLevel.INFO]: 'info',
    [ImportPreflightIssueLevel.WARN]: 'warning',
    [ImportPreflightIssueLevel.ERROR]: 'danger'
  }[level] || 'info'
}
</script>

<style scoped>
.preflight-card {
  margin-top: 12px;
}

.preflight-recommendation {
  margin: 0 0 8px;
  font-size: 13px;
}

.preflight-issues {
  margin: 0;
  padding-left: 0;
  list-style: none;
}

.preflight-issues li {
  font-size: 13px;
  margin-bottom: 6px;
  display: flex;
  align-items: flex-start;
  gap: 6px;
}
</style>
