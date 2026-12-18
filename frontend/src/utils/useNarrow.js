import { ref, onMounted, onBeforeUnmount } from 'vue'

// 窄屏标记：后台台账在 ≤900px 时取消固定操作列，改为表内横向滚动
export function useNarrow() {
  const narrow = ref(typeof window !== 'undefined' && window.matchMedia('(max-width: 900px)').matches)
  let mq = null
  const onChange = (e) => { narrow.value = e.matches }
  onMounted(() => {
    mq = window.matchMedia('(max-width: 900px)')
    narrow.value = mq.matches
    mq.addEventListener('change', onChange)
  })
  onBeforeUnmount(() => {
    if (mq) mq.removeEventListener('change', onChange)
  })
  return narrow
}
