<template>
  <div class="settings-section">
    <h3 class="settings-section__title">AI 模型配置</h3>
    <el-descriptions :column="2" border size="small">
      <el-descriptions-item label="模型名称">deepseek-v4-flash</el-descriptions-item>
      <el-descriptions-item label="温度参数">0.1</el-descriptions-item>
      <el-descriptions-item label="API 地址">https://api.deepseek.com</el-descriptions-item>
      <el-descriptions-item label="状态"><el-tag type="success">已连接</el-tag></el-descriptions-item>
    </el-descriptions>
  </div>
</template>

<script setup>
</script>

<style scoped>
@import './settings-shared.css';
</style>
