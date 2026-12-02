import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // /api 로 시작하는 요청은 Spring Boot(8080)로 넘김 → 프론트 코드에서는 "/api/..."만 쓰면 됨
    proxy: {
      "/api": "http://localhost:8080",
    },
  },
});
