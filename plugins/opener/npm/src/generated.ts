// Generated from schema.json by the Tri Gradle plugin.
// Do not edit by hand.

export interface TriRuntime {
  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;
}

export const PLUGIN_ID = "opener" as const;

export type OpenerAppHint = "DEFAULT" | "BROWSER" | "EMAIL" | "MAPS" | "PHONE" | "SMS" | "CUSTOM";

export interface OpenerResult {
  status: OpenerStatus;
  message?: string | null;
}

export type OpenerStatus = "SUCCESS" | "NO_HANDLER" | "ERROR";

export interface OpenerApi {
  canOpen(url: string): Promise<boolean>;
  openInApp(url: string): Promise<boolean>;
  openInBrowser(url: string): Promise<boolean>;
  openUrl(url: string): Promise<boolean>;
  openWithApp(url: string, appHint?: OpenerAppHint | null, packageName?: string | null): Promise<OpenerResult>;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: native runtime is not attached");
  return value;
}

export function canOpen(url: string): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.opener.canOpen", [url]);
}

export function openInApp(url: string): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.opener.openInApp", [url]);
}

export function openInBrowser(url: string): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.opener.openInBrowser", [url]);
}

export function openUrl(url: string): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.opener.openUrl", [url]);
}

export function openWithApp(url: string, appHint?: OpenerAppHint | null, packageName?: string | null): Promise<OpenerResult> {
  return runtime().invoke<OpenerResult>("plugin.opener.openWithApp", [url, appHint, packageName]);
}

