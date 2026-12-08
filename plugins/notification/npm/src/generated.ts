// Generated from schema.json by the Tri Gradle plugin.
// Do not edit by hand.

export interface TriRuntime {
  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;
}

export const PLUGIN_ID = "notification" as const;

export interface NotificationOptions {
  title: string;
  body?: string | null;
}

export type NotificationPermission = "GRANTED" | "DENIED" | "DEFAULT";

export interface NotificationApi {
  isPermissionGranted(): Promise<boolean>;
  requestPermission(): Promise<NotificationPermission>;
  sendNotification(options: NotificationOptions): Promise<void>;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: native runtime is not attached");
  return value;
}

export function isPermissionGranted(): Promise<boolean> {
  return runtime().invoke<boolean>("plugin.notification.isPermissionGranted");
}

export function requestPermission(): Promise<NotificationPermission> {
  return runtime().invoke<NotificationPermission>("plugin.notification.requestPermission");
}

export function sendNotification(options: NotificationOptions): Promise<void> {
  return runtime().invoke<void>("plugin.notification.sendNotification", [options]);
}

