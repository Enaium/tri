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

package cn.enaium.tri.annotations

/**
 * Marks an interface as a Tri API surface.
 *
 * The Tri KSP processor reads every interface annotated with this annotation and generates:
 *
 * - a Kotlin adapter that registers each method on the runtime RPC registry;
 * - a TypeScript client with typed methods and return values.
 *
 * All parameter and return types must be serializable with kotlinx.serialization.
 *
 * ```kotlin
 * @TriApi
 * interface UserApi {
 *     suspend fun getInfo(): UserInfo
 * }
 * ```
 *
 * @property name Client name used in TypeScript. When empty, it is derived from the interface
 * name (`UserApi` becomes `user`).
 * @property rpcPrefix Optional method namespace. When non-empty, methods are registered as
 * `<rpcPrefix>.<method>` instead of `<ApiName>.<method>`. Plugins use this to register methods
 * under `plugin.<id>.*`.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
@MustBeDocumented
public annotation class TriApi(
    val name: String = "",
    val rpcPrefix: String = "",
)
