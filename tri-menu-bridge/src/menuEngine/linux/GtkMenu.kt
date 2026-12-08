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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)

package cn.enaium.tri.menu.bridge

import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import platform.posix.RTLD_LAZY
import platform.posix.dlopen
import platform.posix.dlsym

private typealias GtkWindowListToplevels = CFunction<() -> COpaquePointer?>
private typealias GtkWindowGetChild = CFunction<(COpaquePointer?) -> COpaquePointer?>
private typealias GtkWindowGetApplication = CFunction<(COpaquePointer?) -> COpaquePointer?>
private typealias GtkWidgetGetVisible = CFunction<(COpaquePointer?) -> Int>
private typealias GtkBoxPrepend = CFunction<(COpaquePointer?, COpaquePointer?) -> Unit>
private typealias GtkPopoverMenuBarNew = CFunction<(COpaquePointer?) -> COpaquePointer?>
private typealias GtkWidgetUnparent = CFunction<(COpaquePointer?) -> Unit>
private typealias GtkWidgetGetFirstChild = CFunction<(COpaquePointer?) -> COpaquePointer?>
private typealias GtkWidgetGetNextSibling = CFunction<(COpaquePointer?) -> COpaquePointer?>
private typealias GtkBoxGetType = CFunction<() -> ULong>
private typealias GTypeCheckInstanceIsA = CFunction<(COpaquePointer?, ULong) -> Int>
private typealias GMenuNew = CFunction<() -> COpaquePointer?>
private typealias GMenuAppend = CFunction<(COpaquePointer?, CPointer<ByteVar>?, CPointer<ByteVar>?) -> Unit>
private typealias GMenuAppendSubmenu = CFunction<(COpaquePointer?, CPointer<ByteVar>?, COpaquePointer?) -> Unit>
private typealias GSimpleActionNew = CFunction<(CPointer<ByteVar>?, COpaquePointer?) -> COpaquePointer?>
private typealias GSimpleActionSetEnabled = CFunction<(COpaquePointer?, Int) -> Unit>
private typealias GActionMapAddAction = CFunction<(COpaquePointer?, COpaquePointer?) -> Unit>
private typealias GActionMapRemoveAction = CFunction<(COpaquePointer?, CPointer<ByteVar>?) -> Unit>
private typealias GActionGetName = CFunction<(COpaquePointer?) -> CPointer<ByteVar>?>
private typealias GObjectUnref = CFunction<(COpaquePointer?) -> Unit>
private typealias GListLength = CFunction<(COpaquePointer?) -> UInt>
private typealias GListNthData = CFunction<(COpaquePointer?, UInt) -> COpaquePointer?>
private typealias GListFree = CFunction<(COpaquePointer?) -> Unit>
private typealias GSignalConnect = CFunction<(
    COpaquePointer?,
    CPointer<ByteVar>?,
    COpaquePointer?,
    COpaquePointer?,
    COpaquePointer?,
    Int,
) -> ULong>
private typealias GActionActivate = CFunction<(COpaquePointer?, COpaquePointer?, COpaquePointer?) -> Unit>

private class GtkFunctions(
    private val gtk: COpaquePointer?,
    private val gio: COpaquePointer?,
    private val gobject: COpaquePointer?,
    private val glib: COpaquePointer?,
) {
    val windowListToplevels = lookup<GtkWindowListToplevels>(gtk, "gtk_window_list_toplevels")
    val windowGetChild = lookup<GtkWindowGetChild>(gtk, "gtk_window_get_child")
    val windowGetApplication = lookup<GtkWindowGetApplication>(gtk, "gtk_window_get_application")
    val widgetGetVisible = lookup<GtkWidgetGetVisible>(gtk, "gtk_widget_get_visible")
    val boxPrepend = lookup<GtkBoxPrepend>(gtk, "gtk_box_prepend")
    val popoverMenuBarNew = lookup<GtkPopoverMenuBarNew>(gtk, "gtk_popover_menu_bar_new_from_model")
    val widgetUnparent = lookup<GtkWidgetUnparent>(gtk, "gtk_widget_unparent")
    val widgetGetFirstChild = lookup<GtkWidgetGetFirstChild>(gtk, "gtk_widget_get_first_child")
    val widgetGetNextSibling = lookup<GtkWidgetGetNextSibling>(gtk, "gtk_widget_get_next_sibling")
    val boxGetType = lookup<GtkBoxGetType>(gtk, "gtk_box_get_type")

    val menuNew = lookup<GMenuNew>(gio, "g_menu_new")
    val menuAppend = lookup<GMenuAppend>(gio, "g_menu_append")
    val menuAppendSubmenu = lookup<GMenuAppendSubmenu>(gio, "g_menu_append_submenu")
    val simpleActionNew = lookup<GSimpleActionNew>(gio, "g_simple_action_new")
    val simpleActionSetEnabled = lookup<GSimpleActionSetEnabled>(gio, "g_simple_action_set_enabled")
    val actionMapAddAction = lookup<GActionMapAddAction>(gio, "g_action_map_add_action")
    val actionMapRemoveAction = lookup<GActionMapRemoveAction>(gio, "g_action_map_remove_action")
    val actionGetName = lookup<GActionGetName>(gio, "g_action_get_name")
    val signalConnect = lookup<GSignalConnect>(gobject, "g_signal_connect_data")
    val objectUnref = lookup<GObjectUnref>(gobject, "g_object_unref")

    val typeCheckInstanceIsA = lookup<GTypeCheckInstanceIsA>(gobject, "g_type_check_instance_is_a")

    val listLength = lookup<GListLength>(glib, "g_list_length")
    val listNthData = lookup<GListNthData>(glib, "g_list_nth_data")
    val listFree = lookup<GListFree>(glib, "g_list_free")
}

private var functions: GtkFunctions? = null
private var menuBar: COpaquePointer? = null
private var application: COpaquePointer? = null
private var actionCallback: ((String) -> Unit)? = null
private val actionNames = mutableListOf<String>()

internal fun installGtkMenu(menu: MenuModel, onAction: (String) -> Unit): Boolean {
    disposeGtkMenu()
    val gtk = loadGtk() ?: return false
    val window = findWindow(gtk) ?: return false
    val box = findBox(gtk, window) ?: return false
    val app = gtk.windowGetApplication?.invoke(window) ?: return false

    val root = gtk.menuNew?.invoke() ?: return false
    val createdActions = mutableListOf<String>()
    try {
        menu.items.forEach { submenu ->
            val popup = buildMenu(gtk, submenu, app, createdActions)
            memScoped {
                gtk.menuAppendSubmenu?.invoke(root, submenu.title.cstr.ptr, popup)
            }
            popup?.let { gtk.objectUnref?.invoke(it) }
        }

        val bar = gtk.popoverMenuBarNew?.invoke(root) ?: return false
        gtk.objectUnref?.invoke(root)
        gtk.boxPrepend?.invoke(box, bar)

        menuBar = bar
        application = app
        actionCallback = onAction
        actionNames.addAll(createdActions)
        functions = gtk
        return true
    } catch (throwable: Throwable) {
        createdActions.forEach { name ->
            memScoped { gtk.actionMapRemoveAction?.invoke(app, name.cstr.ptr) }
        }
        gtk.objectUnref?.invoke(root)
        throw throwable
    }
}

internal fun disposeGtkMenu() {
    val gtk = functions
    val bar = menuBar
    if (gtk != null && bar != null) {
        gtk.widgetUnparent?.invoke(bar)
    }
    val app = application
    if (gtk != null && app != null) {
        actionNames.forEach { name ->
            memScoped { gtk.actionMapRemoveAction?.invoke(app, name.cstr.ptr) }
        }
    }
    menuBar = null
    application = null
    actionCallback = null
    actionNames.clear()
    functions = null
}

private fun buildMenu(
    gtk: GtkFunctions,
    submenu: MenuSubmenu,
    app: COpaquePointer,
    actionNames: MutableList<String>,
): COpaquePointer? {
    val popup = gtk.menuNew?.invoke() ?: return null
    submenu.items.forEach { item ->
        when (item) {
            is MenuItem.Submenu -> {
                val child = buildMenu(gtk, item.value, app, actionNames) ?: return null
                memScoped { gtk.menuAppendSubmenu?.invoke(popup, item.value.title.cstr.ptr, child) }
                gtk.objectUnref?.invoke(child)
            }

            is MenuItem.Action -> {
                if (!registerAction(gtk, app, item.id, item.enabled, actionNames)) return null
                memScoped {
                    gtk.menuAppend?.invoke(popup, item.title.cstr.ptr, "app.${item.id}".cstr.ptr)
                }
            }

            is MenuItem.Check -> {
                if (!registerAction(gtk, app, item.id, item.enabled, actionNames)) return null
                memScoped {
                    gtk.menuAppend?.invoke(popup, item.title.cstr.ptr, "app.${item.id}".cstr.ptr)
                }
            }

            MenuItem.Separator -> gtk.menuAppend?.invoke(popup, null, null)
        }
    }
    return popup
}

private fun registerAction(
    gtk: GtkFunctions,
    app: COpaquePointer,
    id: String,
    enabled: Boolean,
    actionNames: MutableList<String>,
): Boolean {
    if (id in actionNames) return true
    val action = memScoped { gtk.simpleActionNew?.invoke(id.cstr.ptr, null) } ?: return false
    gtk.actionMapAddAction?.invoke(app, action)
    gtk.simpleActionSetEnabled?.invoke(action, if (enabled) 1 else 0)
    memScoped {
        gtk.signalConnect?.invoke(
            action,
            "activate".cstr.ptr,
            staticCFunction(::onActionActivated),
            null,
            null,
            0,
        )
    }
    gtk.objectUnref?.invoke(action)
    actionNames.add(id)
    return true
}

private fun onActionActivated(action: COpaquePointer?, parameter: COpaquePointer?, data: COpaquePointer?) {
    val name = functions?.actionGetName?.invoke(action)?.toKString() ?: return
    actionCallback?.invoke(name)
}

private fun findBox(gtk: GtkFunctions, window: COpaquePointer): COpaquePointer? {
    val direct = gtk.windowGetChild?.invoke(window) ?: return null
    if (gtk.isBox(direct)) return direct
    return gtk.findBoxDescendant(direct)
}

private fun GtkFunctions.isBox(widget: COpaquePointer?): Boolean {
    if (widget == null) return false
    val boxType = boxGetType?.invoke() ?: return false
    return typeCheckInstanceIsA?.invoke(widget, boxType) != 0
}

private fun GtkFunctions.findBoxDescendant(root: COpaquePointer?): COpaquePointer? {
    var child = widgetGetFirstChild?.invoke(root)
    while (child != null) {
        if (isBox(child)) return child
        findBoxDescendant(child)?.let { return it }
        child = widgetGetNextSibling?.invoke(child)
    }
    return null
}

private fun findWindow(gtk: GtkFunctions): COpaquePointer? {
    val list = gtk.windowListToplevels?.invoke() ?: return null
    try {
        val length = gtk.listLength?.invoke(list) ?: 0u
        for (index in 0u until length) {
            val window = gtk.listNthData?.invoke(list, index) ?: continue
            if (gtk.widgetGetVisible?.invoke(window) != 0 && gtk.windowGetChild?.invoke(window) != null) {
                return window
            }
        }
        return null
    } finally {
        gtk.listFree?.invoke(list)
    }
}

private fun loadGtk(): GtkFunctions? {
    val gtk = loadLibrary("libgtk-4.so.1", "libgtk-4.so.0", "libgtk-4.so") ?: return null
    val gio = loadLibrary("libgio-2.0.so.0", "libgio-2.0.so") ?: return null
    val gobject = loadLibrary("libgobject-2.0.so.0", "libgobject-2.0.so") ?: return null
    val glib = loadLibrary("libglib-2.0.so.0", "libglib-2.0.so") ?: return null
    return GtkFunctions(gtk, gio, gobject, glib)
}

private fun loadLibrary(vararg names: String): COpaquePointer? {
    for (name in names) {
        val handle = memScoped { dlopen(name.cstr.ptr, RTLD_LAZY) }
        if (handle != null) return handle
    }
    return null
}

private inline fun <reified T : CFunction<*>> lookup(handle: COpaquePointer?, name: String): CPointer<T>? =
    handle?.let { memScoped { dlsym(it, name.cstr.ptr)?.reinterpret() } }
