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

import cn.enaium.tri.rpc.TriRpcException
import io.github.vinceglb.filekit.PlatformFile

internal class FileKitFileSystemGateway(
    private val root: PlatformFile,
) : FileSystemGateway {
    override suspend fun info(path: String): FsEntry = entry(path, resolve(path).also {
        requireExists(it, path)
    })

    override suspend fun exists(path: String): Boolean =
        fileSystemPlatform.exists(resolve(path))

    override suspend fun list(path: String): List<FsEntry> {
        val directory = resolve(path)
        requireExists(directory, path)
        if (!fileSystemPlatform.isDirectory(directory)) {
            throw TriRpcException("NOT_A_DIRECTORY", "Path '$path' is not a directory")
        }
        return fileSystemPlatform.list(directory).map { child ->
            entry(join(path, fileSystemPlatform.name(child)), child)
        }
    }

    override suspend fun walk(path: String, maxDepth: Int): List<FsEntry> {
        val file = resolve(path)
        requireExists(file, path)
        if (!fileSystemPlatform.isDirectory(file)) return listOf(entry(path, file))

        val result = mutableListOf<FsEntry>()
        val pending = ArrayDeque<Pair<String, Int>>()
        pending.add(path to 0)
        while (pending.isNotEmpty()) {
            val (current, depth) = pending.removeFirst()
            for (child in list(current)) {
                result += child
                if (child.directory && depth + 1 < maxDepth) {
                    pending.add(child.path to depth + 1)
                }
            }
        }
        return result
    }

    override suspend fun sizeRecursively(path: String): Long {
        val file = resolve(path)
        requireExists(file, path)
        return fileSystemPlatform.sizeRecursively(file)
    }

    override suspend fun readText(path: String): String {
        val file = resolve(path).also {
            requireExists(it, path)
            requireFile(it, path)
        }
        return fileSystemPlatform.readText(file)
    }

    override suspend fun writeText(path: String, contents: String) {
        val file = resolve(path)
        requireFileTarget(file, path)
        ensureParent(file)
        fileSystemPlatform.writeText(file, contents)
    }

    override suspend fun readBytes(path: String): ByteArray {
        val file = resolve(path).also {
            requireExists(it, path)
            requireFile(it, path)
        }
        return fileSystemPlatform.readBytes(file)
    }

    override suspend fun writeBytes(path: String, bytes: ByteArray) {
        val file = resolve(path)
        requireFileTarget(file, path)
        ensureParent(file)
        fileSystemPlatform.writeBytes(file, bytes)
    }

    override suspend fun createDirectory(path: String) {
        val directory = resolve(path)
        if (fileSystemPlatform.exists(directory) && !fileSystemPlatform.isDirectory(directory)) {
            throw TriRpcException("IS_A_DIRECTORY", "Path '$path' is a file")
        }
        fileSystemPlatform.createDirectories(directory)
    }

    override suspend fun delete(path: String, recursive: Boolean): Boolean {
        if (path.isEmpty()) {
            throw TriRpcException("INVALID_PATH", "The plugin root cannot be deleted")
        }
        val file = resolve(path)
        if (!fileSystemPlatform.exists(file)) return false
        fileSystemPlatform.delete(file, recursive)
        return true
    }

    private fun resolve(path: String): PlatformFile {
        var current = root
        if (path.isNotEmpty()) {
            path.split('/').forEach { segment ->
                current = fileSystemPlatform.child(current, segment)
            }
        }
        return current
    }

    private fun entry(path: String, file: PlatformFile): FsEntry {
        val directory = fileSystemPlatform.isDirectory(file)
        return FsEntry(
            path = path,
            name = fileSystemPlatform.name(file),
            directory = directory,
            size = if (directory) 0 else fileSystemPlatform.size(file),
            mimeType = if (directory) null else runCatching { fileSystemPlatform.mimeType(file) }.getOrNull(),
            lastModified = runCatching { fileSystemPlatform.lastModified(file) }.getOrNull(),
            createdAt = runCatching { fileSystemPlatform.createdAt(file) }.getOrNull(),
        )
    }

    private fun requireExists(file: PlatformFile, path: String) {
        if (!fileSystemPlatform.exists(file)) {
            throw TriRpcException("NOT_FOUND", "Path '$path' does not exist")
        }
    }

    private fun requireFile(file: PlatformFile, path: String) {
        if (fileSystemPlatform.isDirectory(file)) {
            throw TriRpcException("IS_A_DIRECTORY", "Path '$path' is a directory")
        }
    }

    private fun requireFileTarget(file: PlatformFile, path: String) {
        if (fileSystemPlatform.exists(file) && fileSystemPlatform.isDirectory(file)) {
            throw TriRpcException("IS_A_DIRECTORY", "Path '$path' is a directory")
        }
    }

    private fun ensureParent(file: PlatformFile) {
        val parent = fileSystemPlatform.parent(file) ?: return
        if (!fileSystemPlatform.exists(parent)) fileSystemPlatform.createDirectories(parent)
    }

    private fun join(parent: String, child: String): String =
        if (parent.isEmpty()) child else "$parent/$child"
}
