/**
 * Vite 构建配置。
 * - 端口：5173
 * - 代理：把 /api 开头的请求转发到后端 8088，避免开发期跨域问题。
 *   默认目标是宿主机 http://localhost:8088；
 *   Docker 开发容器内通过 VITE_PROXY_TARGET 指向服务名 http://backend:8088。
 *   注意：server.proxy 只在 `npm run dev` 生效，`vite build` 产物里没有任何转发规则；
 *   生产环境必须由 Nginx/网关承担同样的职责，见 docs/deploy.md。
 */
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  build: {
    // Element Plus 全量引入后单个 vendor chunk 较大，拆成稳定的三类便于缓存
    chunkSizeWarningLimit: 1500,
    rollupOptions: {
      output: {
        manualChunks: {
          vue: ['vue', 'vue-router', 'pinia'],
          'element-plus': ['element-plus', '@element-plus/icons-vue'],
          motion: ['@vueuse/motion']
        }
      }
    }
  },
  server: {
    port: 5173,
    // 容器内源码通过 Windows bind mount 挂载，inotify 事件不可靠，
    // 命中该环境变量时改用轮询，保证 HMR 能感知文件变化。
    watch: process.env.VITE_USE_POLLING === 'true'
      ? { usePolling: true, interval: 300 }
      : undefined,
    proxy: {
      '/api': {
        target: process.env.VITE_PROXY_TARGET || 'http://localhost:8088',
        changeOrigin: true
      }
    }
  }
})
