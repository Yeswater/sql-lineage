<template>
  <el-container style="height: 100vh">
    <el-header style="background: #1a1a2e; color: #fff; display: flex; align-items: center; padding: 0 20px;">
      <el-icon :size="24" style="margin-right: 10px"><DataAnalysis /></el-icon>
      <span style="font-size: 18px; font-weight: 600">SQL 血缘分析平台</span>
      <div style="flex: 1" />
      <el-tag type="success" effect="dark" size="small">PostgreSQL</el-tag>
    </el-header>
    <el-container>
      <router-view />
    </el-container>
  </el-container>
</template>

<script setup>
import { DataAnalysis } from '@element-plus/icons-vue'
</script>

<style>
body { margin: 0; font-family: 'Helvetica Neue', Arial, sans-serif; }
.el-header { border-bottom: 1px solid #16213e; }
</style>
