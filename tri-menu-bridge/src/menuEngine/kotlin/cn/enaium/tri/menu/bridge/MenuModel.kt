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

package cn.enaium.tri.menu.bridge

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal data class MenuModel(
    val items: List<MenuSubmenu>,
)

internal data class MenuSubmenu(
    val title: String,
    val items: List<MenuItem>,
)

internal sealed interface MenuItem {
    data class Action(
        val id: String,
        val title: String,
        val accelerator: Accelerator?,
        val enabled: Boolean,
    ) : MenuItem

    data class Check(
        val id: String,
        val title: String,
        val checked: Boolean,
        val accelerator: Accelerator?,
        val enabled: Boolean,
    ) : MenuItem

    data class Submenu(val value: MenuSubmenu) : MenuItem

    data object Separator : MenuItem
}

internal data class Accelerator(
    val key: String,
    val command: Boolean,
    val option: Boolean,
    val control: Boolean,
    val shift: Boolean,
)

internal fun parseMenuJson(json: String): MenuModel {
    val root = Json.parseToJsonElement(json).jsonObject
    val submenus = (root["items"]?.jsonArray ?: JsonArray(emptyList())).mapNotNull { element ->
        val node = element.jsonObject
        if (node.string("type") != "submenu") return@mapNotNull null
        MenuSubmenu(
            title = node.string("title").orEmpty(),
            items = parseItems(node["items"]?.jsonArray ?: JsonArray(emptyList())),
        )
    }
    require(submenus.isNotEmpty()) { "menu must contain at least one submenu" }
    return MenuModel(submenus)
}

private fun parseItems(items: JsonArray): List<MenuItem> = items.map { element ->
    val node = element.jsonObject
    when (node.string("type")) {
        "submenu" -> MenuItem.Submenu(
            MenuSubmenu(
                title = node.string("title").orEmpty(),
                items = parseItems(node["items"]?.jsonArray ?: JsonArray(emptyList())),
            ),
        )

        "action" -> MenuItem.Action(
            id = node.string("id").orEmpty(),
            title = node.string("title").orEmpty(),
            accelerator = node.accelerator(),
            enabled = node.enabled(),
        )

        "check" -> MenuItem.Check(
            id = node.string("id").orEmpty(),
            title = node.string("title").orEmpty(),
            checked = node.boolean("checked"),
            accelerator = node.accelerator(),
            enabled = node.enabled(),
        )

        "separator" -> MenuItem.Separator
        else -> error("unknown menu item type")
    }
}

private fun JsonObject.accelerator(): Accelerator? = this["accelerator"]?.jsonObject?.let { node ->
    Accelerator(
        key = node.string("key").orEmpty(),
        command = node.boolean("command"),
        option = node.boolean("option"),
        control = node.boolean("control"),
        shift = node.boolean("shift"),
    )
}

private fun JsonObject.string(name: String): String? =
    this[name]?.jsonPrimitive?.contentOrNull

private fun JsonObject.boolean(name: String): Boolean =
    this[name]?.jsonPrimitive?.booleanOrNull ?: false

private fun JsonObject.enabled(): Boolean =
    this["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
