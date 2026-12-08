package cn.enaium.tri.examples.todo

import android.os.Build
import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.android.GeckoViewTriWebView
import cn.enaium.tri.android.TriAndroidActivity
import cn.enaium.tri.android.TriAndroidWebViewStrategy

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

    override fun createWebView(runtime: TriRuntime): TriAndroidWebViewStrategy =
        if (intent.getStringExtra(EngineChooserActivity.EXTRA_ENGINE) == EngineChooserActivity.ENGINE_GECKOVIEW) {
            GeckoViewTriWebView(this, runtime.config)
        } else {
            super.createWebView(runtime)
        }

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
