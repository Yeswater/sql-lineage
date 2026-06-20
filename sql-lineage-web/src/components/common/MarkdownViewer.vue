<template>
  <div
    class="markdown-layout"
    :class="{ 'markdown-layout--with-toc': showToc && tocItems.length > 0 }"
  >
    <aside v-if="showToc && tocItems.length > 0" class="markdown-toc">
      <div class="toc-title">目录</div>
      <nav class="toc-nav">
        <a
          v-for="item in tocItems"
          :key="item.id"
          :href="`#${item.id}`"
          class="toc-link"
          :class="`toc-link--h${item.level}`"
          @click.prevent="scrollToHeading(item.id)"
        >
          {{ item.text }}
        </a>
      </nav>
    </aside>
    <article class="markdown-viewer markdown-body" v-html="html" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import MarkdownIt from 'markdown-it'
import markdownItAnchor from 'markdown-it-anchor'
import hljs from 'highlight.js'
import 'highlight.js/styles/github.css'

const props = defineProps({
  content: { type: String, default: '' },
  /** 是否显示右侧/左侧大纲 */
  showToc: { type: Boolean, default: true }
})

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  highlight(str, lang) {
    if (lang && hljs.getLanguage(lang)) {
      try {
        return hljs.highlight(str, { language: lang, ignoreIllegals: true }).value
      } catch {
        /* fall through */
      }
    }
    try {
      return hljs.highlightAuto(str).value
    } catch {
      return md.utils.escapeHtml(str)
    }
  }
}).use(markdownItAnchor, {
  slugify: slugifyHeading
})

/** 从 Markdown 提取 h1–h3 大纲 */
const tocItems = computed(() => {
  const items = []
  if (!props.content) return items
  const tokens = md.parse(props.content, {})
  for (let i = 0; i < tokens.length; i++) {
    const token = tokens[i]
    if (token.type !== 'heading_open') continue
    const level = Number(token.tag.replace('h', ''))
    if (level > 3) continue
    const inline = tokens[i + 1]
    if (inline?.type !== 'inline') continue
    items.push({
      level,
      text: inline.content,
      id: slugifyHeading(inline.content)
    })
  }
  return items
})

const html = computed(() => {
  if (!props.content) return ''
  return md.render(props.content)
})

function slugifyHeading(text) {
  return String(text)
    .trim()
    .replace(/\s+/g, '-')
    .replace(/[^\u4e00-\u9fa5a-zA-Z0-9_-]/g, '')
    .slice(0, 64) || 'section'
}

function scrollToHeading(id) {
  const el = document.getElementById(id)
  el?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
</script>

<style scoped>
.markdown-layout {
  display: block;
}

.markdown-layout--with-toc {
  display: flex;
  gap: 24px;
  align-items: flex-start;
}

.markdown-toc {
  width: 200px;
  flex-shrink: 0;
  position: sticky;
  top: 0;
  max-height: calc(100vh - 200px);
  overflow-y: auto;
  padding: 12px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-bg-color);
}

.toc-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--el-text-color-primary);
}

.toc-nav {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.toc-link {
  display: block;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-regular);
  text-decoration: none;
}

.toc-link:hover {
  color: var(--el-color-primary);
}

.toc-link--h2 {
  padding-left: 12px;
}

.toc-link--h3 {
  padding-left: 24px;
}

.markdown-viewer {
  flex: 1;
  min-width: 0;
  line-height: 1.7;
  color: var(--el-text-color-primary);
  font-size: 14px;
}

.markdown-viewer :deep(h1) {
  font-size: 22px;
  margin: 16px 0 12px;
  scroll-margin-top: 16px;
}

.markdown-viewer :deep(h2) {
  font-size: 18px;
  margin: 14px 0 10px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  padding-bottom: 6px;
  scroll-margin-top: 16px;
}

.markdown-viewer :deep(h3) {
  font-size: 16px;
  margin: 12px 0 8px;
  scroll-margin-top: 16px;
}

.markdown-viewer :deep(p) {
  margin: 8px 0;
}

.markdown-viewer :deep(ul),
.markdown-viewer :deep(ol) {
  padding-left: 24px;
  margin: 8px 0;
}

.markdown-viewer :deep(table) {
  width: 100%;
  border-collapse: collapse;
  margin: 12px 0;
  font-size: 13px;
}

.markdown-viewer :deep(th),
.markdown-viewer :deep(td) {
  border: 1px solid var(--el-border-color);
  padding: 8px 10px;
}

.markdown-viewer :deep(pre) {
  background: var(--el-fill-color-light);
  padding: 12px;
  border-radius: 6px;
  overflow-x: auto;
  font-size: 12px;
  margin: 12px 0;
}

.markdown-viewer :deep(pre code) {
  background: transparent;
  padding: 0;
}

.markdown-viewer :deep(code) {
  background: var(--el-fill-color-light);
  padding: 2px 6px;
  border-radius: 4px;
  font-size: 12px;
}

.markdown-viewer :deep(a) {
  color: var(--el-color-primary);
}

.markdown-viewer :deep(blockquote) {
  margin: 8px 0;
  padding: 8px 12px;
  border-left: 4px solid var(--el-color-primary-light-5);
  background: var(--el-fill-color-lighter);
}
</style>
