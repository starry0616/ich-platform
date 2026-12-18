import { createApp } from 'vue'
import { createPinia } from 'pinia'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import './assets/styles/global.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import revealDirective from './directives/reveal'

const app = createApp(App)

// 注册全部 Element Plus 图标（全局可用，无需按组件单独 import）
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(createPinia())
app.use(router)
// 滚动揭示指令：v-reveal
app.directive('reveal', revealDirective)
// Element Plus 组件由 unplugin-vue-components 按需自动导入
// 全局配置通过 ConfigProvider 提供（见 App.vue）
// 中文语言包和全局样式已加载

app.mount('#app')
