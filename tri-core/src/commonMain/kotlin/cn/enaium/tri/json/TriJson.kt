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

package cn.enaium.tri.json

import cn.enaium.tri.rpc.TriRpcException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

/** JSON configuration and helpers shared by the bridge and generated adapters. */
public object TriJson {
    public val default: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    /**
     * Decodes positional argument [index] as [T].
     *
     * Missing arguments decode as JSON null, so nullable parameters accept them and non-null
     * parameters fail with [TriRpcException].
     */
    public inline fun <reified T> decodeArgument(args: JsonArray, index: Int): T {
        return try {
            default.decodeFromJsonElement(args.getOrNull(index) ?: JsonNull)
        } catch (throwable: Throwable) {
            throw TriRpcException(
                code = "INVALID_ARGUMENTS",
                message = "Argument $index is not a valid ${T::class.simpleName}",
                cause = throwable,
            )
        }
    }

    /** Encodes a return value as JSON. */
    public inline fun <reified T> encode(value: T): JsonElement =
        default.encodeToJsonElement(value)
}
