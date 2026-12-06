package cn.enaium.tri.examples.todo

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.ios.start
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIDevice
import platform.UIKit.UIViewController

/** Creates the runtime, registers the API, then attaches a WKWebView to [viewController]. */
public fun startIos(viewController: UIViewController) {
    val runtime = TriRuntime(
        config = TriConfig(
            appId = "cn.enaium.tri.examples.todo",
            debug = true,
            entry = "index.html",
        ),
        resources = todoResources,
    )

    runtime.installTodo()
    runtime.start(viewController)
}

internal actual fun TriRuntime.registerGeneratedApis() {
    cn.enaium.tri.generated.TodoApiTriAdapter.register(rpc, TodoApiImpl(this))
}

internal actual fun platformName(): String =
    "${UIDevice.currentDevice.systemName()} ${UIDevice.currentDevice.systemVersion}"

internal actual fun processorCount(): Int =
    NSProcessInfo.processInfo.processorCount.toInt()
