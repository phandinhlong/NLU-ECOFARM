import { defineConfig } from 'vitest/config';
import { fileURLToPath, URL } from 'node:url';
import vue from '@vitejs/plugin-vue';

export default defineConfig({
  // vitest bundles its own copy of Vite (v6) while the app uses Vite 8
  // (rolldown), so the plugin instance types are not structurally identical.
  plugins: [vue() as any],
  test: {
    environment: 'jsdom',
    globals: true,
    testTimeout: 20000,
    include: ['tests/unit/**/*.spec.ts'],
    setupFiles: ['./vitest.setup.ts'],
  },
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
});