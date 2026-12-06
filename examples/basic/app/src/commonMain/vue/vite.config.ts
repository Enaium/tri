import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";

export default defineConfig({
  plugins: [vue()],
  build: {
    // Relative to this directory: example/src/commonMain/resources.
    outDir: "../resources",
    emptyOutDir: true,
    assetsDir: "assets",
  },
  server: {
    port: 5173,
  },
});
