<template>
  <div class="markdown-viewer" v-html="html" />
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  content: { type: String, default: '' }
})

/** 轻量 Markdown 渲染（标题、列表、表格、代码块） */
const html = computed(() => renderMarkdown(props.content || ''))

function escapeHtml(text) {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function renderMarkdown(md) {
  if (!md) return ''
  let text = md.replace(/\r\n/g, '\n')

  // 代码块
  text = text.replace(/```([\s\S]*?)```/g, (_, code) =>
    `<pre class="md-code"><code>${escapeHtml(code.trim())}</code></pre>`)

  const lines = text.split('\n')
  const out = []
  let inUl = false
  let inOl = false
  let inTable = false

  function closeLists() {
    if (inUl) { out.push('</ul>'); inUl = false }
    if (inOl) { out.push('</ol>'); inOl = false }
  }

  function closeTable() {
    if (inTable) { out.push('</tbody></table>'); inTable = false }
  }

  for (const raw of lines) {
    const line = raw.trimEnd()
    if (line.startsWith('|') && line.includes('|')) {
      closeLists()
      const cells = line.split('|').slice(1, -1).map(c => c.trim())
      if (cells.every(c => /^[-:]+$/.test(c))) continue
      if (!inTable) {
        out.push('<table class="md-table"><tbody>')
        inTable = true
        out.push('<tr>' + cells.map(c => `<th>${inline(c)}</th>`).join('') + '</tr>')
      } else {
        out.push('<tr>' + cells.map(c => `<td>${inline(c)}</td>`).join('') + '</tr>')
      }
      continue
    }
    closeTable()

    if (/^#{1,3}\s/.test(line)) {
      closeLists()
      const level = line.match(/^#+/)[0].length
      out.push(`<h${level}>${inline(line.replace(/^#+\s*/, ''))}</h${level}>`)
      continue
    }
    if (/^-\s/.test(line)) {
      if (!inUl) { closeLists(); out.push('<ul>'); inUl = true }
      out.push(`<li>${inline(line.slice(2))}</li>`)
      continue
    }
    if (/^\d+\.\s/.test(line)) {
      if (!inOl) { closeLists(); out.push('<ol>'); inOl = true }
      out.push(`<li>${inline(line.replace(/^\d+\.\s*/, ''))}</li>`)
      continue
    }
    if (!line) {
      closeLists()
      continue
    }
    closeLists()
    out.push(`<p>${inline(line)}</p>`)
  }
  closeLists()
  closeTable()
  return out.join('\n')
}

function inline(text) {
  return escapeHtml(text)
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/`([^`]+)`/g, '<code class="md-inline-code">$1</code>')
}
</script>

<style scoped>
.markdown-viewer {
  line-height: 1.7;
  color: var(--el-text-color-primary);
  font-size: 14px;
}
.markdown-viewer :deep(h1) { font-size: 22px; margin: 16px 0 12px; }
.markdown-viewer :deep(h2) { font-size: 18px; margin: 14px 0 10px; border-bottom: 1px solid var(--el-border-color-lighter); padding-bottom: 6px; }
.markdown-viewer :deep(h3) { font-size: 16px; margin: 12px 0 8px; }
.markdown-viewer :deep(p) { margin: 8px 0; }
.markdown-viewer :deep(ul), .markdown-viewer :deep(ol) { padding-left: 24px; margin: 8px 0; }
.markdown-viewer :deep(.md-code) {
  background: var(--el-fill-color-light);
  padding: 12px;
  border-radius: 6px;
  overflow-x: auto;
  font-size: 12px;
}
.markdown-viewer :deep(.md-inline-code) {
  background: var(--el-fill-color-light);
  padding: 2px 6px;
  border-radius: 4px;
  font-size: 12px;
}
.markdown-viewer :deep(.md-table) {
  width: 100%;
  border-collapse: collapse;
  margin: 12px 0;
  font-size: 13px;
}
.markdown-viewer :deep(.md-table th), .markdown-viewer :deep(.md-table td) {
  border: 1px solid var(--el-border-color);
  padding: 8px 10px;
}
</style>
