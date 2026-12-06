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

package cn.enaium.tri.resource

import cn.enaium.tri.TriConfig

/** A single resource served to the webview. */
public class TriResource(
    public val bytes: ByteArray,
    /** MIME type. When null, it is derived from the request path. */
    public val mimeType: String? = null,
)

/** Supplies bytes for a normalized, absolute request path such as `/assets/index.js`. */
public fun interface TriResourceProvider {
    /** Returns the resource at [path], or null when it does not exist. */
    public fun get(path: String): TriResource?

    public companion object {
        /** A provider that serves nothing. */
        public val Empty: TriResourceProvider = TriResourceProvider { null }

        /**
         * Adapts a generated embed-resource facade:
         *
         * ```kotlin
         * TriResourceProvider.fromResources(Resources.paths, Resources::readBytes)
         * ```
         *
         * [read] receives a path without the leading slash.
         */
        public fun fromResources(
            paths: List<String>,
            read: (String) -> ByteArray?,
        ): TriResourceProvider {
            val known = paths.toSet()
            return TriResourceProvider { path ->
                val key = path.removePrefix("/")
                if (key in known) read(key)?.let { TriResource(it) } else null
            }
        }
    }
}

/** Serves an in-memory map of paths (without leading slash) to bytes. */
public class MemoryResourceProvider(
    private val entries: Map<String, ByteArray>,
) : TriResourceProvider {
    private val normalized: Map<String, ByteArray> =
        entries.mapKeys { (path, _) -> "/" + path.removePrefix("/") }

    override fun get(path: String): TriResource? = normalized[path]?.let { TriResource(it) }
}

/**
 * Resolves request paths against a [TriResourceProvider].
 *
 * Rules:
 * - paths are always normalized to `/`-separated absolute paths;
 * - `..` traversal is rejected;
 * - `/` resolves to the configured entry document;
 * - extensionless paths fall back to the entry document when [TriConfig.spaFallback] is enabled;
 * - MIME types are derived from the file extension when the provider does not set one.
 */
public class TriResourceManager(
    public val provider: TriResourceProvider,
    public val config: TriConfig,
) {
    public fun resolve(requestPath: String): TriResource? {
        val path = normalize(requestPath) ?: return null

        if (path == "/") {
            return entry()
        }

        provider.get(path)?.let { return it.withMime(path) }

        if (config.spaFallback && !looksLikeFile(path)) {
            return entry()
        }

        return null
    }

    private fun entry(): TriResource? {
        val entryPath = "/" + config.entry
        return provider.get(entryPath)?.withMime(entryPath)
    }

    private fun TriResource.withMime(path: String): TriResource =
        if (mimeType != null) this else TriResource(bytes, MimeTypes.forPath(path))

    private fun looksLikeFile(path: String): Boolean {
        val name = path.substringAfterLast('/')
        return name.contains('.')
    }

    public companion object {
        /** Normalizes [raw] to an absolute path, or returns null when it is unsafe. */
        public fun normalize(raw: String): String? {
            var path = raw.substringBefore('?').substringBefore('#')
            if (path.isEmpty()) return "/"

            path = percentDecode(path) ?: return null
            path = path.replace('\\', '/')

            val segments = path.split('/')
            val result = ArrayList<String>(segments.size)
            for (segment in segments) {
                when (segment) {
                    "", "." -> Unit
                    ".." -> return null
                    else -> {
                        if (segment.indexOf('\u0000') >= 0) return null
                        result.add(segment)
                    }
                }
            }
            return "/" + result.joinToString("/")
        }

        private fun percentDecode(value: String): String? {
            if (!value.contains('%')) return value
            val out = StringBuilder(value.length)
            var index = 0
            while (index < value.length) {
                val char = value[index]
                if (char == '%') {
                    if (index + 2 >= value.length) return null
                    val high = value[index + 1].digitToIntOrNull(16) ?: return null
                    val low = value[index + 2].digitToIntOrNull(16) ?: return null
                    out.append(((high shl 4) or low).toChar())
                    index += 3
                } else {
                    out.append(char)
                    index++
                }
            }
            return out.toString()
        }
    }
}
