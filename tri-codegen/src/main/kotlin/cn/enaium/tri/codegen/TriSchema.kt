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

package cn.enaium.tri.codegen

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Schema emitted by the KSP processor and consumed by the Gradle plugin. */
@Serializable
public data class TriSchema(
    public val version: Int = 1,
    public val apis: List<TriApiSchema> = emptyList(),
    public val types: List<TriTypeSchema> = emptyList(),
)

@Serializable
public data class TriApiSchema(
    /** Kotlin interface name, also used as the RPC method prefix. */
    public val name: String,
    /** Property name under `tri` in the generated TypeScript client. */
    public val client: String,
    /** Method namespace; empty means `<name>.<method>`. */
    public val rpcPrefix: String = "",
    public val methods: List<TriMethodSchema> = emptyList(),
)

@Serializable
public data class TriMethodSchema(
    public val name: String,
    public val params: List<TriParamSchema> = emptyList(),
    /** TypeScript return type, `void` for Unit. */
    public val returnType: String = "void",
)

@Serializable
public data class TriParamSchema(
    public val name: String,
    /** TypeScript type. */
    public val type: String,
    /** Whether the Kotlin parameter has a default value and can be omitted. */
    public val optional: Boolean = false,
)

@Serializable
public data class TriTypeSchema(
    /** Fully qualified Kotlin name, used as the merge key. */
    public val kotlinName: String,
    /** TypeScript type name. */
    public val name: String,
    /** `interface`, `enum` or `union` (sealed). */
    public val kind: String,
    public val typeParameters: List<String> = emptyList(),
    public val values: List<String> = emptyList(),
    public val properties: List<TriPropertySchema> = emptyList(),
    /** Discriminator property for `union` (sealed) types. */
    public val discriminator: String? = null,
    /** Variants of a `union` (sealed) type. */
    public val variants: List<TriSealedVariantSchema> = emptyList(),
)

@Serializable
public data class TriSealedVariantSchema(
    /** TypeScript type expression, usually the flattened subclass name. */
    public val type: String,
    /** Value of the discriminator field. */
    public val tag: String,
)

@Serializable
public data class TriPropertySchema(
    public val name: String,
    public val type: String,
    /** Whether the Kotlin property has a default and can be omitted. */
    public val optional: Boolean = false,
)

/** Reads, writes and merges schemas. */
public object TriSchemaCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    public fun decode(text: String): TriSchema = json.decodeFromString(TriSchema.serializer(), text)

    public fun encode(schema: TriSchema): String = json.encodeToString(TriSchema.serializer(), schema)

    /**
     * Merges schemas produced by multiple KSP targets.
     *
     * Identical definitions are deduplicated. Conflicting API, method or type definitions fail
     * the build instead of silently generating an unusable client.
     */
    public fun merge(schemas: List<TriSchema>): TriSchema {
        val apis = LinkedHashMap<String, TriApiSchema>()
        val types = LinkedHashMap<String, TriTypeSchema>()
        val typeNames = HashMap<String, String>()

        for (schema in schemas) {
            for (api in schema.apis) {
                val existing = apis[api.name]
                if (existing == null) {
                    apis[api.name] = api
                    continue
                }
                require(existing.client == api.client) {
                    "API '${api.name}' declares conflicting client names: '${existing.client}' and '${api.client}'"
                }
                require(existing.rpcPrefix == api.rpcPrefix) {
                    "API '${api.name}' declares conflicting RPC prefixes: " +
                        "'${existing.rpcPrefix}' and '${api.rpcPrefix}'"
                }
                val methods = LinkedHashMap<String, TriMethodSchema>()
                for (method in existing.methods) methods[method.name] = method
                for (method in api.methods) {
                    val previous = methods.put(method.name, method)
                    require(previous == null || previous == method) {
                        "API '${api.name}' declares conflicting method '${method.name}'"
                    }
                }
                apis[api.name] = existing.copy(methods = methods.values.toList())
            }

            for (type in schema.types) {
                val existing = types[type.kotlinName]
                if (existing != null) {
                    require(existing == type) {
                        "Type '${type.kotlinName}' has conflicting definitions"
                    }
                    continue
                }
                val previousKotlin = typeNames.put(type.name, type.kotlinName)
                require(previousKotlin == null || previousKotlin == type.kotlinName) {
                    "TypeScript type name '${type.name}' is used by both '$previousKotlin' and '${type.kotlinName}'"
                }
                types[type.kotlinName] = type
            }
        }

        return TriSchema(
            version = 1,
            apis = apis.values.sortedBy { it.name },
            types = types.values.sortedBy { it.name },
        )
    }
}
