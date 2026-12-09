import { defineConfig } from "vitepress";

const enSidebar = [
  {
    text: "Guide",
    items: [
      { text: "Introduction", link: "/guide/introduction" },
      { text: "Getting Started", link: "/guide/getting-started" },
      { text: "Architecture", link: "/guide/architecture" },
      { text: "Android WebView", link: "/guide/android" },
      { text: "Gradle Plugin", link: "/guide/gradle-plugin" },
      { text: "API & TypeScript", link: "/guide/api" },
    ],
  },
  {
    text: "Plugins",
    items: [
      { text: "Plugin Overview", link: "/guide/plugins" },
      { text: "File System", link: "/guide/fs" },
      { text: "Clipboard", link: "/guide/clipboard" },
      { text: "Deep Linking", link: "/guide/deep-linking" },
      { text: "Opener", link: "/guide/opener" },
      { text: "Notification", link: "/guide/notification" },
    ],
  },
];

const zhSidebar = [
  {
    text: "指南",
    items: [
      { text: "简介", link: "/zh/guide/introduction" },
      { text: "快速开始", link: "/zh/guide/getting-started" },
      { text: "架构", link: "/zh/guide/architecture" },
      { text: "Android WebView", link: "/zh/guide/android" },
      { text: "Gradle 插件", link: "/zh/guide/gradle-plugin" },
      { text: "API 与 TypeScript", link: "/zh/guide/api" },
    ],
  },
  {
    text: "插件",
    items: [
      { text: "插件概览", link: "/zh/guide/plugins" },
      { text: "文件系统", link: "/zh/guide/fs" },
      { text: "剪贴板", link: "/zh/guide/clipboard" },
      { text: "深度链接", link: "/zh/guide/deep-linking" },
      { text: "打开器", link: "/zh/guide/opener" },
      { text: "通知", link: "/zh/guide/notification" },
    ],
  },
];

export default defineConfig({
  title: "Tri",
  base: "/",
  description: "Kotlin Multiplatform WebView application framework",
  cleanUrls: true,
  lastUpdated: true,
  head: [
    ["link", { rel: "icon", type: "image/svg+xml", href: "/logo.svg" }],
    ["link", { rel: "icon", type: "image/png", sizes: "64x64", href: "/favicon.png" }],
    ["meta", { name: "theme-color", content: "#0f766e" }],
  ],
  locales: {
    root: {
      label: "English",
      lang: "en",
      themeConfig: {
        nav: [
          { text: "Guide", link: "/guide/introduction" },
          { text: "Plugins", link: "/guide/plugins" },
        ],
        sidebar: {
          "/guide/": enSidebar,
        },
      },
    },
    zh: {
      label: "简体中文",
      lang: "zh-Hans",
      link: "/zh/",
      themeConfig: {
        nav: [
          { text: "指南", link: "/zh/guide/introduction" },
          { text: "插件", link: "/zh/guide/plugins" },
        ],
        sidebar: {
          "/zh/guide/": zhSidebar,
        },
        outline: { label: "本页目录" },
        docFooter: { prev: "上一页", next: "下一页" },
        lastUpdated: { text: "最后更新于" },
        returnToTopLabel: "回到顶部",
        sidebarMenuLabel: "菜单",
        darkModeSwitchLabel: "外观",
        lightModeSwitchTitle: "切换到浅色模式",
        darkModeSwitchTitle: "切换到深色模式",
      },
    },
  },
  themeConfig: {
    logo: "/logo.svg",
    search: { provider: "local" },
    socialLinks: [
      { icon: "github", link: "https://github.com/Enaium/tri" },
    ],
  },
});
