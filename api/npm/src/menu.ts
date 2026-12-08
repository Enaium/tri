/**
 * Built-in application menu API.
 *
 * The package owns the JavaScript-side menu tree and actions. Native menu changes are applied
 * through the reserved `menu.set` / `menu.clear` desktop RPC methods. Menu clicks arrive through
 * the existing `tri:menu` runtime event.
 */

interface TriRuntime {
  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;
  listen(event: string, handler: (payload: unknown) => void): () => void;
}

function runtime(): TriRuntime {
  const value = (globalThis as { tri?: TriRuntime }).tri;
  if (!value) throw new Error("tri: the native runtime is not attached");
  return value;
}

export interface AcceleratorOptions {
  key: string;
  command?: boolean;
  option?: boolean;
  control?: boolean;
  shift?: boolean;
}

export interface MenuItemOptions {
  id?: string;
  text: string;
  action?: () => void;
  enabled?: boolean;
  checked?: boolean;
  accelerator?: AcceleratorOptions;
}

export interface SeparatorOptions {
  item: "Separator";
}

export interface SubmenuOptions {
  text: string;
  items?: MenuNodeOptions[];
  enabled?: boolean;
}

export type MenuNodeOptions = MenuItemOptions | SeparatorOptions | SubmenuOptions;

export interface MenuOptions {
  items: Array<MenuNodeOptions | Submenu>;
}

type ActionNode = {
  kind: "action" | "check";
  id: string;
  text: string;
  enabled: boolean;
  checked: boolean;
  action?: () => void;
  accelerator?: AcceleratorOptions;
};

type SeparatorNode = {
  kind: "separator";
  id: string;
};

type SubmenuNode = {
  kind: "submenu";
  id: string;
  text: string;
  enabled: boolean;
  items: MenuNode[];
};

type MenuNode = ActionNode | SeparatorNode | SubmenuNode;

interface NativeCallback {
  node: ActionNode;
  owner: Menu;
}

let menuCounter = 0;
let itemCounter = 0;
let listenerInstalled = false;
let activeMenu: Menu | null = null;
const nativeCallbacks = new Map<string, NativeCallback>();

function ensureMenuListener(): void {
  if (listenerInstalled) return;
  listenerInstalled = true;
  runtime().listen("tri:menu", (payload) => {
    if (typeof payload !== "object" || payload === null) return;
    const id = (payload as { id?: unknown }).id;
    if (typeof id !== "string") return;
    const entry = nativeCallbacks.get(id);
    if (!entry) return;

    if (entry.node.kind === "check") {
      entry.node.checked = !entry.node.checked;
      void entry.owner.syncIfActive();
    }
    entry.node.action?.();
  });
}

function isSubmenuOption(value: MenuNodeOptions): value is SubmenuOptions {
  return "items" in value;
}

function makeNode(value: MenuNodeOptions | Submenu, ids: Set<string>): MenuNode {
  const fromSubmenu = value instanceof Submenu;
  if (fromSubmenu) value = (value as Submenu).toOptions();

  if ("item" in value && value.item === "Separator") {
    return { kind: "separator", id: `separator-${++itemCounter}` };
  }

  if (fromSubmenu || isSubmenuOption(value as MenuNodeOptions)) {
    const options = value as SubmenuOptions;
    const id = options.text.trim();
    if (!id) throw new Error("tri: submenu text must not be empty");
    return {
      kind: "submenu",
      id: `submenu-${++itemCounter}`,
      text: options.text,
      enabled: options.enabled ?? true,
      items: (options.items ?? []).map((item) => makeNode(item, ids)),
    };
  }

  const options = value as MenuItemOptions;
  if (typeof options.text !== "string" || options.text.length === 0) {
    throw new Error("tri: menu item text must not be empty");
  }
  const id = options.id ?? `item-${++itemCounter}`;
  if (ids.has(id)) throw new Error(`tri: duplicate menu item id '${id}'`);
  ids.add(id);
  const check = Object.prototype.hasOwnProperty.call(options, "checked");
  return {
    kind: check ? "check" : "action",
    id,
    text: options.text,
    enabled: options.enabled ?? true,
    checked: options.checked ?? false,
    action: options.action,
    accelerator: options.accelerator,
  };
}

function nativeId(prefix: string, id: string): string {
  return `${prefix}:${id}`;
}

function itemEntries(items: MenuNode[]): ActionNode[] {
  const entries: ActionNode[] = [];
  for (const item of items) {
    if (item.kind === "action" || item.kind === "check") {
      entries.push(item);
    } else if (item.kind === "submenu") {
      entries.push(...itemEntries(item.items));
    }
  }
  return entries;
}

function findItem(items: MenuNode[], id: string): ActionNode | null {
  for (const item of items) {
    if (item.kind === "action" || item.kind === "check") {
      if (item.id === id) return item;
    } else if (item.kind === "submenu") {
      const found = findItem(item.items, id);
      if (found) return found;
    }
  }
  return null;
}

function toNativeNode(node: MenuNode, prefix: string): Record<string, unknown> {
  switch (node.kind) {
    case "separator":
      return { type: "separator" };
    case "action":
      return {
        type: "action",
        id: nativeId(prefix, node.id),
        title: node.text,
        enabled: node.enabled,
        ...(node.accelerator ? { accelerator: node.accelerator } : {}),
      };
    case "check":
      return {
        type: "check",
        id: nativeId(prefix, node.id),
        title: node.text,
        checked: node.checked,
        enabled: node.enabled,
        ...(node.accelerator ? { accelerator: node.accelerator } : {}),
      };
    case "submenu":
      return {
        type: "submenu",
        title: node.text,
        items: node.items.map((item) => toNativeNode(item, prefix)),
      };
  }
}

function rootSubmenus(items: MenuNode[], prefix: string): Array<Record<string, unknown>> {
  const submenus = items
    .filter((item): item is SubmenuNode => item.kind === "submenu")
    .map((item) => toNativeNode(item, prefix));
  const loose = items.filter((item) => item.kind !== "submenu");
  if (loose.length > 0) {
    // Win32 and GTK require popup menus at the root. Keep root actions usable by grouping them
    // into an Application submenu; callers can still address them through Menu.get().
    submenus.push({
      type: "submenu",
      title: "Application",
      items: loose.map((item) => toNativeNode(item, prefix)),
    });
  }
  return submenus;
}

export class Submenu {
  readonly #options: SubmenuOptions;

  private constructor(options: SubmenuOptions) {
    this.#options = options;
  }

  static async new(options: SubmenuOptions): Promise<Submenu> {
    return new Submenu(options);
  }

  toOptions(): SubmenuOptions {
    return this.#options;
  }
}

export class MenuItem {
  readonly #owner: Menu;
  readonly #node: ActionNode;

  constructor(owner: Menu, node: ActionNode) {
    this.#owner = owner;
    this.#node = node;
  }

  get id(): string {
    return this.#node.id;
  }

  get text(): string {
    return this.#node.text;
  }

  get enabled(): boolean {
    return this.#node.enabled;
  }

  get checked(): boolean {
    return this.#node.checked;
  }

  async setText(text: string): Promise<void> {
    if (!text) throw new Error("tri: menu item text must not be empty");
    this.#node.text = text;
    await this.#owner.syncIfActive();
  }

  async setEnabled(enabled: boolean): Promise<void> {
    this.#node.enabled = enabled;
    await this.#owner.syncIfActive();
  }

  async setChecked(checked: boolean): Promise<void> {
    if (this.#node.kind !== "check") throw new Error("tri: setChecked is only valid for check items");
    this.#node.checked = checked;
    await this.#owner.syncIfActive();
  }
}

export class Menu {
  readonly #items: MenuNode[];
  readonly #prefix = `tri-menu-${++menuCounter}`;
  #closed = false;

  private constructor(items: MenuNode[]) {
    this.#items = items;
  }

  static async new(options: MenuOptions): Promise<Menu> {
    if (!Array.isArray(options.items) || options.items.length === 0) {
      throw new Error("tri: Menu.new expects at least one item");
    }
    const ids = new Set<string>();
    return new Menu(options.items.map((item) => makeNode(item, ids)));
  }

  async get(id: string): Promise<MenuItem | null> {
    const node = findItem(this.#items, id);
    return node ? new MenuItem(this, node) : null;
  }

  async setAsAppMenu(): Promise<void> {
    if (this.#closed) throw new Error("tri: menu is closed");
    ensureMenuListener();
    activeMenu = this;
    try {
      await this.#sync();
    } catch (error) {
      activeMenu = null;
      throw error;
    }
  }

  async close(): Promise<void> {
    if (this.#closed) return;
    this.#closed = true;
    this.#removeCallbacks();
    if (activeMenu === this) {
      activeMenu = null;
      await runtime().invoke("menu.clear");
    }
  }

  async [Symbol.asyncDispose](): Promise<void> {
    await this.close();
  }

  async syncIfActive(): Promise<void> {
    if (!this.#closed && activeMenu === this) await this.#sync();
  }

  async #sync(): Promise<void> {
    ensureMenuListener();
    const spec = { items: rootSubmenus(this.#items, this.#prefix) };
    this.#removeCallbacks();
    for (const node of itemEntries(this.#items)) {
      nativeCallbacks.set(nativeId(this.#prefix, node.id), { node, owner: this });
    }
    await runtime().invoke("menu.set", [spec]);
  }

  #removeCallbacks(): void {
    const prefix = `${this.#prefix}:`;
    for (const key of nativeCallbacks.keys()) {
      if (key.startsWith(prefix)) nativeCallbacks.delete(key);
    }
  }
}
