import path from 'path'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src')
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api/v1/ws': {
        target: 'http://localhost:8080',
        ws: true,
        changeOrigin: true
      },
      '/api/v1/integration': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('element-plus') || id.includes('@element-plus')) return 'vendor-ui'
            if (id.includes('vue') || id.includes('pinia') || id.includes('vue-router')) return 'vendor-vue'
            if (id.includes('@antv/g6') || id.includes('@antv/')) return 'vendor-graph'
            if (id.includes('d3')) return 'vendor-chart'
            if (id.includes('xlsx') || id.includes('exceljs') || id.includes('file-saver')) return 'vendor-excel'
            if (id.includes('axios') || id.includes('dayjs') || id.includes('lodash-es')) return 'vendor-util'
          }
        }
      }
    },
    esbuild: {
      drop: ['console', 'debugger']
    }
  }
})
