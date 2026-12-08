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

package cn.enaium.tri.plugin.fs

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.atomicMove
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.copyRecursively
import io.github.vinceglb.filekit.copyTo
import io.github.vinceglb.filekit.createDirectories
import io.github.vinceglb.filekit.createdAt
import io.github.vinceglb.filekit.delete
import io.github.vinceglb.filekit.div
import io.github.vinceglb.filekit.exists
import io.github.vinceglb.filekit.filesDir
import io.github.vinceglb.filekit.isDirectory
import io.github.vinceglb.filekit.lastModified
import io.github.vinceglb.filekit.list
import io.github.vinceglb.filekit.mimeType
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.parent
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.size
import io.github.vinceglb.filekit.sizeRecursively
import io.github.vinceglb.filekit.write
import io.github.vinceglb.filekit.writeString
import io.github.vinceglb.filekit.dialogs.init
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
internal actual fun directoryPickerSettings(title: String?): FileKitDialogSettings = FileKitDialogSettings()

internal actual val fileSystemPlatform: FileSystemPlatform = object : FileSystemPlatform {
    override fun initialize(appId: String) {
        // FileKit core initializes through Android App Startup.
    }

    override fun prepareDialogs(host: Any?) {
        val activity = host as? androidx.activity.ComponentActivity
            ?: error("FileKit dialogs require a ComponentActivity platformContext")
        FileKit.init(activity)
    }

    override suspend fun <T> runDialog(block: suspend () -> T): T =
        withContext(Dispatchers.Main) { block() }

    override fun root(area: FileSystemArea): PlatformFile = when (area) {
        FileSystemArea.FILES -> FileKit.filesDir
        FileSystemArea.CACHE -> FileKit.cacheDir
    }

    override fun child(parent: PlatformFile, child: String): PlatformFile = parent / child
    override fun parent(file: PlatformFile): PlatformFile? = file.parent()
    override fun exists(file: PlatformFile): Boolean = file.exists()
    override fun list(file: PlatformFile): List<PlatformFile> = file.list()
    override fun isDirectory(file: PlatformFile): Boolean = file.isDirectory()
    override fun name(file: PlatformFile): String = file.name
    override fun size(file: PlatformFile): Long = file.size()
    override fun createDirectories(file: PlatformFile) = file.createDirectories()
    override suspend fun delete(file: PlatformFile, recursive: Boolean) =
        file.delete(mustExist = true, recursively = recursive)
    override suspend fun writeBytes(file: PlatformFile, bytes: ByteArray) = file write bytes
    override suspend fun writeText(file: PlatformFile, text: String) = file.writeString(text)
    override suspend fun readBytes(file: PlatformFile): ByteArray = file.readBytes()
    override suspend fun readText(file: PlatformFile): String = file.readString()
    override fun mimeType(file: PlatformFile): String? = file.mimeType()?.toString()
    override fun lastModified(file: PlatformFile): Long? = file.lastModified().toEpochMilliseconds()
    override fun createdAt(file: PlatformFile): Long? = file.createdAt()?.toEpochMilliseconds()
    override suspend fun sizeRecursively(file: PlatformFile): Long = file.sizeRecursively()
    override suspend fun copy(source: PlatformFile, destination: PlatformFile, overwrite: Boolean) {
        if (source.isDirectory()) {
            source.copyRecursively(destination, overwrite)
        } else {
            source.copyTo(destination)
        }
    }
    override suspend fun move(source: PlatformFile, destination: PlatformFile) =
        source.atomicMove(destination)
}
