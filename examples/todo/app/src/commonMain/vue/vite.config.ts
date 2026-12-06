import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  build: {
    outDir: "../resources",
    emptyOutDir: true,
    assetsDir: "assets",
  },
  server: {
    port: 5174,
  },
});
