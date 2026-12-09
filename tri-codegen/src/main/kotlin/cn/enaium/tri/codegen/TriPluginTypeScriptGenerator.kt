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

import kotlinx.serialization.json.JsonPrimitive

/**
 * Generates the standalone TypeScript client shipped in a plugin npm package.
 *
 * This is deliberately separate from [TriTypeScriptGenerator], which emits the application client
 * object. A plugin package exposes named functions and validates its package metadata against the
 * Gradle project version.
 */
public object TriPluginTypeScriptGenerator {
    /** TypeScript keywords that cannot be used as top-level function binding names. */
    private val reservedBindings: Set<String> = setOf(
        "await", "break", "case", "catch", "class", "const", "continue", "debugger", "default",
        "delete", "do", "else", "enum", "export", "extends", "false", "finally", "for", "function",
        "if", "implements", "import", "in", "instanceof", "interface", "let", "new", "null", "package",
        "private", "protected", "public", "return", "static", "super", "switch", "this", "throw", "true",
        "try", "typeof", "var", "void", "while", "with", "yield",
    )

    private val identifier = Regex("[A-Za-z_$][A-Za-z0-9_$]*")

    public fun generate(
        schema: TriSchema,
        packageName: String,
        packageVersion: String,
        projectVersion: String,
    ): String {
        require(schema.apis.size == 1) {
            "a plugin npm package must declare exactly one @TriApi interface"
        }
        val api = schema.apis.single()
        val rpcPrefix = api.rpcPrefix.trim().trimEnd('.')
        val pluginId = (rpcPrefix.substringAfterLast('.', "").ifBlank { api.client }).trim()
        require(pluginId.isNotEmpty()) {
            "cannot derive a plugin id from rpcPrefix '${api.rpcPrefix}'"
        }
        val scopedName = "@enaium/tri-plugin-$pluginId"
        require(packageName == "tri-plugin-$pluginId" || packageName == scopedName) {
            "package name '$packageName' must be 'tri-plugin-$pluginId' or '$scopedName'"
        }
        require(packageVersion == projectVersion) {
            "package version '$packageVersion' does not match Gradle plugin version '$projectVersion'"
        }
        requireIdentifier(api.name, "API name")

        schema.types.forEach { type ->
            requireIdentifier(type.name, "type name")
            when (type.kind) {
                "interface" -> type.properties.forEach {
                    requireIdentifier(it.name, "${type.name} property")
                }

                "enum" -> Unit

                "union" -> require(type.variants.isNotEmpty()) {
                    "${type.name} union has no variants"
                }

                else -> error("unsupported type kind '${type.kind}'")
            }
        }

        val methodNames = HashSet<String>()
        api.methods.forEach { method ->
            requireIdentifier(method.name, "method name")
            require(methodNames.add(method.name)) { "duplicate method '${method.name}'" }
            method.params.forEach { requireIdentifier(it.name, "${method.name} parameter") }
        }

        return buildString {
            appendLine("// Generated from schema.json by the Tri Gradle plugin.")
            appendLine("// Do not edit by hand.")
            appendLine()
            appendLine("export interface TriRuntime {")
            appendLine("  invoke<T = unknown>(method: string, args?: unknown[]): Promise<T>;")
            appendLine("}")
            appendLine()
            appendLine("export const PLUGIN_ID = ${quoted(pluginId)} as const;")
            appendLine()

            schema.types.forEach { type -> emitType(this, type) }

            appendLine("export interface ${api.name} {")
            api.methods.forEach { method -> appendLine("  ${methodSignature(method)}") }
            appendLine("}")
            appendLine()
            appendLine("function runtime(): TriRuntime {")
            appendLine("  const value = (globalThis as { tri?: TriRuntime }).tri;")
            appendLine("  if (!value) throw new Error(\"tri: native runtime is not attached\");")
            appendLine("  return value;")
            appendLine("}")
            appendLine()

            api.methods.forEach { method ->
                val exportName = functionName(method.name)
                appendLine("export function ${exportName}${parameters(method)}: Promise<${method.returnType}> {")
                val rpcName = if (rpcPrefix.isBlank()) {
                    "${api.name}.${method.name}"
                } else {
                    "$rpcPrefix.${method.name}"
                }
                val args = method.params.map { it.name }
                if (args.isEmpty()) {
                    appendLine("  return runtime().invoke<${method.returnType}>(${quoted(rpcName)});")
                } else {
                    appendLine(
                        "  return runtime().invoke<${method.returnType}>(" +
                            "${quoted(rpcName)}, [${args.joinToString(", ")}]);",
                    )
                }
                appendLine("}")
                if (exportName != method.name) {
                    appendLine("export { $exportName as ${method.name} };")
                }
                appendLine()
            }
        }
    }

    private fun emitType(out: StringBuilder, type: TriTypeSchema) {
        val typeParameters = type.typeParameters.joinToString(", ", "<", ">")
            .takeIf { type.typeParameters.isNotEmpty() }.orEmpty()
        when (type.kind) {
            "interface" -> {
                out.appendLine("export interface ${type.name}$typeParameters {")
                type.properties.forEach { property ->
                    val optional = if (property.optional) "?" else ""
                    out.appendLine("  ${key(property.name)}$optional: ${property.type};")
                }
                out.appendLine("}")
            }

            "enum" -> {
                val values = type.values.ifEmpty { listOf("__empty") }
                out.appendLine("export type ${type.name} = ${values.joinToString(" | ") { quoted(it) }};")
            }

            "union" -> {
                out.appendLine("export type ${type.name}$typeParameters =")
                type.variants.forEachIndexed { index, variant ->
                    val suffix = if (index == type.variants.lastIndex) ";" else ""
                    val discriminator = key(type.discriminator ?: "type")
                    out.appendLine(
                        "  | ({ $discriminator: ${quoted(variant.tag)} } & (${variant.type}))$suffix",
                    )
                }
            }

            else -> error("unsupported type kind '${type.kind}'")
        }
        out.appendLine()
    }

    private fun methodSignature(method: TriMethodSchema): String {
        val parameters = method.params.mapIndexed { index, param ->
            val name = parameterName(param.name, index)
            "$name${if (param.optional) "?" else ""}: ${param.type}"
        }.joinToString(", ")
        return "${key(method.name)}($parameters): Promise<${method.returnType}>;"
    }

    private fun parameters(method: TriMethodSchema): String =
        method.params.mapIndexed { index, param ->
            val name = parameterName(param.name, index)
            "$name${if (param.optional) "?" else ""}: ${param.type}"
        }.joinToString(", ", "(", ")")

    private fun parameterName(name: String, index: Int): String {
        val candidate = if (identifier.matches(name)) name else "arg$index"
        return if (candidate in reservedBindings) "arg$index" else candidate
    }

    private fun functionName(name: String): String =
        if (name in reservedBindings) "__tri_$name" else name

    private fun requireIdentifier(value: String, label: String) {
        require(identifier.matches(value)) {
            "$label is not a valid TypeScript identifier: $value"
        }
    }

    private fun key(value: String): String =
        if (identifier.matches(value)) value else quoted(value)

    private fun quoted(value: String): String = JsonPrimitive(value).toString()
}
