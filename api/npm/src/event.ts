/*
 * Copyright (c) 2026 Enaium
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

/** Built-in Tri event names. Pass any other string for application or plugin events. */
export const TriEvent = {
  /** System bar and display cutout insets changed. Payload: `TriInsets`. */
  INSETS_CHANGED: "tri:insets",
  /** A native application menu item was clicked. Payload: `{ id: string }`. */
  MENU_CLICKED: "tri:menu",
  /** The desktop window became visible. */
  WINDOW_CREATED: "tri:window:created",
  /** The desktop window was destroyed. */
  WINDOW_DESTROYED: "tri:window:destroyed",
  /** The window was resized. Payload: `{ width: number, height: number }`. */
  WINDOW_RESIZED: "tri:window:resized",
  /** The window gained focus. Payload: `{ focused: true }`. */
  WINDOW_FOCUS: "tri:window:focus",
  /** The window lost focus. Payload: `{ focused: false }`. */
  WINDOW_BLUR: "tri:window:blur",
  /** The minimized state changed. Payload: `{ minimized: boolean }`. */
  WINDOW_MINIMIZED: "tri:window:minimized",
  /** The maximized state changed. Payload: `{ maximized: boolean }`. */
  WINDOW_MAXIMIZED: "tri:window:maximized",
  /** The window decorations changed. Payload: `{ decoration: string, value: number }`. */
  WINDOW_DECORATED: "tri:window:decorated",
} as const;

export type TriEventName = (typeof TriEvent)[keyof typeof TriEvent] | (string & {});

export interface Event<T = unknown> {
  event: string;
  id: number;
  payload: T;
}

export type EventCallback<T = unknown> = (event: Event<T>) => void;
export type UnlistenFn = () => void;

interface TriRuntime {
  listen(event: string, handler: (payload: unknown) => void): () => void;
  emit(event: string, payload?: unknown): void;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: the native runtime is not attached");
  return value;
}

let listenerId = 0;

/** Subscribes to a runtime event. The returned unlisten function is safe to call repeatedly. */
export async function listen<T = unknown>(
  event: TriEventName,
  handler: EventCallback<T>,
): Promise<UnlistenFn> {
  if (typeof event !== "string" || event.length === 0) {
    throw new TypeError("tri: listen expects an event name");
  }
  if (typeof handler !== "function") {
    throw new TypeError("tri: listen expects an event handler");
  }

  const id = ++listenerId;
  let active = true;
  const remove = runtime().listen(event, (payload) => {
    if (!active) return;
    handler({ event, id, payload: payload as T });
  });

  return () => {
    if (!active) return;
    active = false;
    remove();
  };
}

/** Subscribes to the next occurrence of an event and returns its unlisten function. */
export async function once<T = unknown>(
  event: TriEventName,
  handler: EventCallback<T>,
): Promise<UnlistenFn> {
  if (typeof event !== "string" || event.length === 0) {
    throw new TypeError("tri: once expects an event name");
  }
  if (typeof handler !== "function") {
    throw new TypeError("tri: once expects an event handler");
  }

  const id = ++listenerId;
  let active = true;
  let remove: (() => void) | null = null;

  const unlisten = () => {
    if (!active) return;
    active = false;
    remove?.();
  };

  remove = runtime().listen(event, (payload) => {
    if (!active) return;
    unlisten();
    handler({ event, id, payload: payload as T });
  });
  if (!active) remove();

  return unlisten;
}

/** Emits an event to the native runtime and local Tri event listeners. */
export async function emit<T = unknown>(event: TriEventName, payload?: T): Promise<void> {
  if (typeof event !== "string" || event.length === 0) {
    throw new TypeError("tri: emit expects an event name");
  }
  runtime().emit(event, payload);
}
