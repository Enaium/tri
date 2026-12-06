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

import cn.enaium.tri.plugin.TriPlugin
import cn.enaium.tri.plugin.TriPluginContext

/**
 * Exposes app-private storage, FileKit-style file operations, and native pickers to JavaScript.
 *
 * Paths are relative, POSIX-style paths. Absolute paths, `..`, empty segments, backslashes, drive
 * separators, and NUL bytes are rejected.
 *
 * Every path method accepts an optional `root` argument at the end. It defaults to `"files"`, or
 * `"cache"` when this plugin is constructed with [FileSystemArea.CACHE]; the built-in roots are
 * `"files"` and `"cache"`. Use [openDirectoryPicker] to register a selected directory as a
 * `picked-*` root, and [releaseRoot] to drop it. [openFilePicker] and [openFileSaver] register the
 * selected file's parent as a picked root and return root-relative paths.
 *
 * Picker parameters mirror FileKit where possible. [FsFileType] replaces FileKitType with a
 * serializable enum; [FsFilePickerMode] replaces FileKitMode.Single/Multiple.
 *
 * Methods:
 *
 * | Method | Arguments |
 * | --- | --- |
 * | `roots` | none |
 * | `releaseRoot` | `root` |
 * | `openFilePicker` | `type?`, `extensions?`, `mode?`, `maxItems?`, `initialPath?`, `initialRoot?`, `title?` |
 * | `openDirectoryPicker` | `initialPath?`, `initialRoot?`, `title?` |
 * | `openFileSaver` | `suggestedName`, `defaultExtension?`, `allowedExtensions?`, `initialPath?`, `initialRoot?`, `title?` |
 * | `info`, `exists`, `isDirectory`, `isRegularFile`, `size`, `sizeRecursively`, `name`, `mimeType`, `lastModified`, `createdAt` | `path`, `root?` |
 * | `list` | `path`, `root?` |
 * | `walk` | `path`, `maxDepth?`, `root?` |
 * | `readString` / `readBytes` | `path`, `root?` |
 * | `writeString` / `writeBytes` | `path`, `contents`, `append?`, `create?`, `root?` |
 * | `createDirectories` | `path`, `mustCreate?`, `root?` |
 * | `createFile` | `path`, `overwrite?`, `root?` |
 * | `delete` | `path`, `mustExist?`, `recursively?`, `root?` |
 * | `copyTo` / `copyRecursively` / `atomicMove` | `source`, `destination`, `overwrite?`, `sourceRoot?`, `destinationRoot?` |
 * | `truncate` | `path`, `length`, `root?` |
 *
 * Errors use [cn.enaium.tri.rpc.TriRpcException] codes: `INVALID_ARGUMENTS`, `INVALID_PATH`,
 * `NOT_FOUND`, `NOT_A_DIRECTORY`, `IS_A_DIRECTORY`, `ALREADY_EXISTS`, `ROOT_NOT_FOUND`,
 * `ROOT_NOT_RELEASABLE`, `READ_ONLY`, `IO_ERROR`.
 */
public class FileSystemPlugin private constructor(
    private val area: FileSystemArea,
    private val readOnly: Boolean,
    private val injectedGateway: FileSystemGateway?,
) : TriPlugin {
    public constructor(
        area: FileSystemArea = FileSystemArea.FILES,
        readOnly: Boolean = false,
    ) : this(area, readOnly, null)

    internal constructor(
        gateway: FileSystemGateway,
        readOnly: Boolean = false,
    ) : this(FileSystemArea.FILES, readOnly, gateway)

    override val id: String = "fs"

    override fun install(context: TriPluginContext) {
        val service = FileSystemService(context, area, readOnly, injectedGateway)
        try {
            context.registerFsApi(service)
            context.onDispose(service::close)
        } catch (throwable: Throwable) {
            service.close()
            throw throwable
        }
    }

    public companion object {
        public const val ID: String = "fs"
    }
}
