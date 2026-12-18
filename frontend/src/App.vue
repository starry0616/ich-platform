<template>
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>

<script setup>
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>

<style>
* { margin: 0; padding: 0; box-sizing: border-box; }
/* 全局排版由 global.css 驱动，此处仅做最低限度的 reset */
</style>