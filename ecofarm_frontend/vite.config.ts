import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

import Components from 'unplugin-vue-components/vite'
import { BootstrapVueNextResolver } from 'bootstrap-vue-next/resolvers'

// Backend chạy trên WildFly; cổng do instance đang chạy quyết định (hiện tại 8080,
// bản deploy cũ dùng 8082). Cả dev (npm run dev) và preview đều proxy
// /api -> /ecofarm_backend-1.0-SNAPSHOT/api để frontend luôn gọi cùng origin.
// Gọi thẳng http://localhost:8080/... sẽ bị CORS chặn (request kèm cookie).
// Đổi cổng không cần sửa file: VITE_PREVIEW_BACKEND=http://localhost:8082 npm run dev
const backendTarget = process.env.VITE_PREVIEW_BACKEND ?? 'http://localhost:8080'
const apiProxy = {
  '/api': {
    target: backendTarget,
    changeOrigin: true,
    rewrite: (path: string) => path.replace(/^\/api/, '/ecofarm_backend-1.0-SNAPSHOT/api'),
  },
}

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    vueDevTools(),
    Components({ resolvers: [BootstrapVueNextResolver()] })
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    proxy: apiProxy,
  },
  // Local production preview (`npm run preview`) has no nginx in front, so mirror
  // the production /api -> WildFly proxy here. Production still uses nginx.
  preview: {
    proxy: apiProxy,
  },
})
