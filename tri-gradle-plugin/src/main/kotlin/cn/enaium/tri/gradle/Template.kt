/*
 * Copyright (c) 2026 Enaium
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package cn.enaium.tri.gradle

import java.nio.charset.StandardCharsets

/**
 * Loads packaging templates from the plugin resources and replaces `{{name}}` placeholders.
 *
 * Templates live under `templates/` so generated files can be reviewed as ordinary WXS, plist,
 * desktop, RPM, Flatpak, or shell files instead of Kotlin string builders.
 */
internal object Template {
    private val placeholder = Regex("""\{\{([A-Za-z0-9_]+)}}""")

    fun load(name: String): String {
        val stream = Template::class.java.getResourceAsStream("templates/$name")
            ?: error("tri: missing packaging template: $name")
        return stream.use { input ->
            input.reader(StandardCharsets.UTF_8).buffered().use { reader -> reader.readText() }
        }
    }

    fun render(name: String, values: Map<String, String>): String =
        placeholder.replace(load(name)) { match ->
            val key = match.groupValues[1]
            values[key] ?: error("tri: missing '$key' for packaging template: $name")
        }
}
