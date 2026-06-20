import { ref, onMounted, onBeforeUnmount, nextTick, type Ref } from 'vue'

/**
 * 计算表格容器可用高度，供 el-table :height 使用（仅表格体滚动）
 */
export function useTableScrollHeight(containerRef: Ref<HTMLElement | null>, minHeight = 200) {
  const tableHeight = ref(minHeight)
  let observer: ResizeObserver | null = null

  function measure() {
    const el = containerRef.value
    if (!el) return
    tableHeight.value = Math.max(minHeight, el.clientHeight)
  }

  onMounted(() => {
    nextTick(() => {
      measure()
      if (containerRef.value && typeof ResizeObserver !== 'undefined') {
        observer = new ResizeObserver(() => measure())
        observer.observe(containerRef.value)
      }
    })
  })

  onBeforeUnmount(() => {
    observer?.disconnect()
    observer = null
  })

  return { tableHeight, remeasure: measure }
}
