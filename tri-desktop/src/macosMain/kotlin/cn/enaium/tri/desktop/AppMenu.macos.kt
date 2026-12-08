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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package cn.enaium.tri.desktop

import cn.enaium.tri.menu.TriAccelerator
import cn.enaium.tri.menu.TriMenu
import cn.enaium.tri.menu.TriMenuItem
import kotlinx.cinterop.ObjCAction
import platform.AppKit.NSApplication
import platform.AppKit.NSControlStateValueOff
import platform.AppKit.NSControlStateValueOn
import platform.AppKit.NSEventModifierFlagCommand
import platform.AppKit.NSEventModifierFlagControl
import platform.AppKit.NSEventModifierFlagOption
import platform.AppKit.NSEventModifierFlagShift
import platform.AppKit.NSMenu
import platform.AppKit.NSMenuItem
import platform.Foundation.NSSelectorFromString
import platform.darwin.NSObject

private var retainedAppMenuActions: AppMenuActions? = null

private class AppMenuActions(private val onAction: (String) -> Unit) : NSObject() {
    @ObjCAction
    fun menuItemClicked(sender: NSMenuItem?) {
        val id = sender?.representedObject as? String ?: return
        onAction(id)
    }
}

internal actual fun installPlatformAppMenu(menu: TriMenu, onAction: (String) -> Unit): Boolean {
    val actions = AppMenuActions(onAction)
    retainedAppMenuActions = actions
    val root = NSMenu("Main")
    menu.items.forEach { root.addItem(buildSubmenu(it, actions)) }
    NSApplication.sharedApplication().mainMenu = root
    return true
}

internal actual fun disposePlatformAppMenu() {
    retainedAppMenuActions = null
    NSApplication.sharedApplication().mainMenu = null
}

private fun buildSubmenu(item: TriMenuItem.Submenu, actions: AppMenuActions): NSMenuItem =
    NSMenuItem(title = item.title, action = null, keyEquivalent = "").also { menuItem ->
        menuItem.submenu = buildItems(item.items, actions)
    }

private fun buildItems(items: List<TriMenuItem>, actions: AppMenuActions): NSMenu =
    NSMenu("").also { menu ->
        items.forEach { item ->
            when (item) {
                is TriMenuItem.Submenu -> menu.addItem(buildSubmenu(item, actions))
                is TriMenuItem.Action -> menu.addItem(
                    actionItem(item.id, item.title, item.accelerator, item.enabled, actions),
                )

                is TriMenuItem.Check -> menu.addItem(
                    actionItem(item.id, item.title, item.accelerator, item.enabled, actions).also {
                        it.state = if (item.checked) NSControlStateValueOn else NSControlStateValueOff
                    },
                )

                TriMenuItem.Separator -> menu.addItem(NSMenuItem.separatorItem())
            }
        }
    }

private fun actionItem(
    id: String,
    title: String,
    accelerator: TriAccelerator?,
    enabled: Boolean,
    actions: AppMenuActions,
): NSMenuItem = NSMenuItem(
    title = title,
    action = NSSelectorFromString("menuItemClicked:"),
    keyEquivalent = accelerator?.key?.take(1)?.lowercase().orEmpty(),
).also { item ->
    item.target = actions
    item.representedObject = id
    item.enabled = enabled
    accelerator?.let { item.keyEquivalentModifierMask = it.toModifierFlags() }
}

private fun TriAccelerator.toModifierFlags(): ULong {
    var flags = 0uL
    if (command) flags = flags or NSEventModifierFlagCommand
    if (option) flags = flags or NSEventModifierFlagOption
    if (control) flags = flags or NSEventModifierFlagControl
    if (shift) flags = flags or NSEventModifierFlagShift
    return flags
}
