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

import cn.enaium.tri.menu.TriAccelerator
import cn.enaium.tri.menu.TriMenu
import cn.enaium.tri.menu.TriMenuItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Serializes the menu model for the Kotlin/Native platform bridges. */
internal fun TriMenu.toNativeMenuJson(): String = buildJsonObject {
    put("items", buildJsonArray { items.forEach { add(it.toNativeJson()) } })
}.toString()

private fun TriMenuItem.Submenu.toNativeJson(): JsonObject = buildJsonObject {
    put("type", "submenu")
    put("title", title)
    put("items", buildJsonArray { items.forEach { add(it.toNativeJson()) } })
}

private fun TriMenuItem.toNativeJson(): JsonObject = when (this) {
    is TriMenuItem.Submenu -> toNativeJson()
    is TriMenuItem.Action -> buildJsonObject {
        put("type", "action")
        put("id", id)
        put("title", title)
        put("enabled", enabled)
        accelerator?.let { put("accelerator", it.toNativeJson()) }
    }

    is TriMenuItem.Check -> buildJsonObject {
        put("type", "check")
        put("id", id)
        put("title", title)
        put("checked", checked)
        put("enabled", enabled)
        accelerator?.let { put("accelerator", it.toNativeJson()) }
    }

    TriMenuItem.Separator -> buildJsonObject { put("type", "separator") }
}

private fun cn.enaium.tri.menu.TriAccelerator.toNativeJson(): JsonObject = buildJsonObject {
    put("key", key)
    put("command", command)
    put("option", option)
    put("control", control)
    put("shift", shift)
}

/** Parses the JSON menu schema used by the built-in JavaScript menu API. */
internal fun parseNativeMenu(element: JsonElement): TriMenu {
    val root = element.jsonObject
    val items = (root["items"] as? JsonArray)?.map { parseSubmenu(it.jsonObject) }
        ?: error("menu.items is required")
    return TriMenu(items)
}

private fun parseSubmenu(node: JsonObject): TriMenuItem.Submenu {
    require(node.string("type") == "submenu") { "top-level menu entries must be submenus" }
    val title = node.string("title") ?: error("submenu title is required")
    val items = (node["items"] as? JsonArray)?.map { parseItem(it.jsonObject) } ?: emptyList()
    return TriMenuItem.Submenu(title, items)
}

private fun parseItem(node: JsonObject): TriMenuItem = when (node.string("type")) {
    "submenu" -> parseSubmenu(node)
    "separator" -> TriMenuItem.Separator
    "action" -> TriMenuItem.Action(
        id = node.string("id") ?: error("action id is required"),
        title = node.string("title") ?: error("action title is required"),
        accelerator = node.accelerator(),
        enabled = node.boolean("enabled", default = true),
    )

    "check" -> TriMenuItem.Check(
        id = node.string("id") ?: error("check id is required"),
        title = node.string("title") ?: error("check title is required"),
        checked = node.boolean("checked"),
        accelerator = node.accelerator(),
        enabled = node.boolean("enabled", default = true),
    )

    else -> error("unknown menu item type: ${node.string("type")}")
}

private fun JsonObject.accelerator(): TriAccelerator? =
    (this["accelerator"] as? JsonObject)?.let { node ->
        TriAccelerator(
            key = node.string("key") ?: error("accelerator key is required"),
            command = node.boolean("command", default = true),
            option = node.boolean("option"),
            control = node.boolean("control"),
            shift = node.boolean("shift"),
        )
    }

private fun JsonObject.string(name: String): String? =
    this[name]?.jsonPrimitive?.contentOrNull

private fun JsonObject.boolean(name: String, default: Boolean = false): Boolean =
    this[name]?.jsonPrimitive?.booleanOrNull ?: default
