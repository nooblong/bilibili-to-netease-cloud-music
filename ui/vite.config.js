import { fileURLToPath, URL } from "node:url";
import vue from "@vitejs/plugin-vue";
import { defineConfig } from "vite";

// 本地联调时的后端地址，可通过环境变量 VITE_API_TARGET 覆盖
const apiTarget = process.env.VITE_API_TARGET || "http://127.0.0.1:8080";

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      "@": fileURLToPath(new URL("./src", import.meta.url)),
    },
  },
  server: {
    host: "0.0.0.0",
    port: 5174,
    proxy: {
      // 后端接口统一挂在 /api 前缀下，直接透传，不再重写路径
      "/api": {
        target: apiTarget,
        changeOrigin: true,
      },
    },
  },
});
