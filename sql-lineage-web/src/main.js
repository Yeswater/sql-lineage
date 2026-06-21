import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import { setupHasPermi } from './directives/hasPermi'
import './styles/variables.css'
import './styles/dark.css'
import './styles/table.css'
import './styles/page-ui.css'
import './styles/ali-hub.css'
import { setupResizableElTable } from './plugins/resizableElTable.js'

const app = createApp(App)

const pinia = createPinia()
app.use(pinia)

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

setupHasPermi(app)

app.use(ElementPlus, { locale: zhCn })
setupResizableElTable(app)
app.use(router)

// 恢复上次主题
const savedTheme = localStorage.getItem('theme')
if (savedTheme === 'true') {
  document.documentElement.classList.add('dark')
}

app.mount('#app')
