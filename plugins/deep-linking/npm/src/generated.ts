// Generated from schema.json by the Tri Gradle plugin.
// Do not edit by hand.

export interface TriRuntime {
  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;
}

export const PLUGIN_ID = "deep-linking" as const;

export interface DeepLinkInfo {
  raw: string;
  scheme: string;
  host: string;
  path: string;
  pathSegments: string[];
  queryParams: Record<string, string>;
  fragment: string | null;
  timestamp: string;
}

export interface DeepLinkingApi {
  clear(): Promise<void>;
  handle(uri: string): Promise<DeepLinkInfo>;
  lastLink(): Promise<DeepLinkInfo | null>;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: native runtime is not attached");
  return value;
}

export function clear(): Promise<void> {
  return runtime().invoke<void>("plugin.deep-linking.clear");
}

export function handle(uri: string): Promise<DeepLinkInfo> {
  return runtime().invoke<DeepLinkInfo>("plugin.deep-linking.handle", [uri]);
}

export function lastLink(): Promise<DeepLinkInfo | null> {
  return runtime().invoke<DeepLinkInfo | null>("plugin.deep-linking.lastLink");
}

