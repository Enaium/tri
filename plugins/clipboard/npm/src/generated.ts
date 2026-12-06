// Generated from schema.json by the Tri Gradle plugin.
// Do not edit by hand.

export interface TriRuntime {
  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;
}

export const PLUGIN_ID = "clipboard" as const;

export interface ClipboardApi {
  hasText(): Promise<boolean>;
  readText(): Promise<string | null>;
  writeText(text: string): Promise<void>;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: native runtime is not attached");
  return value;
}

export function hasText(): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.clipboard.hasText");
}

export function readText(): Promise<string | null> {
  return runtime().invoke<string | null>("plugin.clipboard.readText");
}

export function writeText(text: string): Promise<void> {
  return runtime().invoke<void>("plugin.clipboard.writeText", [text]);
}

