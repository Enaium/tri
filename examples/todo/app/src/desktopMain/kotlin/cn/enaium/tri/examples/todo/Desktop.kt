package cn.enaium.tri.examples.todo

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.desktop.TriDesktopApplication
import cn.enaium.tri.desktop.TriDesktopConfig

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

    TriDesktopApplication(
        runtime = runtime,
        config = TriDesktopConfig(
            title = "Tri Todo",
            width = 1000,
            height = 720,
            devTools = true,
        ),
    ).run {
        installTodo()
    }
}

internal actual fun TriRuntime.registerGeneratedApis() {
    cn.enaium.tri.generated.TodoApiTriAdapter.register(rpc, TodoApiImpl(this))
}
