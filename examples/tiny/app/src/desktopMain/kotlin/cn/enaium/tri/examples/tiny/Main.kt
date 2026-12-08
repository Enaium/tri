package cn.enaium.tri.examples.tiny

import cn.enaium.tri.desktop.TriDesktopApplication
import cn.enaium.tri.desktop.TriDesktopConfig

fun main() {
    TriDesktopApplication(
        runtime = tinyRuntime(),
        config = TriDesktopConfig(title = "Tri Tiny"),
    ).run()
}
