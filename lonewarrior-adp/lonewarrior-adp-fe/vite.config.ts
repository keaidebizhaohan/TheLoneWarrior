import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import { resolve } from 'node:path';

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src'),
    },
  },
  build: {
    chunkSizeWarningLimit: 900,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('@ant-design/icons')) {
              return 'antd-icons-vendor';
            }
            if (id.includes('ant-design-vue')) {
              return 'antd-vendor';
            }
            if (id.includes('vue') || id.includes('pinia')) {
              return 'vue-vendor';
            }
            return 'utils-vendor';
          }
          return undefined;
        },
      },
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api/adp': {
        target: process.env.VITE_ADP_BACKEND_URL || 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
      '/open-api': {
        target: process.env.VITE_ADP_BACKEND_URL || 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
    },
  },
});
