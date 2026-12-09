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
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import javax.inject.Inject

/**
 * Frontend build configuration.
 *
 * Defaults target the layout described in the Tri documentation:
 * `src/commonMain/vue` for the frontend project and `src/commonMain/resources` for its build
 * output, which is then embedded by the `cn.enaium.embedresource` plugin.
 */
public abstract class TriFrontendExtension @Inject constructor() {
    /** Directory containing `package.json`. */
    public abstract val directory: DirectoryProperty

    /** Vite/Webpack output directory. */
    public abstract val distDirectory: DirectoryProperty

    /** Generated TypeScript client imported by the frontend. */
    public abstract val typescriptFile: RegularFileProperty

    /** One of `npm`, `pnpm`, `yarn`, `bun`. Selects the default executable and arguments. */
    public abstract val packageManager: Property<String>

    /** Overrides the package manager executable (for example `npm.cmd` on Windows). */
    public abstract val executable: Property<String>

    /** Runs the install command before the build command. */
    public abstract val installDependencies: Property<Boolean>

    /** Arguments passed to the package manager for the install step. */
    public abstract val installArguments: ListProperty<String>

    /** Arguments passed to the package manager for the build step. */
    public abstract val buildArguments: ListProperty<String>
}
