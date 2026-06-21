/**
 * 聊天消息 Markdown 渲染（markdown-it + 代码高亮）
 */
import MarkdownIt from 'markdown-it'
import hljs from 'highlight.js'

const chatMd = new MarkdownIt({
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
      return chatMd.utils.escapeHtml(str)
    }
  }
})

/**
 * 将助手/用户消息渲染为 HTML
 *
 * @param content 原始 Markdown 文本
 */
export function renderChatMarkdown(content: string): string {
  if (!content) {
    return ''
  }
  return chatMd.render(content)
}
