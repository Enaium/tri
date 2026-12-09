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

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.apache.batik.transcoder.TranscoderInput
import org.apache.batik.transcoder.TranscoderOutput
import org.apache.batik.transcoder.image.PNGTranscoder
import org.gradle.process.ExecOperations
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import javax.imageio.ImageIO
import javax.inject.Inject

internal fun packagingVersion(raw: String): String =
    raw.takeUnless { it.isBlank() || it == "unspecified" } ?: "1.0.0"

internal fun packageName(value: String): String {
    val normalized = value.lowercase()
        .replace(Regex("[^a-z0-9+.-]+"), "-")
        .trim('-', '.')
    return when {
        normalized.isEmpty() -> "tri-app"
        normalized.first().isLetterOrDigit() -> normalized
        else -> "tri-$normalized"
    }
}

internal fun debVersion(value: String): String {
    val normalized = value.replace(Regex("[^0-9A-Za-z.+~:-]"), ".")
    return if (normalized.firstOrNull()?.isDigit() == true) normalized else "1.$normalized"
}

internal fun rpmVersion(value: String): String =
    value.replace(Regex("[^0-9A-Za-z.+~]"), "_").ifBlank { "1.0.0" }

internal fun msiVersion(value: String): String {
    val parts = value.split('.').take(3).map {
        it.takeWhile(Char::isDigit).toIntOrNull()?.coerceIn(0, 255) ?: 0
    }.toMutableList()
    while (parts.size < 3) parts += 0
    return parts.joinToString(".")
}

internal fun xmlEscape(value: String): String = value
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&apos;")

internal fun jsonEscape(value: String): String = buildString {
    for (character in value) {
        when (character) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(character)
        }
    }
}

internal fun hostOs(): String {
    val name = System.getProperty("os.name").lowercase()
    return when {
        name.contains("mac") -> "macos"
        name.contains("win") -> "windows"
        else -> "linux"
    }
}

internal fun hostArch(): String {
    val arch = System.getProperty("os.arch").lowercase()
    return when {
        arch.contains("aarch64") || arch.contains("arm64") -> "arm64"
        else -> "x64"
    }
}

internal fun linuxArch(targetArch: String): String = if (targetArch == "arm64") "arm64" else "amd64"

internal fun rpmArch(targetArch: String): String = if (targetArch == "arm64") "aarch64" else "x86_64"

internal fun appImageArch(targetArch: String): String = if (targetArch == "arm64") "aarch64" else "x86_64"

/** Shared metadata and process helpers for native package tasks. */
public abstract class TriNativePackageTask : DefaultTask() {
    @get:Input
    public abstract val appName: Property<String>

    @get:Input
    public abstract val appId: Property<String>

    @get:Input
    public abstract val version: Property<String>

    @get:Input
    public abstract val vendor: Property<String>

    @get:Input
    public abstract val packageDescription: Property<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    public abstract val executable: ConfigurableFileCollection

    @get:InputFile
    @get:Optional
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    public abstract val icon: RegularFileProperty

    @get:Internal
    public abstract val workDirectory: DirectoryProperty

    @get:OutputFile
    public abstract val outputFile: RegularFileProperty

    @get:Inject
    public abstract val execOperations: ExecOperations

    protected fun versionValue(): String = packagingVersion(version.get())

    protected fun packageNameValue(): String = packageName(appId.get())

    protected fun executableFile(): File {
        val files = executable.files.flatMap { file ->
            if (file.isDirectory) file.walkTopDown().filter(File::isFile).toList() else listOf(file)
        }.filterNot { it.path.contains(".dSYM") }
        val named = files.filter { it.extension == "kexe" || it.extension == "exe" }
        return (named.ifEmpty { files.filter(File::canExecute) }).maxByOrNull(File::length)
            ?: error("tri: no native executable found in ${executable.files.joinToString()}")
    }

    protected fun cleanWork(): File {
        val directory = workDirectory.get().asFile
        directory.deleteRecursively()
        directory.mkdirs()
        return directory
    }

    protected fun copy(source: File, target: File, executable: Boolean = false): File {
        target.parentFile?.mkdirs()
        Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        target.setExecutable(executable, false)
        return target
    }

    protected fun copyTree(source: File, target: File) {
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles()?.forEach { copyTree(it, target.resolve(it.name)) }
        } else {
            copy(source, target)
        }
    }

    protected fun write(target: File, content: String): File {
        target.parentFile?.mkdirs()
        target.writeText(content)
        return target
    }

    protected fun rasterizeSvg(source: File, target: File, size: Int) {
        val output = ByteArrayOutputStream()
        PNGTranscoder().apply {
            addTranscodingHint(PNGTranscoder.KEY_WIDTH, size.toFloat())
            addTranscodingHint(PNGTranscoder.KEY_HEIGHT, size.toFloat())
            transcode(
                TranscoderInput(source.toURI().toString()),
                TranscoderOutput(output),
            )
        }
        val image = ImageIO.read(ByteArrayInputStream(output.toByteArray()))
            ?: error("tri: cannot rasterize SVG icon: ${source.path}")
        target.parentFile?.mkdirs()
        ImageIO.write(image, "png", target)
    }

    protected fun run(
        vararg arguments: String,
        workingDirectory: File = project.projectDir,
        environment: Map<String, String> = emptyMap(),
    ) {
        execOperations.exec { spec ->
            spec.workingDir(workingDirectory)
            spec.commandLine(*arguments)
            environment.forEach { (key, value) -> spec.environment(key, value) }
        }.assertNormalExitValue()
    }

    protected fun output(): File = outputFile.get().asFile.apply {
        parentFile?.mkdirs()
        delete()
    }

    protected fun iconFile(): File? {
        if (icon.isPresent) return icon.get().asFile.takeIf { it.isFile }
        val default = temporaryDir.resolve("logo.svg")
        if (!default.isFile) {
            default.parentFile?.mkdirs()
            val resource = TriNativePackageTask::class.java
                .getResourceAsStream("/cn/enaium/tri/gradle/logo.svg")
                ?: error("tri: the plugin's default logo resource is missing")
            resource.use { input -> default.outputStream().use(input::copyTo) }
        }
        return default
    }
}

/** Builds a macOS `.app`, then either a compressed DMG or a component PKG. */
public abstract class TriMacPackageTask : TriNativePackageTask() {
    @get:Input
    public abstract val format: Property<String>

    @TaskAction
    public fun packageMac() {
        val work = cleanWork()
        val bundle = work.resolve("${appName.get()}.app")
        val contents = bundle.resolve("Contents")
        val macOs = contents.resolve("MacOS")
        val resources = contents.resolve("Resources")
        macOs.mkdirs()
        resources.mkdirs()

        val iconName = prepareIcon(resources)
        copy(executableFile(), macOs.resolve(appName.get()), executable = true)
        write(contents.resolve("Info.plist"), infoPlist(iconName))

        when (format.get()) {
            "dmg" -> packageDmg(work, bundle)
            "pkg" -> packagePkg(bundle)
            else -> error("tri: unsupported macOS package format ${format.get()}")
        }
    }

    private fun prepareIcon(resources: File): String? {
        val source = iconFile() ?: return null
        val target = resources.resolve("AppIcon.icns")
        when (source.extension.lowercase()) {
            "icns" -> copy(source, target)
            "png" -> createIcns(source, target, resources, temporary = false)
            "svg" -> {
                val rendered = resources.resolve("AppIcon-source.png")
                rasterizeSvg(source, rendered, 820)
                val centered = resources.resolve("AppIcon-centered.png")
                centerIcon(rendered, centered, canvasSize = 1024, contentSize = 820)
                rendered.delete()
                createIcns(centered, target, resources, temporary = true)
            }
            else -> error("tri: macOS icon must be .icns, .png, or .svg: ${source.path}")
        }
        return "AppIcon"
    }

    /**
     * Batik renders the SVG viewBox into a square image. Center that image on a transparent
     * canvas so macOS icon masks get the expected inset instead of a logo pinned to the top-left.
     */
    private fun centerIcon(source: File, target: File, canvasSize: Int, contentSize: Int) {
        val image = ImageIO.read(source)
            ?: error("tri: cannot read rasterized SVG icon: ${source.path}")
        val canvas = BufferedImage(canvasSize, canvasSize, BufferedImage.TYPE_INT_ARGB)
        val graphics = canvas.createGraphics()
        try {
            graphics.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC,
            )
            graphics.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON,
            )
            val offset = (canvasSize - contentSize) / 2
            graphics.drawImage(image, offset, offset, contentSize, contentSize, null)
        } finally {
            graphics.dispose()
        }
        target.parentFile?.mkdirs()
        ImageIO.write(canvas, "png", target)
    }

    private fun createIcns(source: File, target: File, resources: File, temporary: Boolean) {
        val iconset = resources.resolve("AppIcon.iconset")
        iconset.deleteRecursively()
        iconset.mkdirs()
        val entries = listOf(
            16 to "icon_16x16.png",
            32 to "icon_16x16@2x.png",
            32 to "icon_32x32.png",
            64 to "icon_32x32@2x.png",
            128 to "icon_128x128.png",
            256 to "icon_128x128@2x.png",
            256 to "icon_256x256.png",
            512 to "icon_256x256@2x.png",
            512 to "icon_512x512.png",
            1024 to "icon_512x512@2x.png",
        )
        entries.forEach { (size, name) ->
            run(
                "sips", "-z", size.toString(), size.toString(), source.absolutePath,
                "--out", iconset.resolve(name).absolutePath,
                workingDirectory = resources,
            )
        }
        target.delete()
        run(
            "iconutil", "-c", "icns", iconset.absolutePath, "-o", target.absolutePath,
            workingDirectory = resources,
        )
        iconset.deleteRecursively()
        if (temporary) source.delete()
    }

    private fun infoPlist(iconName: String?): String = buildString {
        appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        appendLine("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">")
        appendLine("<plist version=\"1.0\"><dict>")
        appendLine("  <key>CFBundleDevelopmentRegion</key><string>en</string>")
        appendLine("  <key>CFBundleExecutable</key><string>${xmlEscape(appName.get())}</string>")
        appendLine("  <key>CFBundleIdentifier</key><string>${xmlEscape(appId.get())}</string>")
        appendLine("  <key>CFBundleName</key><string>${xmlEscape(appName.get())}</string>")
        appendLine("  <key>CFBundleDisplayName</key><string>${xmlEscape(appName.get())}</string>")
        appendLine("  <key>CFBundlePackageType</key><string>APPL</string>")
        appendLine("  <key>CFBundleShortVersionString</key><string>${xmlEscape(versionValue())}</string>")
        appendLine("  <key>CFBundleVersion</key><string>${xmlEscape(versionValue())}</string>")
        appendLine("  <key>LSMinimumSystemVersion</key><string>11.0</string>")
        appendLine("  <key>NSHighResolutionCapable</key><true/>")
        if (iconName != null) {
            appendLine("  <key>CFBundleIconFile</key><string>$iconName</string>")
        }
        appendLine("</dict></plist>")
    }

    private fun packageDmg(work: File, bundle: File) {
        val payload = work.resolve("payload").apply { mkdirs() }
        copy(bundle, payload.resolve(bundle.name))
        val target = output()
        run(
            "hdiutil", "create",
            "-volname", appName.get(),
            "-srcfolder", payload.absolutePath,
            "-ov", "-format", "UDZO",
            target.absolutePath,
            workingDirectory = work,
        )
    }

    private fun packagePkg(bundle: File) {
        val target = output()
        run(
            "pkgbuild", "--component", bundle.absolutePath,
            "--install-location", "/Applications",
            "--identifier", appId.get(),
            "--version", versionValue(),
            target.absolutePath,
            workingDirectory = workDirectory.get().asFile,
        )
    }

    private fun copy(source: File, target: File) {
        if (source.isDirectory) {
            target.mkdirs()
            source.listFiles()?.forEach { copy(it, target.resolve(it.name)) }
        } else {
            target.parentFile?.mkdirs()
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}

/** Builds Linux installers for a native executable. */
public abstract class TriLinuxPackageTask : TriNativePackageTask() {
    @get:Input
    public abstract val format: Property<String>

    @get:Input
    public abstract val targetArch: Property<String>

    @TaskAction
    public fun packageLinux() {
        val work = cleanWork()
        val root = work.resolve("root")
        val format = format.get()
        val name = packageNameValue()
        // Installed system packages can use absolute paths; AppImage and Flatpak resolve both
        // values from their own prefix and PATH.
        val installed = format == "deb" || format == "rpm"
        stageRoot(
            root,
            exec = if (installed) "/usr/bin/$name" else name,
            icon = if (installed) iconInstallPath(name) else name,
        )
        when (format) {
            "deb" -> packageDeb(work, root)
            "rpm" -> packageRpm(work, root)
            "flatpak" -> packageFlatpak(work, root)
            "appimage" -> packageAppImage(work, root)
            else -> error("tri: unsupported Linux package format $format")
        }
    }

    private fun stageRoot(root: File, exec: String, icon: String?) {
        val name = packageNameValue()
        val bin = copy(executableFile(), root.resolve("usr/bin/$name"), executable = true)
        val desktop = write(
            root.resolve("usr/share/applications/$name.desktop"),
            desktopEntry(name, exec, icon),
        )
        copyIcon(root, name)
        check(bin.isFile && desktop.isFile)
    }

    private fun desktopEntry(name: String, exec: String, icon: String?): String = buildString {
        appendLine("[Desktop Entry]")
        appendLine("Version=1.0")
        appendLine("Type=Application")
        appendLine("Name=${appName.get()}")
        appendLine("Comment=${packageDescription.get()}")
        appendLine("Exec=$exec")
        appendLine("Terminal=false")
        appendLine("Categories=Utility;")
        appendLine("StartupNotify=true")
        if (icon != null) appendLine("Icon=$icon")
    }

    private fun iconInstallPath(name: String): String? {
        val source = iconFile() ?: return null
        val extension = source.extension.lowercase()
        val directory = if (extension == "svg") "scalable" else "512x512"
        return "/usr/share/icons/hicolor/$directory/apps/$name.$extension"
    }

    private fun copyIcon(root: File, name: String) {
        val source = iconFile() ?: return
        val target = iconInstallPath(name) ?: return
        copy(source, root.resolve(target.removePrefix("/")))
    }

    private fun packageDeb(work: File, root: File) {
        val name = packageNameValue()
        write(
            root.resolve("DEBIAN/control"),
            """
            Package: $name
            Version: ${debVersion(versionValue())}
            Architecture: ${linuxArch(targetArch.get())}
            Maintainer: ${vendor.get().ifBlank { "Unknown" }}
            Section: utils
            Priority: optional
            Depends: libcrypt1
            Description: ${packageDescription.get().ifBlank { appName.get() }}
            """.trimIndent() + "\n",
        )
        write(root.resolve("DEBIAN/postinst"), desktopCacheScript()).setExecutable(true, false)
        write(root.resolve("DEBIAN/postrm"), desktopCacheScript()).setExecutable(true, false)
        val target = output()
        run(
            "dpkg-deb", "--build", "--root-owner-group", root.absolutePath, target.absolutePath,
            workingDirectory = work,
        )
    }

    private fun packageRpm(work: File, root: File) {
        val name = packageNameValue()
        val rpmRoot = work.resolve("rpm")
        rpmRoot.mkdirs()
        val spec = rpmSpec(name, root)
        val specFile = write(rpmRoot.resolve("SPECS/$name.spec"), spec)
        run(
            "rpmbuild", "-bb",
            "--define", "_topdir ${rpmRoot.absolutePath}",
            "--define", "_rpmdir ${rpmRoot.absolutePath}/RPMS",
            specFile.absolutePath,
            workingDirectory = rpmRoot,
        )
        val built = rpmRoot.walkTopDown().firstOrNull { it.isFile && it.extension == "rpm" }
            ?: error("tri: rpmbuild did not produce an RPM")
        val target = output()
        Files.copy(built.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun rpmSpec(name: String, root: File): String {
        val icon = iconFile()
        val iconPath = icon?.let {
            val directory = if (it.extension.lowercase() == "svg") "scalable" else "512x512"
            "/usr/share/icons/hicolor/$directory/apps/$name.${it.extension.lowercase()}"
        }
        return buildString {
            appendLine("Name: $name")
            appendLine("Version: ${rpmVersion(versionValue())}")
            appendLine("Release: 1")
            appendLine("Summary: ${packageDescription.get().ifBlank { appName.get() }}")
            appendLine("License: MIT")
            appendLine("BuildArch: ${rpmArch(targetArch.get())}")
            appendLine("AutoReqProv: no")
            appendLine("Requires: libcrypt.so.1()(64bit)")
            appendLine("%description")
            appendLine(packageDescription.get().ifBlank { appName.get() })
            appendLine("%install")
            appendLine("mkdir -p %{buildroot}")
            appendLine("cp -a \"${root.absolutePath}/.\" %{buildroot}/")
            appendLine("%files")
            appendLine("/usr/bin/$name")
            appendLine("/usr/share/applications/$name.desktop")
            if (iconPath != null) appendLine(iconPath)
            appendLine("%post")
            append(desktopCacheScript().removePrefix("#!/bin/sh\n"))
            appendLine("%postun")
            append(desktopCacheScript().removePrefix("#!/bin/sh\n"))
        }
    }

    /** Refreshes desktop and icon caches after package installation or removal. */
    private fun desktopCacheScript(): String = """
        #!/bin/sh
        if command -v gtk-update-icon-cache >/dev/null 2>&1; then
            gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor || true
        fi
        if command -v update-desktop-database >/dev/null 2>&1; then
            update-desktop-database -q /usr/share/applications || true
        fi
        exit 0
    """.trimIndent() + "\n"

    private fun packageAppImage(work: File, root: File) {
        check(iconFile() != null) {
            "tri: AppImage packaging requires tri.packaging.icon (PNG or SVG)"
        }
        val name = packageNameValue()
        val appDir = work.resolve("$name.AppDir")
        copyTree(root.resolve("usr"), appDir.resolve("usr"))
        val desktop = copy(
            root.resolve("usr/share/applications/$name.desktop"),
            appDir.resolve("$name.desktop"),
        )
        writeAppImageIcon(appDir, name)
        write(
            appDir.resolve("AppRun"),
            """
            #!/bin/sh
            HERE="${'$'}(dirname "${'$'}(readlink -f "${'$'}0")")"
            exec "${'$'}HERE/usr/bin/$name" "${'$'}@"
            """.trimIndent() + "\n",
        ).setExecutable(true, false)
        check(desktop.isFile)
        val target = output()
        run(
            "appimagetool", "--no-appstream", appDir.absolutePath, target.absolutePath,
            workingDirectory = work,
            environment = mapOf("ARCH" to appImageArch(targetArch.get())),
        )
    }

    private fun writeAppImageIcon(appDir: File, name: String) {
        val source = iconFile() ?: error("tri: AppImage packaging requires an icon")
        val target = appDir.resolve("$name.png")
        when (source.extension.lowercase()) {
            "png" -> copy(source, target)
            "svg" -> rasterizeSvg(source, target, 512)
            else -> error("tri: AppImage icon must be .png or .svg: ${source.path}")
        }
    }

    private fun packageFlatpak(work: File, root: File) {
        val name = packageNameValue()
        val icon = iconFile()
        val manifest = buildString {
            appendLine("{")
            appendLine("  \"app-id\": \"${jsonEscape(appId.get())}\",")
            appendLine("  \"runtime\": \"org.freedesktop.Platform\",")
            appendLine("  \"runtime-version\": \"24.08\",")
            appendLine("  \"sdk\": \"org.freedesktop.Sdk\",")
            appendLine("  \"command\": \"$name\",")
            appendLine("  \"finish-args\": [\"--share=network\", \"--socket=wayland\", \"--socket=x11\", \"--device=dri\"],")
            appendLine("  \"modules\": [{")
            appendLine("    \"name\": \"$name\",")
            appendLine("    \"buildsystem\": \"simple\",")
            appendLine("    \"sources\": [{\"type\": \"dir\", \"path\": \"root\"}],")
            val commands = buildList {
                add("install -Dm755 usr/bin/$name /app/bin/$name")
                add("install -Dm644 usr/share/applications/$name.desktop /app/share/applications/$name.desktop")
                if (icon != null) {
                    val directory = if (icon.extension.lowercase() == "svg") "scalable" else "512x512"
                    add("install -Dm644 usr/share/icons/hicolor/$directory/apps/$name.${icon.extension.lowercase()} /app/share/icons/hicolor/$directory/apps/$name.${icon.extension.lowercase()}")
                }
            }
            appendLine("    \"build-commands\": [")
            commands.forEachIndexed { index, command ->
                append("      \"${jsonEscape(command)}\"")
                if (index != commands.lastIndex) append(',')
                appendLine()
            }
            appendLine("    ]")
            appendLine("  }]")
            appendLine("}")
        }
        val manifestFile = write(work.resolve("$name.json"), manifest)
        val repo = work.resolve("repo")
        run(
            "flatpak-builder", "--force-clean", "--repo=$repo", work.resolve("build").absolutePath,
            manifestFile.absolutePath,
            workingDirectory = work,
        )
        val target = output()
        run(
            "flatpak", "build-bundle", repo.absolutePath, target.absolutePath, appId.get(),
            workingDirectory = work,
        )
    }
}

/** Builds a WiX Toolset v3 MSI for a MinGW native executable. */
public abstract class TriWindowsPackageTask : TriNativePackageTask() {
    @TaskAction
    public fun packageWindows() {
        val work = cleanWork()
        val sourceBinary = executableFile()
        val binary = copy(sourceBinary, work.resolve("${appName.get()}.exe"), executable = true)
        val icon = prepareIcon(work)
        val wxs = work.resolve("${packageNameValue()}.wxs")
        write(wxs, wixSource(binary, icon))
        val objectFile = work.resolve("${packageNameValue()}.wixobj")
        val target = output()

        run("candle.exe", "-nologo", "-out", objectFile.absolutePath, wxs.absolutePath, workingDirectory = work)
        run("light.exe", "-nologo", "-out", target.absolutePath, objectFile.absolutePath, workingDirectory = work)
    }

    private fun prepareIcon(work: File): File? {
        val source = iconFile() ?: return null
        val target = work.resolve("app.ico")
        when (source.extension.lowercase()) {
            "ico" -> copy(source, target)
            "png" -> {
                val image = ImageIO.read(source) ?: error("tri: cannot read Windows icon: ${source.path}")
                writeIco(image, target)
            }
            "svg" -> {
                val output = ByteArrayOutputStream()
                PNGTranscoder().apply {
                    addTranscodingHint(PNGTranscoder.KEY_WIDTH, 256f)
                    addTranscodingHint(PNGTranscoder.KEY_HEIGHT, 256f)
                    transcode(
                        TranscoderInput(source.toURI().toString()),
                        TranscoderOutput(output),
                    )
                }
                val image = ImageIO.read(ByteArrayInputStream(output.toByteArray()))
                    ?: error("tri: cannot rasterize Windows icon: ${source.path}")
                writeIco(image, target)
            }
            else -> error("tri: Windows icon must be .ico, .png, or .svg: ${source.path}")
        }
        return target
    }

    private fun writeIco(image: java.awt.image.BufferedImage, target: File) {
        val png = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
        val header = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(0)
        header.putShort(1)
        header.putShort(1)
        header.put(if (image.width >= 256) 0 else image.width.toByte())
        header.put(if (image.height >= 256) 0 else image.height.toByte())
        header.put(0)
        header.put(0)
        header.putShort(1)
        header.putShort(32)
        header.putInt(png.size)
        header.putInt(22)
        target.outputStream().use { stream ->
            stream.write(header.array())
            stream.write(png)
        }
    }

    private fun wixSource(binary: File, icon: File?): String {
        val upgradeCode = UUID.nameUUIDFromBytes(appId.get().toByteArray()).toString().uppercase()
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<Wix xmlns=\"http://schemas.microsoft.com/wix/2006/wi\">")
            appendLine("  <Product Id=\"*\" Name=\"${xmlEscape(appName.get())}\" Language=\"1033\" Version=\"${msiVersion(versionValue())}\" Manufacturer=\"${xmlEscape(vendor.get())}\" UpgradeCode=\"$upgradeCode\">")
            appendLine("    <Package InstallerVersion=\"500\" Compressed=\"yes\" InstallScope=\"perMachine\" Platform=\"x64\" />")
            appendLine("    <MajorUpgrade DowngradeErrorMessage=\"A newer version is already installed.\" />")
            appendLine("    <MediaTemplate EmbedCab=\"yes\" />")
            if (icon != null) {
                appendLine("    <Icon Id=\"AppIcon\" SourceFile=\"${xmlEscape(icon.absolutePath)}\" />")
                appendLine("    <Property Id=\"ARPPRODUCTICON\" Value=\"AppIcon\" />")
            }
            appendLine("    <Directory Id=\"TARGETDIR\" Name=\"SourceDir\">")
            appendLine("      <Directory Id=\"ProgramFiles64Folder\">")
            appendLine("        <Directory Id=\"INSTALLDIR\" Name=\"${xmlEscape(appName.get())}\">")
            appendLine("          <Component Id=\"MainExecutable\" Guid=\"*\">")
            appendLine("            <File Id=\"MainExe\" Source=\"${xmlEscape(binary.absolutePath)}\" KeyPath=\"yes\">")
            appendLine("              <Shortcut Id=\"StartMenuShortcut\" Directory=\"ProgramMenuFolder\" Name=\"${xmlEscape(appName.get())}\" WorkingDirectory=\"INSTALLDIR\" Advertise=\"yes\" />")
            appendLine("            </File>")
            appendLine("          </Component>")
            appendLine("        </Directory>")
            appendLine("      </Directory>")
            appendLine("      <Directory Id=\"ProgramMenuFolder\" />")
            appendLine("    </Directory>")
            appendLine("    <Feature Id=\"MainFeature\" Title=\"${xmlEscape(appName.get())}\" Level=\"1\">")
            appendLine("      <ComponentRef Id=\"MainExecutable\" />")
            appendLine("    </Feature>")
            appendLine("  </Product>")
            appendLine("</Wix>")
        }
    }
}
