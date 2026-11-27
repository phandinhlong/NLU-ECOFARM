import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

import Components from 'unplugin-vue-components/vite'
import { BootstrapVueNextResolver } from 'bootstrap-vue-next/resolvers'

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
  // Local production preview (`npm run preview`) has no nginx in front, so mirror
  // the production /api -> WildFly proxy here. Production still uses nginx.
  preview: {
    proxy: {
      '/api': {
        target: process.env.VITE_PREVIEW_BACKEND ?? 'http://localhost:8082',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '/ecofarm_backend-1.0-SNAPSHOT/api'),
      },
    },
  },
})
