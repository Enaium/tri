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

import org.gradle.api.Action
import org.gradle.api.model.ObjectFactory

/** Root `tri { }` extension. */
public open class TriExtension(objects: ObjectFactory) {
    public val frontend: TriFrontendExtension =
        objects.newInstance(TriFrontendExtension::class.java)

    public val packaging: TriPackagingExtension =
        objects.newInstance(TriPackagingExtension::class.java)

    public val npm: TriNpmExtension =
        objects.newInstance(TriNpmExtension::class.java)

    public fun frontend(action: Action<TriFrontendExtension>) {
        action.execute(frontend)
    }

    public fun packaging(action: Action<TriPackagingExtension>) {
        action.execute(packaging)
    }

    public fun npm(action: Action<TriNpmExtension>) {
        action.execute(npm)
    }

    /**
     * Project path (for example `:api`) whose KSP processing produces the `@TriApi` schemas.
     *
     * Keep API declarations in a module without the embed-resource plugin. Wiring KSP inside the
     * same module as embedded frontend resources would create a task cycle:
     * `embedResources -> triBuildFrontend -> generateTriTypeScript -> ksp -> embedResources`.
     */
    public var generateTypesFromProject: String? = null

    public fun generateTypesFrom(projectPath: String) {
        generateTypesFromProject = projectPath
    }
}
