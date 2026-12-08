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

package cn.enaium.tri.menu

/**
 * Application-level native menu tree.
 *
 * The root contains submenus only. macOS installs this as the application global menu bar;
 * actions are delivered as the `tri:menu` event with `{ "id": "..." }`.
 */
public data class TriMenu(
    public val items: List<TriMenuItem.Submenu>,
) {
    init {
        require(items.isNotEmpty()) { "TriMenu must contain at least one submenu" }
    }
}

/** A node in a [TriMenu]. */
public sealed interface TriMenuItem {
    /** A top-level or nested menu group. */
    public data class Submenu(
        public val title: String,
        public val items: List<TriMenuItem> = emptyList(),
    ) : TriMenuItem {
        init {
            require(title.isNotBlank()) { "Submenu title must not be blank" }
        }
    }

    /** A regular command item. [id] is sent in the `tri:menu` event. */
    public data class Action(
        public val id: String,
        public val title: String,
        public val accelerator: TriAccelerator? = null,
        public val enabled: Boolean = true,
    ) : TriMenuItem {
        init {
            require(id.isNotBlank()) { "Action id must not be blank" }
            require(title.isNotBlank()) { "Action title must not be blank" }
        }
    }

    /** A toggle item. [id] is sent when the user toggles it. */
    public data class Check(
        public val id: String,
        public val title: String,
        public val checked: Boolean = false,
        public val accelerator: TriAccelerator? = null,
        public val enabled: Boolean = true,
    ) : TriMenuItem {
        init {
            require(id.isNotBlank()) { "Check id must not be blank" }
            require(title.isNotBlank()) { "Check title must not be blank" }
        }
    }

    /** A native separator. */
    public data object Separator : TriMenuItem
}

/**
 * Keyboard shortcut descriptor.
 *
 * The platform adapters use the single-character [key] as their native key equivalent. AWT only
 * supports command and shift; other modifiers are rejected by the JVM adapter.
 */
public data class TriAccelerator(
    public val key: String,
    public val command: Boolean = true,
    public val option: Boolean = false,
    public val control: Boolean = false,
    public val shift: Boolean = false,
) {
    init {
        require(key.isNotEmpty()) { "Accelerator key must not be empty" }
    }
}
