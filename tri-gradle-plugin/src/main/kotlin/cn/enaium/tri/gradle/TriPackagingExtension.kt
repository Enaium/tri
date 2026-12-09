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

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import javax.inject.Inject

/**
 * Metadata used by desktop and JVM packaging tasks.
 *
 * Defaults are derived from the Gradle project when the plugin is applied. Configure this block
 * when the package needs a display name, a stable bundle/package id, or an icon.
 */
public abstract class TriPackagingExtension @Inject constructor() {
    /** Human-readable application name used by installers and desktop entries. */
    public abstract val appName: Property<String>

    /** Reverse-DNS application id used for macOS bundles and Linux packages. */
    public abstract val appId: Property<String>

    /** Package version. Defaults to the Gradle project version, or `1.0.0` when unspecified. */
    public abstract val version: Property<String>

    /** Vendor/manufacturer/maintainer value written into package metadata. */
    public abstract val vendor: Property<String>

    /** Short package description. */
    public abstract val description: Property<String>

    /** Optional PNG, ICNS, or ICO icon used by the generated package. */
    public abstract val icon: RegularFileProperty

    /** Main class for the generated JVM distZip. */
    public abstract val mainClass: Property<String>

    /** Destination directory for generated installers and archives. */
    public abstract val outputDirectory: DirectoryProperty
}
