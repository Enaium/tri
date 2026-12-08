package cn.enaium.tri.examples.tiny

import cn.enaium.tri.android.TriAndroidActivity

class TinyActivity : TriAndroidActivity() {
    override fun createRuntime() = tinyRuntime()
}
