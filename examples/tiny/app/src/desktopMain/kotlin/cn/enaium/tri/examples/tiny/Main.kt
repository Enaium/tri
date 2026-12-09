package cn.enaium.tri.examples.tiny

import cn.enaium.tri.desktop.TriDesktopApplication
import cn.enaium.tri.desktop.TriDesktopConfig

fun main() {
    val runtime = tinyRuntime()
    TriDesktopApplication(
        runtime = runtime,
        config = TriDesktopConfig(
            applicationId = "cn.enaium.tri.examples.tiny",
            title = "Tri Tiny",
            icon = runtime.resources.resolve("logo.png")?.bytes,
        ),
    ).run()
}
