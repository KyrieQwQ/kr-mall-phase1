/**
 * 应用入口文件。
 * 负责创建 Vue 实例、初始化主题、注册插件与全局样式。
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import { MotionPlugin } from '@vueuse/motion'
import './styles/tokens.css'
import './styles/base.css'
import './styles/element.css'
import './styles/admin.css'
import './styles/motion.css'
import App from './App.vue'
import router from './router'
import { useTheme } from './composables/useTheme'

const app = createApp(App)

// 主题必须在挂载前初始化，与 index.html 的内联脚本协同避免闪烁
const { initTheme } = useTheme()
initTheme()

// 全量注册 Element Plus 图标组件，模板里可直接使用 <Plus /> <Search /> 等
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(createPinia())    // 状态管理
app.use(router)           // 路由
app.use(ElementPlus, { locale: zhCn })  // UI 组件库 + 中文语言包
app.use(MotionPlugin)     // 声明式动效（v-motion）
app.mount('#app')
