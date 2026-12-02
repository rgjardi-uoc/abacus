import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/api/users': 'http://localhost:8081',
      '/api/admin/users': 'http://localhost:8081',
      '/api/workforce': 'http://localhost:8082',
      '/api/budgets': 'http://localhost:8083',
      '/api/scenarios': 'http://localhost:8084',
    },
  },
})
