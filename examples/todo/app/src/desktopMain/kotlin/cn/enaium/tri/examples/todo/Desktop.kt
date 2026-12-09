package cn.enaium.tri.examples.todo

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.desktop.TriDesktopApplication
import cn.enaium.tri.desktop.TriDesktopConfig
import cn.enaium.tri.menu.TriAccelerator
import cn.enaium.tri.menu.TriMenu
import cn.enaium.tri.menu.TriMenuItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Shared JVM/Kotlin-Native desktop entry point. */
public fun main() {
    val runtime = TriRuntime(
        config = TriConfig(
            appId = "cn.enaium.tri.examples.todo",
            debug = true,
            entry = "index.html",
        ),
        resources = todoResources,
    )

    val application = TriDesktopApplication(
        runtime = runtime,
        config = TriDesktopConfig(
            applicationId = "cn.enaium.tri.examples.todo",
            title = "Tri Todo",
            icon = runtime.resources.resolve("logo.png")?.bytes,
            width = 1000,
            height = 720,
            devTools = true,
            menu = TriMenu(
                listOf(
                    // AppKit treats the first root submenu as the application menu.
                    TriMenuItem.Submenu(
                        "Tri Todo",
                        listOf(
                            TriMenuItem.Action("quit", "Quit", TriAccelerator("Q")),
                        ),
                    ),
                    TriMenuItem.Submenu(
                        "File",
                        listOf(
                            TriMenuItem.Action("open", "Open", TriAccelerator("O")),
                        ),
                    ),
                ),
            ),
        ),
    )

    runtime.events.on(TriDesktopApplication.MENU_EVENT) { payload ->
        when ((payload as? JsonObject)?.get("id")?.jsonPrimitive?.content) {
            "open" -> println("tri: menu open")
            "quit" -> {
                println("tri: menu quit")
                application.close()
            }
        }
    }

    application.run {
        installTodo()
    }
}

internal actual fun TriRuntime.registerGeneratedApis() {
    cn.enaium.tri.generated.TodoApiTriAdapter.register(rpc, TodoApiImpl(this))
}
