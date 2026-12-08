import type { DeepLinkInfo } from "./generated.js";

export * from "./generated.js";

interface TriEventRuntime {
  listen(event: string, handler: (payload: unknown) => void): () => void;
}

/**
 * Subscribes to links delivered after the plugin is installed.
 *
 * Use `lastLink()` for a link that launched the app before the webview finished loading.
 */
export function onDeepLink(handler: (link: DeepLinkInfo) => void): () => void {
  // Tri injects this object before application code runs; keep the cast at one named boundary.
  const host = globalThis as typeof globalThis & { tri?: TriEventRuntime };
  const runtime = host.tri;
  if (!runtime) throw new Error("tri: native runtime is not attached");
  return runtime.listen("plugin.deep-linking.link", (payload) => handler(payload as DeepLinkInfo));
}
