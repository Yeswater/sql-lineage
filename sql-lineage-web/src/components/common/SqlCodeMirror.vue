<template>
  <div class="sql-codemirror" :class="{ 'sql-codemirror--readonly': readonly }">
    <div v-if="showHeader" class="sql-codemirror__header">
      <span class="sql-codemirror__title">{{ title }}</span>
      <el-tag v-if="dialectLabel" size="small" type="info" effect="plain">{{ dialectLabel }}</el-tag>
      <el-button v-if="copyable && sql" size="small" link type="primary" @click="copySql">复制</el-button>
    </div>
    <div ref="editorHost" class="sql-codemirror__host" />
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onBeforeUnmount, computed } from 'vue'
import { EditorView, lineNumbers, highlightActiveLineGutter, highlightActiveLine, drawSelection, Decoration } from '@codemirror/view'
import { EditorState, StateEffect, StateField } from '@codemirror/state'
import { sql, PostgreSQL, MySQL, StandardSQL } from '@codemirror/lang-sql'
import { syntaxHighlighting, defaultHighlightStyle } from '@codemirror/language'
import { ElMessage } from 'element-plus'

const props = defineProps({
  /** SQL 文本 */
  sql: { type: String, default: '' },
  /** 方言：postgresql / mysql / ansi 等 */
  dialect: { type: String, default: 'postgresql' },
  /** 只读 */
  readonly: { type: Boolean, default: true },
  /** 标题 */
  title: { type: String, default: 'SQL' },
  /** 是否显示顶栏 */
  showHeader: { type: Boolean, default: true },
  /** 是否显示复制按钮 */
  copyable: { type: Boolean, default: true },
  /** 高亮字符区间 { start, end }（基于 doc 偏移） */
  highlightRange: { type: Object, default: null }
})

const setHighlightEffect = StateEffect.define()

const highlightField = StateField.define({
  create() {
    return Decoration.none
  },
  update(deco, tr) {
    for (const effect of tr.effects) {
      if (effect.is(setHighlightEffect)) {
        return effect.value
      }
    }
    return deco.map(tr.changes)
  },
  provide: f => EditorView.decorations.from(f)
})

function buildHighlightDecoration(range) {
  if (!range || range.start == null || range.end == null || range.end <= range.start) {
    return Decoration.none
  }
  return Decoration.set([
    Decoration.mark({ class: 'cm-sql-highlight-range' }).range(range.start, range.end)
  ])
}

const editorHost = ref(null)
let editorView = null

const dialectLabel = computed(() => {
  const d = (props.dialect || 'postgresql').toLowerCase()
  if (d.includes('mysql')) return 'MySQL'
  if (d.includes('ansi') || d === 'sql') return 'ANSI SQL'
  if (d.includes('postgres')) return 'PostgreSQL'
  if (d.includes('hive')) return 'Hive'
  if (d.includes('spark')) return 'Spark SQL'
  return d.toUpperCase()
})

function resolveSqlDialect() {
  const d = (props.dialect || 'postgresql').toLowerCase()
  if (d.includes('mysql')) return MySQL
  if (d.includes('ansi') || d === 'sql') return StandardSQL
  return PostgreSQL
}

function buildExtensions() {
  const extensions = [
    lineNumbers(),
    highlightActiveLineGutter(),
    highlightActiveLine(),
    drawSelection(),
    syntaxHighlighting(defaultHighlightStyle, { fallback: true }),
    sql({ dialect: resolveSqlDialect(), upperCaseKeywords: true }),
    EditorView.lineWrapping,
    highlightField,
    EditorView.theme({
      '&': {
        height: '100%',
        fontSize: '13px',
        backgroundColor: 'var(--el-fill-color-light, #f5f7fa)'
      },
      '.cm-scroller': {
        overflow: 'auto',
        fontFamily: 'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace'
      },
      '.cm-gutters': {
        backgroundColor: 'var(--el-fill-color, #f0f2f5)',
        borderRight: '1px solid var(--el-border-color-lighter, #ebeef5)'
      },
      '.cm-content': {
        padding: '8px 0'
      },
      '.cm-sql-highlight-range': {
        backgroundColor: 'rgba(250, 173, 20, 0.28)',
        borderRadius: '2px'
      }
    })
  ]
  if (props.readonly) {
    extensions.push(EditorState.readOnly.of(true))
  }
  return extensions
}

function applyHighlightRange() {
  if (!editorView) return
  const deco = buildHighlightDecoration(props.highlightRange)
  editorView.dispatch({
    effects: setHighlightEffect.of(deco)
  })
  if (props.highlightRange?.start != null) {
    editorView.dispatch({
      scrollIntoView: true,
      selection: { anchor: props.highlightRange.start, head: props.highlightRange.end ?? props.highlightRange.start }
    })
  }
}

function mountEditor() {
  if (!editorHost.value) return
  editorView?.destroy()
  editorView = new EditorView({
    state: EditorState.create({
      doc: props.sql || '',
      extensions: buildExtensions()
    }),
    parent: editorHost.value
  })
  applyHighlightRange()
}

watch(() => [props.sql, props.dialect, props.readonly, props.highlightRange], () => {
  mountEditor()
})

async function copySql() {
  if (!props.sql) return
  try {
    await navigator.clipboard.writeText(props.sql)
    ElMessage.success('SQL 已复制')
  } catch {
    ElMessage.error('复制失败')
  }
}

onMounted(mountEditor)
onBeforeUnmount(() => {
  editorView?.destroy()
  editorView = null
})
</script>

<style scoped>
.sql-codemirror {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 6px;
  overflow: hidden;
  background: var(--el-bg-color, #fff);
}

.sql-codemirror__header {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-bottom: 1px solid var(--el-border-color-lighter, #ebeef5);
  flex-shrink: 0;
}

.sql-codemirror__title {
  font-weight: 600;
  font-size: 13px;
}

.sql-codemirror__host {
  flex: 1;
  min-height: 240px;
  overflow: hidden;
}

.sql-codemirror--readonly .sql-codemirror__host :deep(.cm-focused) {
  outline: none;
}
</style>
