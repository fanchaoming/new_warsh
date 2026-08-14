import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    host: '0.0.0.0', // 同时监听 IPv4/IPv6，避免 localhost 解析为 127.0.0.1 时无法访问
    port: 5173,
  },
})
