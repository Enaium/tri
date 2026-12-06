package cn.enaium.tri.examples.todo

import android.os.Build
import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.android.TriAndroidActivity

/** Android entry point; only runtime setup and API registration live here. */
public class TodoActivity : ImmersiveTriActivity() {
    override fun createRuntime(): TriRuntime = TriRuntime(
        config = TriConfig(
            appId = "cn.enaium.tri.examples.todo",
            debug = true,
            entry = "index.html",
        ),
        resources = todoResources,
    )

    override fun configure(runtime: TriRuntime) {
        runtime.installTodo()
    }
}

internal actual fun TriRuntime.registerGeneratedApis() {
    cn.enaium.tri.generated.TodoApiTriAdapter.register(rpc, TodoApiImpl(this))
}

internal actual fun platformName(): String = "Android ${Build.VERSION.RELEASE}"

internal actual fun processorCount(): Int =
    Runtime.getRuntime().availableProcessors()
