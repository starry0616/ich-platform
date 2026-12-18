<script setup>
// 卷尾翻页：左侧记数，右侧页码
defineProps({
  page: { type: Number, default: 1 },
  size: { type: Number, default: 10 },
  total: { type: Number, default: 0 }
})
const emit = defineEmits(['change'])

function onPage(p) {
  emit('change', p)
}
</script>

<template>
  <div>
    <p v-if="total > 0" class="reg__scroll-hint">表格可左右滑动，办理列在右侧</p>
    <div class="reg__foot">
      <span class="reg__count">共 {{ total }} 条<span v-if="total">，每页 {{ size }} 条</span></span>
      <el-pagination v-if="total > 0" :current-page="page" :page-size="size" :total="total" layout="prev, pager, next" @current-change="onPage" />
    </div>
  </div>
</template>
