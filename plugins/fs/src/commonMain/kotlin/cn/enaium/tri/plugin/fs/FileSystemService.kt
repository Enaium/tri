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

import cn.enaium.tri.plugin.TriPluginContext
import cn.enaium.tri.rpc.TriRpcException
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import io.github.vinceglb.filekit.path
import io.github.vinceglb.filekit.startAccessingSecurityScopedResource
import io.github.vinceglb.filekit.stopAccessingSecurityScopedResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private class Root(
    val info: FsRootInfo,
    val file: PlatformFile?,
    val gateway: FileSystemGateway,
    val picked: Boolean,
    val scopeFiles: MutableList<PlatformFile> = mutableListOf(),
)

internal class FileSystemService(
    private val context: TriPluginContext,
    area: FileSystemArea,
    private val readOnly: Boolean,
    private val injectedGateway: FileSystemGateway?,
) : FsApi, AutoCloseable {
    private val roots = linkedMapOf<String, Root>()
    private val rootLock = Mutex()
    private val defaultRoot = if (area == FileSystemArea.CACHE) CACHE_ROOT else FILE_ROOT
    private var pickedSequence = 0

    init {
        if (injectedGateway != null) {
            roots[defaultRoot] = Root(
                info = FsRootInfo(defaultRoot, defaultRoot, defaultRoot, defaultRoot),
                file = null,
                gateway = injectedGateway,
                picked = false,
            )
        } else {
            fileSystemPlatform.initialize(context.config.appId)
        }
    }

    override suspend fun roots(): List<FsRootInfo> = rootLock.withLock {
        ensureAppRoots()
        roots.values.map { it.info }
    }

    override suspend fun openFilePicker(
        type: FsFileType?,
        extensions: List<String>?,
        mode: FsFilePickerMode?,
        maxItems: Int?,
        initialPath: String?,
        initialRoot: String?,
        title: String?,
    ): List<FsPickedFile> = guarded {
        if (maxItems != null && maxItems !in 1..50) {
            throw TriRpcException("INVALID_ARGUMENTS", "maxItems must be between 1 and 50")
        }
        val initialDirectory = pickerInitialDirectory(initialPath, initialRoot)
        val settings = directoryPickerSettings(title)
        val pickerType = filePickerType(type, extensions)
        val selected = fileSystemPlatform.runDialog {
            fileSystemPlatform.prepareDialogs(context.runtime.platformContext)
            when (mode ?: FsFilePickerMode.SINGLE) {
                FsFilePickerMode.SINGLE -> listOfNotNull(
                    FileKit.openFilePicker(
                        type = pickerType,
                        directory = initialDirectory,
                        dialogSettings = settings,
                    ),
                )

                FsFilePickerMode.MULTIPLE -> FileKit.openFilePicker(
                    type = pickerType,
                    mode = FileKitMode.Multiple(maxItems),
                    directory = initialDirectory,
                    dialogSettings = settings,
                ) ?: emptyList()
            }
        }
        selected.map { registerPickedFile(it) }
    }

    override suspend fun openDirectoryPicker(
        initialPath: String?,
        initialRoot: String?,
        title: String?,
    ): FsRootInfo? = guarded {
        val initialDirectory = pickerInitialDirectory(initialPath, initialRoot)
        val directory = fileSystemPlatform.runDialog {
            fileSystemPlatform.prepareDialogs(context.runtime.platformContext)
            FileKit.openDirectoryPicker(
                directory = initialDirectory,
                dialogSettings = directoryPickerSettings(title),
            )
        } ?: return@guarded null
        registerPickedDirectory(directory)
    }

    override suspend fun openFileSaver(
        suggestedName: String,
        defaultExtension: String?,
        allowedExtensions: List<String>?,
        initialPath: String?,
        initialRoot: String?,
        title: String?,
    ): FsPickedFile? = guarded {
        val initialDirectory = pickerInitialDirectory(initialPath, initialRoot)
        val file = fileSystemPlatform.runDialog {
            fileSystemPlatform.prepareDialogs(context.runtime.platformContext)
            FileKit.openFileSaver(
                suggestedName = suggestedName,
                defaultExtension = defaultExtension,
                allowedExtensions = allowedExtensions?.takeIf { it.isNotEmpty() }?.toSet(),
                directory = initialDirectory,
                dialogSettings = directoryPickerSettings(title),
            )
        } ?: return@guarded null
        registerPickedFile(file)
    }

    override suspend fun releaseRoot(root: String): Boolean = rootLock.withLock {
        val entry = roots[root]
            ?: throw TriRpcException("ROOT_NOT_FOUND", "Root '$root' is not registered")
        if (!entry.picked) {
            throw TriRpcException("ROOT_NOT_RELEASABLE", "Root '$root' is not a picked directory")
        }
        roots.remove(root)
        entry.scopeFiles.distinct().forEach { it.stopAccessingSecurityScopedResource() }
        true
    }

    override suspend fun info(path: String, root: String?): FsEntry = guarded {
        rootFor(root).gateway.info(pathArgument(path))
    }

    override suspend fun exists(path: String, root: String?): Boolean = guarded {
        rootFor(root).gateway.exists(pathArgument(path))
    }

    override suspend fun isDirectory(path: String, root: String?): Boolean = guarded {
        rootFor(root).gateway.info(pathArgument(path)).directory
    }

    override suspend fun isRegularFile(path: String, root: String?): Boolean = guarded {
        !rootFor(root).gateway.info(pathArgument(path)).directory
    }

    override suspend fun size(path: String, root: String?): Long = guarded {
        rootFor(root).gateway.info(pathArgument(path)).size
    }

    override suspend fun sizeRecursively(path: String, root: String?): Long = guarded {
        rootFor(root).gateway.sizeRecursively(pathArgument(path))
    }

    override suspend fun name(path: String, root: String?): String = guarded {
        rootFor(root).gateway.info(pathArgument(path)).name
    }

    override suspend fun mimeType(path: String, root: String?): String? = guarded {
        rootFor(root).gateway.info(pathArgument(path)).mimeType
    }

    override suspend fun lastModified(path: String, root: String?): Long? = guarded {
        rootFor(root).gateway.info(pathArgument(path)).lastModified
    }

    override suspend fun createdAt(path: String, root: String?): Long? = guarded {
        rootFor(root).gateway.info(pathArgument(path)).createdAt
    }

    override suspend fun list(path: String, root: String?): List<FsEntry> = guarded {
        rootFor(root).gateway.list(pathArgument(path))
    }

    override suspend fun walk(
        path: String,
        maxDepth: Int?,
        root: String?,
    ): List<FsEntry> = guarded {
        val depth = maxDepth ?: Int.MAX_VALUE
        if (depth <= 0) {
            throw TriRpcException("INVALID_ARGUMENTS", "maxDepth must be positive")
        }
        rootFor(root).gateway.walk(pathArgument(path), depth)
    }

    override suspend fun readString(path: String, root: String?): String = guarded {
        rootFor(root).gateway.readText(pathArgument(path))
    }

    override suspend fun writeString(
        path: String,
        string: String,
        append: Boolean?,
        create: Boolean?,
        root: String?,
    ) {
        ensureWritable()
        val normalized = pathArgument(path)
        guarded {
            val entry = rootFor(root)
            val exists = entry.gateway.exists(normalized)
            if (create == false && !exists) {
                throw TriRpcException("NOT_FOUND", "Path '$normalized' does not exist")
            }
            val text = if (append == true && exists) {
                entry.gateway.readText(normalized) + string
            } else {
                string
            }
            entry.gateway.writeText(normalized, text)
        }
    }

    override suspend fun readBytes(path: String, root: String?): ByteArray = guarded {
        rootFor(root).gateway.readBytes(pathArgument(path))
    }

    override suspend fun writeBytes(
        path: String,
        bytes: ByteArray,
        append: Boolean?,
        create: Boolean?,
        root: String?,
    ) {
        ensureWritable()
        val normalized = pathArgument(path)
        guarded {
            val entry = rootFor(root)
            val exists = entry.gateway.exists(normalized)
            if (create == false && !exists) {
                throw TriRpcException("NOT_FOUND", "Path '$normalized' does not exist")
            }
            val data = if (append == true && exists) {
                entry.gateway.readBytes(normalized) + bytes
            } else {
                bytes
            }
            entry.gateway.writeBytes(normalized, data)
        }
    }

    override suspend fun createDirectories(
        path: String,
        mustCreate: Boolean?,
        root: String?,
    ) {
        ensureWritable()
        val normalized = pathArgument(path)
        if (normalized.isEmpty()) return
        guarded {
            val entry = rootFor(root)
            if (entry.gateway.exists(normalized)) {
                if (!entry.gateway.info(normalized).directory) {
                    throw TriRpcException("IS_A_DIRECTORY", "Path '$normalized' is a file")
                }
                if (mustCreate == true) {
                    throw TriRpcException("ALREADY_EXISTS", "Path '$normalized' already exists")
                }
                return@guarded
            }
            entry.gateway.createDirectory(normalized)
        }
    }

    override suspend fun createFile(
        path: String,
        overwrite: Boolean?,
        root: String?,
    ) {
        ensureWritable()
        val normalized = pathArgument(path)
        if (normalized.isEmpty()) {
            throw TriRpcException("INVALID_PATH", "The plugin root cannot be replaced by a file")
        }
        guarded {
            val entry = rootFor(root)
            if (entry.gateway.exists(normalized)) {
                if (entry.gateway.info(normalized).directory) {
                    throw TriRpcException("IS_A_DIRECTORY", "Path '$normalized' is a directory")
                }
                if (overwrite != true) {
                    throw TriRpcException("ALREADY_EXISTS", "Path '$normalized' already exists")
                }
            }
            entry.gateway.writeBytes(normalized, ByteArray(0))
        }
    }

    override suspend fun delete(
        path: String,
        mustExist: Boolean?,
        recursively: Boolean?,
        root: String?,
    ): Boolean {
        ensureWritable()
        val normalized = pathArgument(path)
        if (normalized.isEmpty()) {
            throw TriRpcException("INVALID_PATH", "The plugin root cannot be deleted")
        }
        return guarded {
            val entry = rootFor(root)
            if (!entry.gateway.exists(normalized)) {
                if (mustExist != false) {
                    throw TriRpcException("NOT_FOUND", "Path '$normalized' does not exist")
                }
                return@guarded false
            }
            entry.gateway.delete(normalized, recursively ?: false)
            true
        }
    }

    override suspend fun copyTo(
        source: String,
        destination: String,
        overwrite: Boolean?,
        sourceRoot: String?,
        destinationRoot: String?,
    ) {
        ensureWritable()
        val sourcePath = pathArgument(source)
        val destinationPath = pathArgument(destination)
        guarded {
            val sourceEntry = rootFor(sourceRoot)
            if (sourceEntry.gateway.info(sourcePath).directory) {
                throw TriRpcException("IS_A_DIRECTORY", "Path '$sourcePath' is a directory")
            }
            val from = resolveFile(sourceEntry, sourcePath)
            val to = resolveFile(rootFor(destinationRoot), destinationPath)
            fileSystemPlatform.copy(from, to, overwrite ?: false)
        }
    }

    override suspend fun copyRecursively(
        source: String,
        destination: String,
        overwrite: Boolean?,
        sourceRoot: String?,
        destinationRoot: String?,
    ) {
        ensureWritable()
        val sourcePath = pathArgument(source)
        val destinationPath = pathArgument(destination)
        guarded {
            val from = resolveFile(rootFor(sourceRoot), sourcePath)
            val to = resolveFile(rootFor(destinationRoot), destinationPath)
            fileSystemPlatform.copy(from, to, overwrite ?: false)
        }
    }

    override suspend fun atomicMove(
        source: String,
        destination: String,
        overwrite: Boolean?,
        sourceRoot: String?,
        destinationRoot: String?,
    ) {
        ensureWritable()
        val sourcePath = pathArgument(source)
        val destinationPath = pathArgument(destination)
        if (destinationPath.isEmpty()) {
            throw TriRpcException("INVALID_PATH", "The destination cannot be the root directory")
        }
        guarded {
            val sourceEntry = rootFor(sourceRoot)
            val destinationEntry = rootFor(destinationRoot)
            if (sourceEntry.info.id == destinationEntry.info.id && sourcePath == destinationPath) {
                return@guarded
            }
            val from = resolveFile(sourceEntry, sourcePath)
            val to = resolveFile(destinationEntry, destinationPath)
            if (fileSystemPlatform.exists(to)) {
                if (overwrite != true) {
                    throw TriRpcException("ALREADY_EXISTS", "Path '$destinationPath' already exists")
                }
                fileSystemPlatform.delete(to, recursive = true)
            }
            fileSystemPlatform.move(from, to)
        }
    }

    override suspend fun truncate(path: String, length: Long, root: String?) {
        ensureWritable()
        if (length < 0) {
            throw TriRpcException("INVALID_ARGUMENTS", "length must not be negative")
        }
        if (length > Int.MAX_VALUE) {
            throw TriRpcException("INVALID_ARGUMENTS", "length is too large")
        }
        val normalized = pathArgument(path)
        guarded {
            val entry = rootFor(root)
            val bytes = entry.gateway.readBytes(normalized)
            val target = length.toInt()
            val result = if (target <= bytes.size) {
                bytes.copyOf(target)
            } else {
                ByteArray(target).also { bytes.copyInto(it) }
            }
            entry.gateway.writeBytes(normalized, result)
        }
    }

    private suspend fun registerPickedFile(file: PlatformFile): FsPickedFile = rootLock.withLock {
        val name = fileSystemPlatform.name(file)
        val parent = fileSystemPlatform.parent(file)
        if (parent == null) {
            // Some document providers expose a single content URI without a directory parent.
            // In that case the selected file itself becomes the root and its path is empty.
            val root = roots.values.firstOrNull { it.file?.path == file.path }
                ?: newPickedRoot(name = name, path = file.path, directory = file)
            return@withLock FsPickedFile(root = root.info.id, path = "", name = name)
        }
        val existing = roots.values.firstOrNull { it.file?.path == parent.path }
        val root = existing ?: newPickedRoot(
            name = fileSystemPlatform.name(parent),
            path = parent.path,
            directory = parent,
        )
        if (root.picked && file.startAccessingSecurityScopedResource()) {
            root.scopeFiles += file
        }
        FsPickedFile(root = root.info.id, path = name, name = name)
    }

    private suspend fun registerPickedDirectory(directory: PlatformFile): FsRootInfo {
        val existing = rootLock.withLock {
            roots.values.firstOrNull { it.file?.path == directory.path }
        }
        if (existing != null) return existing.info
        return rootLock.withLock {
            val root = newPickedRoot(
                name = fileSystemPlatform.name(directory),
                path = directory.path,
                directory = directory,
            )
            root.info
        }
    }

    private fun newPickedRoot(name: String, path: String, directory: PlatformFile): Root {
        directory.startAccessingSecurityScopedResource()
        val id = "picked-${++pickedSequence}"
        return Root(
            info = FsRootInfo(id = id, name = name, path = path, kind = "picked"),
            file = directory,
            gateway = FileKitFileSystemGateway(directory),
            picked = true,
            scopeFiles = mutableListOf(directory),
        ).also { roots[id] = it }
    }

    private suspend fun pickerInitialDirectory(
        initialPath: String?,
        initialRoot: String?,
    ): PlatformFile? {
        if (initialPath.isNullOrEmpty() && initialRoot == null) return null
        val root = rootFor(initialRoot)
        val file = resolveFile(root, pathArgument(initialPath.orEmpty()))
        if (!fileSystemPlatform.exists(file)) {
            throw TriRpcException("NOT_FOUND", "Initial directory '${initialPath.orEmpty()}' does not exist")
        }
        if (!fileSystemPlatform.isDirectory(file)) {
            throw TriRpcException("NOT_A_DIRECTORY", "Initial path '${initialPath.orEmpty()}' is not a directory")
        }
        return file
    }

    private fun filePickerType(
        type: FsFileType?,
        extensions: List<String>?,
    ): FileKitType = when (type ?: FsFileType.FILE) {
        FsFileType.FILE -> FileKitType.File(extensions?.takeIf { it.isNotEmpty() }?.toSet())
        FsFileType.IMAGE -> FileKitType.Image
        FsFileType.VIDEO -> FileKitType.Video
        FsFileType.IMAGE_AND_VIDEO -> FileKitType.ImageAndVideo
    }

    private suspend fun rootFor(root: String?): Root = rootLock.withLock {
        ensureAppRoots()
        roots[root ?: defaultRoot]
            ?: throw TriRpcException("ROOT_NOT_FOUND", "Root '${root ?: defaultRoot}' is not registered")
    }

    private fun ensureAppRoots() {
        if (injectedGateway != null) return
        if (FILE_ROOT !in roots) roots[FILE_ROOT] = appRoot(FILE_ROOT, FileSystemArea.FILES)
        if (CACHE_ROOT !in roots) roots[CACHE_ROOT] = appRoot(CACHE_ROOT, FileSystemArea.CACHE)
    }

    private fun appRoot(id: String, area: FileSystemArea): Root {
        val file = fileSystemPlatform.root(area)
        return Root(
            info = FsRootInfo(id, fileSystemPlatform.name(file), file.path, id),
            file = file,
            gateway = FileKitFileSystemGateway(file),
            picked = false,
        )
    }

    private fun resolveFile(root: Root, path: String): PlatformFile {
        val base = root.file
            ?: throw TriRpcException("ROOT_NOT_FOUND", "Root '${root.info.id}' has no physical path")
        var current = base
        if (path.isNotEmpty()) {
            path.split('/').forEach { segment ->
                current = fileSystemPlatform.child(current, segment)
            }
        }
        return current
    }

    private fun ensureWritable() {
        if (readOnly) {
            throw TriRpcException("READ_ONLY", "The fs plugin is read-only")
        }
    }

    private fun pathArgument(path: String): String {
        if (path.isEmpty()) return path
        if (path.startsWith('/') || '\\' in path || '\u0000' in path || ':' in path) {
            throw TriRpcException("INVALID_PATH", "path must be a relative POSIX path")
        }
        val segments = path.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) {
            throw TriRpcException("INVALID_PATH", "path must not contain empty, '.' or '..' segments")
        }
        return segments.joinToString("/")
    }

    override fun close() {
        roots.values.filter { it.picked }.forEach { root ->
            root.scopeFiles.distinct().forEach { it.stopAccessingSecurityScopedResource() }
        }
        roots.clear()
    }

    private suspend fun <T> guarded(block: suspend () -> T): T =
        try {
            block()
        } catch (error: TriRpcException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            throw TriRpcException(
                code = "IO_ERROR",
                message = error.message ?: "File-system operation failed",
                cause = error,
            )
        }

    private companion object {
        private const val FILE_ROOT = "files"
        private const val CACHE_ROOT = "cache"
    }
}
