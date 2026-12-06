package cn.enaium.tri.examples.basic

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.desktop.TriDesktopApplication
import cn.enaium.tri.desktop.TriDesktopConfig

/** Shared JVM/Kotlin-Native desktop entry point. */
public fun main() {
    val runtime = TriRuntime(
        config = TriConfig(
            appId = "cn.enaium.tri.examples.basic",
            debug = true,
            entry = "index.html",
        ),
        resources = basicResources,
    )

    TriDesktopApplication(
        runtime = runtime,
        config = TriDesktopConfig(
            title = "Tri Basic",
            width = 1100,
            height = 760,
            devTools = true,
        ),
    ).run {
        installBasic()
    }
}

internal actual fun TriRuntime.registerGeneratedApis() {
    cn.enaium.tri.generated.AppApiTriAdapter.register(rpc, BasicAppApi())
}
