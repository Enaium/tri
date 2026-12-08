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

package cn.enaium.tri.desktop

import cn.enaium.tri.menu.TriMenu

/** Desktop-only window configuration. */
public data class TriDesktopConfig(
    /** Platform application id (GTK application id on Linux). */
    public val applicationId: String = "cn.enaium.tri.desktop",
    public val title: String = "Tri Application",
    public val width: Int = 1000,
    public val height: Int = 720,
    public val minWidth: Int? = null,
    public val minHeight: Int? = null,
    public val maxWidth: Int? = null,
    public val maxHeight: Int? = null,
    public val resizable: Boolean = true,
    public val alwaysOnTop: Boolean = false,
    /** Removes native window decorations. */
    public val frameless: Boolean = false,
    /** Raw PNG/JPEG bytes used as the window icon. */
    public val icon: ByteArray? = null,
    public val devTools: Boolean = false,
    public val contextMenu: Boolean = false,
    public val quitOnLastWindowClosed: Boolean = true,
    /** Installs this application-level menu on desktop targets. */
    public val menu: TriMenu? = null,
)
