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

import cn.enaium.tri.annotations.TriApi
import kotlinx.serialization.Serializable

/** RPC surface generated and registered for the fs plugin. */
@TriApi(name = "fs", rpcPrefix = "plugin.fs")
public interface FsApi {
    /** Lists the app-private and picked roots registered in this plugin instance. */
    public suspend fun roots(): List<FsRootInfo>

    /** Releases a root returned by [openDirectoryPicker]. */
    public suspend fun releaseRoot(root: String): Boolean

    /**
     * Mirrors FileKit.openFilePicker.
     *
     * `type` selects FileKitType; `extensions` applies to [FsFileType.FILE]. `mode` selects single
     * or multiple selection. Selected files are exposed through a newly registered picked root.
     */
    public suspend fun openFilePicker(
        type: FsFileType? = null,
        extensions: List<String>? = null,
        mode: FsFilePickerMode? = null,
        maxItems: Int? = null,
        initialPath: String? = null,
        initialRoot: String? = null,
        title: String? = null,
    ): List<FsPickedFile>

    /** Mirrors FileKit.openDirectoryPicker. */
    public suspend fun openDirectoryPicker(
        initialPath: String? = null,
        initialRoot: String? = null,
        title: String? = null,
    ): FsRootInfo?

    /** Mirrors FileKit.openFileSaver. */
    public suspend fun openFileSaver(
        suggestedName: String,
        defaultExtension: String? = null,
        allowedExtensions: List<String>? = null,
        initialPath: String? = null,
        initialRoot: String? = null,
        title: String? = null,
    ): FsPickedFile?

    /** Aggregated metadata; individual FileKit-style getters are also available. */
    public suspend fun info(path: String, root: String? = null): FsEntry

    public suspend fun exists(path: String, root: String? = null): Boolean

    public suspend fun isDirectory(path: String, root: String? = null): Boolean

    public suspend fun isRegularFile(path: String, root: String? = null): Boolean

    public suspend fun size(path: String, root: String? = null): Long

    public suspend fun sizeRecursively(path: String, root: String? = null): Long

    public suspend fun name(path: String, root: String? = null): String

    public suspend fun mimeType(path: String, root: String? = null): String?

    public suspend fun lastModified(path: String, root: String? = null): Long?

    public suspend fun createdAt(path: String, root: String? = null): Long?

    public suspend fun list(path: String, root: String? = null): List<FsEntry>

    /** Mirrors PlatformFile.walk(maxDepth); null means unlimited. */
    public suspend fun walk(
        path: String,
        maxDepth: Int? = null,
        root: String? = null,
    ): List<FsEntry>

    public suspend fun readString(path: String, root: String? = null): String

    public suspend fun writeString(
        path: String,
        string: String,
        append: Boolean? = null,
        create: Boolean? = null,
        root: String? = null,
    )

    public suspend fun readBytes(path: String, root: String? = null): ByteArray

    public suspend fun writeBytes(
        path: String,
        bytes: ByteArray,
        append: Boolean? = null,
        create: Boolean? = null,
        root: String? = null,
    )

    public suspend fun createDirectories(
        path: String,
        mustCreate: Boolean? = null,
        root: String? = null,
    )

    public suspend fun createFile(
        path: String,
        overwrite: Boolean? = null,
        root: String? = null,
    )

    public suspend fun delete(
        path: String,
        mustExist: Boolean? = null,
        recursively: Boolean? = null,
        root: String? = null,
    ): Boolean

    public suspend fun copyTo(
        source: String,
        destination: String,
        overwrite: Boolean? = null,
        sourceRoot: String? = null,
        destinationRoot: String? = null,
    )

    public suspend fun copyRecursively(
        source: String,
        destination: String,
        overwrite: Boolean? = null,
        sourceRoot: String? = null,
        destinationRoot: String? = null,
    )

    public suspend fun atomicMove(
        source: String,
        destination: String,
        overwrite: Boolean? = null,
        sourceRoot: String? = null,
        destinationRoot: String? = null,
    )

    public suspend fun truncate(path: String, length: Long, root: String? = null)
}

/** Serializable replacement for FileKitType. */
@Serializable
public enum class FsFileType {
    FILE,
    IMAGE,
    VIDEO,
    IMAGE_AND_VIDEO,
}

/** Serializable replacement for FileKitMode.Single/Multiple. */
@Serializable
public enum class FsFilePickerMode {
    SINGLE,
    MULTIPLE,
}

/** A file selected through a picker or saver. [path] is relative to [root]. */
@Serializable
public data class FsPickedFile(
    public val root: String,
    public val path: String,
    public val name: String,
)

/** Metadata for a file or directory exposed by the plugin. */
@Serializable
public data class FsEntry(
    public val path: String,
    public val name: String,
    public val directory: Boolean,
    public val size: Long,
    public val mimeType: String?,
    public val lastModified: Long?,
    public val createdAt: Long?,
)

/** A named root: an app-private directory or a directory chosen by the user. */
@Serializable
public data class FsRootInfo(
    public val id: String,
    public val name: String,
    public val path: String,
    public val kind: String,
)
