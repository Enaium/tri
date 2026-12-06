package cn.enaium.tri.examples.basic

import android.os.Build
import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.android.TriAndroidActivity

/** Android entry point; only runtime setup and API registration live here. */
public class BasicActivity : ImmersiveTriActivity() {
    override fun createRuntime(): TriRuntime = TriRuntime(
        config = TriConfig(
            appId = "cn.enaium.tri.examples.basic",
            debug = true,
            entry = "index.html",
        ),
        resources = basicResources,
    )

    override fun configure(runtime: TriRuntime) {
        runtime.installBasic()
    }
}

internal actual fun TriRuntime.registerGeneratedApis() {
    cn.enaium.tri.generated.AppApiTriAdapter.register(rpc, BasicAppApi())
}

internal actual fun platformName(): String = "Android ${Build.VERSION.RELEASE}"

internal actual fun processorCount(): Int =
    Runtime.getRuntime().availableProcessors()
