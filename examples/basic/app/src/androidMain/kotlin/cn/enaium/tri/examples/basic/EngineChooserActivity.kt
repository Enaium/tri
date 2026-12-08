package cn.enaium.tri.examples.basic

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

/**
 * Example-only startup chooser. The selected engine is passed to [BasicActivity], which picks the
 * matching Tri Android WebView strategy.
 */
class EngineChooserActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlertDialog.Builder(this)
            .setTitle("Choose WebView engine")
            .setItems(arrayOf("System WebView", "GeckoView")) { _, which ->
                val engine = if (which == 0) ENGINE_WEBVIEW else ENGINE_GECKOVIEW
                startActivity(
                    Intent(this, BasicActivity::class.java)
                        .putExtra(EXTRA_ENGINE, engine),
                )
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }

    companion object {
        const val EXTRA_ENGINE = "tri.example.engine"
        const val ENGINE_WEBVIEW = "webview"
        const val ENGINE_GECKOVIEW = "geckoview"
    }
}
