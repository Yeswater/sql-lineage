import { defineComponent, h, ref, mergeProps } from 'vue'
import { ElTable } from 'element-plus'

/**
 * 合并 class 列表
 *
 * @param classes class 片段
 */
function mergeTableClass(...classes) {
  const result = []
  for (const item of classes) {
    if (!item) continue
    if (typeof item === 'string') {
      result.push(item)
    } else if (Array.isArray(item)) {
      result.push(...item)
    } else if (typeof item === 'object') {
      Object.entries(item).forEach(([key, val]) => {
        if (val) result.push(key)
      })
    }
  }
  return result
}

/**
 * 全局 ElTable 包装：启用列宽拖拽（EP 依赖 border），视觉边框由 table.css 隐藏
 */
export const ResizableElTable = defineComponent({
  name: 'ElTable',
  inheritAttrs: false,
  props: ElTable.props,
  setup(props, { attrs, slots, expose }) {
    const tableRef = ref()

    expose(
      new Proxy(
        {},
        {
          get(_target, key) {
            return tableRef.value?.[key]
          },
          has(_target, key) {
            return key in (tableRef.value || {})
          }
        }
      )
    )

    return () =>
      h(
        ElTable,
        mergeProps(props, attrs, {
          ref: tableRef,
          border: props.border !== false,
          class: mergeTableClass('app-table--resizable', props.class, attrs.class)
        }),
        slots
      )
  }
})

/** 注册可拖拽列宽的 ElTable */
export function setupResizableElTable(app) {
  app.component('ElTable', ResizableElTable)
}
