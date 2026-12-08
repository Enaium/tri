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

import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings

/** Selects an app-private directory exposed to the plugin. */
public enum class FileSystemArea {
    /** Persistent application files (`FileKit.filesDir`). */
    FILES,

    /** Application cache files (`FileKit.cacheDir`). */
    CACHE,
}

internal interface FileSystemGateway {
    suspend fun info(path: String): FsEntry
    suspend fun exists(path: String): Boolean
    suspend fun list(path: String): List<FsEntry>
    suspend fun walk(path: String, maxDepth: Int): List<FsEntry>
    suspend fun sizeRecursively(path: String): Long
    suspend fun readText(path: String): String
    suspend fun writeText(path: String, contents: String)
    suspend fun readBytes(path: String): ByteArray
    suspend fun writeBytes(path: String, bytes: ByteArray)
    suspend fun createDirectory(path: String)
    suspend fun delete(path: String, recursive: Boolean): Boolean
}

/**
 * Thin platform seam over the FileKit APIs that are unavailable in commonMain.
 *
 * It is implemented by every target so the shared gateway can stay in common code.
 */
internal interface FileSystemPlatform {
    fun initialize(appId: String)
    fun prepareDialogs(host: Any?)
    fun root(area: FileSystemArea): PlatformFile
    fun child(parent: PlatformFile, child: String): PlatformFile
    fun parent(file: PlatformFile): PlatformFile?
    fun exists(file: PlatformFile): Boolean
    fun list(file: PlatformFile): List<PlatformFile>
    fun isDirectory(file: PlatformFile): Boolean
    fun name(file: PlatformFile): String
    fun size(file: PlatformFile): Long
    fun createDirectories(file: PlatformFile)
    suspend fun delete(file: PlatformFile, recursive: Boolean)
    suspend fun writeBytes(file: PlatformFile, bytes: ByteArray)
    suspend fun writeText(file: PlatformFile, text: String)
    suspend fun readBytes(file: PlatformFile): ByteArray
    suspend fun readText(file: PlatformFile): String
    fun mimeType(file: PlatformFile): String?
    fun lastModified(file: PlatformFile): Long?
    fun createdAt(file: PlatformFile): Long?
    suspend fun sizeRecursively(file: PlatformFile): Long
    suspend fun copy(source: PlatformFile, destination: PlatformFile, overwrite: Boolean)
    suspend fun move(source: PlatformFile, destination: PlatformFile)

    /**
     * Runs a native picker on the platform UI thread.
     *
     * Android's ActivityResult launch, iOS UIKit pickers, and macOS AppKit panels must be created
     * on the main thread; FileKit does not dispatch those calls itself. This must wrap only the
     * dialog, not general file I/O: iOS/macOS would block their main run loop.
     */
    suspend fun <T> runDialog(block: suspend () -> T): T = block()
}

internal expect val fileSystemPlatform: FileSystemPlatform

/** Builds platform-specific picker settings; platforms without a title setting ignore it. */
internal expect fun directoryPickerSettings(title: String?): FileKitDialogSettings
