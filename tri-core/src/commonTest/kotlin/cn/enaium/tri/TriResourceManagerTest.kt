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

package cn.enaium.tri

import cn.enaium.tri.resource.MemoryResourceProvider
import cn.enaium.tri.resource.TriResource
import cn.enaium.tri.resource.TriResourceManager
import cn.enaium.tri.resource.TriResourceProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TriResourceManagerTest {
    private val provider = MemoryResourceProvider(
        mapOf(
            "index.html" to "<html></html>".encodeToByteArray(),
            "assets/app.js" to "console.log(1)".encodeToByteArray(),
            "assets/app.css" to "body{}".encodeToByteArray(),
        ),
    )

    private val manager = TriResourceManager(provider, TriConfig())

    @Test
    fun rootMapsToEntry() {
        val resource = manager.resolve("/")
        assertEquals("<html></html>", resource?.bytes?.decodeToString())
        assertEquals("text/html; charset=utf-8", resource?.mimeType)
    }

    @Test
    fun queryAndFragmentAreIgnored() {
        assertEquals(
            "console.log(1)",
            manager.resolve("/assets/app.js?v=2#top")?.bytes?.decodeToString(),
        )
    }

    @Test
    fun extensionDeterminesMimeType() {
        assertEquals("text/css; charset=utf-8", manager.resolve("/assets/app.css")?.mimeType)
    }

    @Test
    fun extensionlessPathsFallBackToEntry() {
        assertEquals("<html></html>", manager.resolve("/users/42")?.bytes?.decodeToString())
    }

    @Test
    fun missingFileDoesNotFallBack() {
        assertNull(manager.resolve("/assets/missing.js"))
    }

    @Test
    fun traversalIsRejected() {
        assertNull(manager.resolve("/../secret"))
        assertNull(manager.resolve("/assets/../../secret"))
        assertNull(manager.resolve("/%2e%2e/secret"))
    }

    @Test
    fun providerMimeTypeWins() {
        val custom = object : TriResourceProvider {
            override fun get(path: String): TriResource? = TriResource(
                bytes = "data".encodeToByteArray(),
                mimeType = "application/x-custom",
            )
        }
        val manager = TriResourceManager(custom, TriConfig())
        assertEquals("application/x-custom", manager.resolve("/anything").resourceMime())
    }

    private fun TriResource?.resourceMime(): String? = this?.mimeType
}
