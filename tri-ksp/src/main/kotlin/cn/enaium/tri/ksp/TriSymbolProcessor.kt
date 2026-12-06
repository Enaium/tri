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

package cn.enaium.tri.ksp

import cn.enaium.tri.codegen.TriApiSchema
import cn.enaium.tri.codegen.TriMethodSchema
import cn.enaium.tri.codegen.TriParamSchema
import cn.enaium.tri.codegen.TriPropertySchema
import cn.enaium.tri.codegen.TriSchema
import cn.enaium.tri.codegen.TriSchemaCodec
import cn.enaium.tri.codegen.TriSealedVariantSchema
import cn.enaium.tri.codegen.TriTypeSchema
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSTypeAlias
import com.google.devtools.ksp.symbol.KSTypeParameter
import com.google.devtools.ksp.symbol.KSValueParameter
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.Origin
import com.google.devtools.ksp.symbol.Visibility
import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.getVisibility
import com.google.devtools.ksp.getDeclaredProperties
import com.google.devtools.ksp.isLocal

/** KSP entry point. */
public class TriSymbolProcessorProvider : SymbolProcessorProvider {
    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        TriSymbolProcessor(environment.codeGenerator, environment.logger, environment.options)
}

private class TriSymbolProcessor(
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val options: Map<String, String>,
) : SymbolProcessor {
    private var schemaWritten = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        val symbols = resolver.getSymbolsWithAnnotation(TRIP_API)
            .filterIsInstance<KSClassDeclaration>()
            .filter { !it.isLocal() }
            .toList()

        if (symbols.isEmpty()) return emptyList()

        val packageName = options["tri.package"] ?: DEFAULT_PACKAGE

        val mapper = TsTypeMapper(logger)
        val apis = ArrayList<TriApiSchema>()
        var generated = 0

        for (symbol in symbols.sortedBy { it.qualifiedName?.asString() ?: it.simpleName.asString() }) {
            val api = generateApi(symbol, packageName, mapper) ?: continue
            apis.add(api.first)
            writeAdapter(api.first, api.second, symbol)
            generated++
        }

        if (generated > 0 && !schemaWritten) {
            schemaWritten = true
            validateTypeNames(mapper.types.values)
            writeSchema(apis, mapper.types.values.toList(), symbols)
        }

        return emptyList()
    }

    private fun generateApi(
        declaration: KSClassDeclaration,
        packageName: String,
        mapper: TsTypeMapper,
    ): Pair<TriApiSchema, String>? {
        if (declaration.classKind != ClassKind.INTERFACE) {
            logger.error("@TriApi can only be applied to interfaces", declaration)
            return null
        }
        if (declaration.typeParameters.isNotEmpty()) {
            logger.error("@TriApi interfaces cannot declare type parameters", declaration)
            return null
        }
        if (declaration.getVisibility() != Visibility.PUBLIC) {
            logger.error("@TriApi interfaces must be public", declaration)
            return null
        }

        val apiName = declaration.simpleName.asString()
        val qualifiedName = declaration.qualifiedName?.asString()
        if (qualifiedName == null) {
            logger.error("Cannot resolve the qualified name of '@TriApi $apiName'", declaration)
            return null
        }

        val annotation = declaration.annotations.firstOrNull { it.shortName.asString() == "TriApi" }
        val explicitClient = annotation?.stringArgument("name").orEmpty()
        val client = explicitClient.ifBlank { defaultClientName(apiName) }
        val rpcPrefix = annotation?.stringArgument("rpcPrefix").orEmpty().trimEnd('.')

        val methodNames = HashSet<String>()
        val methods = ArrayList<TriMethodSchema>()
        val bodies = StringBuilder()

        for (function in declaration.getDeclaredFunctions()
            .sortedBy { it.simpleName.asString() }) {
            val built = buildMethod(
                api = declaration,
                function = function,
                mapper = mapper,
                methodNames = methodNames,
                rpcPrefix = rpcPrefix,
            ) ?: continue
            methods.add(built.schema)
            bodies.append(built.body)
        }

        if (methods.isEmpty()) {
            logger.warn("@TriApi $apiName declares no methods", declaration)
        }

        val schema = TriApiSchema(
            name = apiName,
            client = client,
            rpcPrefix = rpcPrefix,
            methods = methods,
        )

        val code = buildString {
            appendLine("package $packageName")
            appendLine()
            appendLine("import cn.enaium.tri.json.TriJson")
            appendLine("import cn.enaium.tri.rpc.TriApiAdapter")
            appendLine("import cn.enaium.tri.rpc.TriRpcException")
            appendLine("import cn.enaium.tri.rpc.TriRpcRegistry")
            appendLine("import kotlinx.serialization.json.JsonArray")
            appendLine("import kotlinx.serialization.json.JsonNull")
            appendLine()
            appendLine("/** Generated from @TriApi $apiName. */")
            appendLine("public object ${apiName}TriAdapter : TriApiAdapter<$qualifiedName> {")
            appendLine("    override val apiName: String = \"$apiName\"")
            appendLine()
            appendLine("    override fun register(registry: TriRpcRegistry, api: $qualifiedName) {")
            append(bodies)
            appendLine("    }")
            appendLine("}")
        }

        return schema to code
    }

    private fun buildMethod(
        api: KSClassDeclaration,
        function: KSFunctionDeclaration,
        mapper: TsTypeMapper,
        methodNames: MutableSet<String>,
        rpcPrefix: String,
    ): BuiltMethod? {
        val name = function.simpleName.asString()
        if (!methodNames.add(name)) {
            logger.error(
                "Duplicate method '$name' in @TriApi ${api.simpleName.asString()}; " +
                    "overloads cannot be exposed over RPC",
                function,
            )
            return null
        }
        if (function.origin == Origin.SYNTHETIC) return null
        if (function.extensionReceiver != null) {
            logger.error("Extension functions are not supported on @TriApi: '$name'", function)
            return null
        }
        if (function.typeParameters.isNotEmpty()) {
            logger.error("Generic methods are not supported on @TriApi: '$name'", function)
            return null
        }
        if (function.getVisibility() != Visibility.PUBLIC) {
            logger.error("@TriApi methods must be public: '$name'", function)
            return null
        }

        val returnType = function.returnType?.resolve()
        if (returnType == null || returnType.isError) {
            logger.error("Cannot resolve the return type of '$name'", function)
            return null
        }

        val params = ArrayList<TriParamSchema>()
        val decoders = StringBuilder()
        for ((index, parameter) in function.parameters.withIndex()) {
            val built = buildParameter(function, parameter, index, mapper) ?: return null
            params.add(built.first)
            decoders.appendLine(
                "            val __arg$index: ${renderKotlinType(parameter.type.resolve())} = " +
                    "TriJson.decodeArgument(__args, $index)",
            )
        }

        val callArgs = function.parameters.indices.joinToString(", ") { "__arg$it" }
        val call = "api.${escapeKotlin(name)}($callArgs)"
        val isUnit = returnType.isUnit()

        val rpcName = if (rpcPrefix.isBlank()) {
            "${api.simpleName.asString()}.$name"
        } else {
            "$rpcPrefix.$name"
        }
        val body = buildString {
            appendLine("        registry.register(\"$rpcName\") { args ->")
            appendLine("            val __args = args as? JsonArray")
            appendLine(
                "                ?: throw TriRpcException(" +
                    "\"INVALID_ARGUMENTS\", " +
                    "\"Expected an argument array for ${api.simpleName.asString()}.$name\")",
            )
            append(decoders)
            if (isUnit) {
                appendLine("            $call")
                appendLine("            JsonNull")
            } else {
                appendLine("            TriJson.encode($call)")
            }
            appendLine("        }")
        }

        return BuiltMethod(
            schema = TriMethodSchema(
                name = name,
                params = params,
                returnType = mapper.tsType(returnType, asReturn = true),
            ),
            body = body,
        )
    }

    private fun buildParameter(
        function: KSFunctionDeclaration,
        parameter: KSValueParameter,
        index: Int,
        mapper: TsTypeMapper,
    ): Pair<TriParamSchema, Unit>? {
        val name = parameter.name?.asString() ?: "arg$index"
        if (parameter.isVararg) {
            logger.error("Vararg parameters are not supported on @TriApi: '$name'", function)
            return null
        }
        val type = parameter.type.resolve()
        if (type.isError) {
            logger.error("Cannot resolve parameter '$name'", function)
            return null
        }
        return TriParamSchema(
            name = name,
            type = mapper.tsType(type),
            optional = parameter.hasDefault,
        ) to Unit
    }

    private fun writeAdapter(
        api: TriApiSchema,
        code: String,
        declaration: KSClassDeclaration,
    ) {
        val file = codeGenerator.createNewFile(
            dependencies = Dependencies(false, declaration.containingFile!!),
            packageName = options["tri.package"] ?: DEFAULT_PACKAGE,
            fileName = "${api.name}TriAdapter",
            extensionName = "kt",
        )
        file.bufferedWriter().use { it.write(code) }
    }

    private fun validateTypeNames(types: Collection<TriTypeSchema>) {
        types.groupBy { it.name }.forEach { (name, definitions) ->
            if (definitions.size > 1) {
                logger.error(
                    "TypeScript type name '$name' is generated for multiple Kotlin types: " +
                        definitions.joinToString { it.kotlinName } +
                        ". Rename one of the Kotlin classes or move it out of the nested scope.",
                )
            }
        }
    }

    private fun writeSchema(
        apis: List<TriApiSchema>,
        types: List<TriTypeSchema>,
        symbols: List<KSClassDeclaration>,
    ) {
        val schema = TriSchema(
            apis = apis.sortedBy { it.name },
            types = types.sortedBy { it.name },
        )
        val files: Array<KSFile> = symbols.mapNotNull { it.containingFile }.toTypedArray()
        val output = codeGenerator.createNewFileByPath(
            dependencies = Dependencies(aggregating = true, *files),
            path = "META-INF/tri/schema",
            extensionName = "json",
        )
        output.bufferedWriter().use { it.write(TriSchemaCodec.encode(schema)) }
    }

    private fun defaultClientName(apiName: String): String {
        val base = apiName.removeSuffix("Api").ifBlank { apiName }
        return base.replaceFirstChar { it.lowercaseChar() }
    }

    private fun KSAnnotation.stringArgument(name: String): String? =
        arguments.firstOrNull { it.name?.asString() == name }?.value as? String

    private fun escapeKotlin(name: String): String =
        if (name in KOTLIN_KEYWORDS) "`$name`" else name

    private fun renderKotlinType(type: KSType): String {
        if (type.isError) return "kotlin.Any"
        val declaration = type.declaration
        val qualified = declaration.qualifiedName?.asString()
            ?: declaration.simpleName.asString()
        val arguments = type.arguments
        val base = if (arguments.isEmpty()) {
            qualified
        } else {
            qualified + arguments.joinToString(", ", "<", ">") { argument ->
                argument.type?.resolve()?.let(::renderKotlinType) ?: "*"
            }
        }
        return if (type.isMarkedNullable) "$base?" else base
    }

    private fun KSType.isUnit(): Boolean {
        var current = declaration
        while (current is KSTypeAlias) {
            current = current.type.resolve().declaration
        }
        return current.qualifiedName?.asString() == "kotlin.Unit"
    }

    private data class BuiltMethod(
        val schema: TriMethodSchema,
        val body: String,
    )

    private companion object {
        const val TRIP_API = "cn.enaium.tri.annotations.TriApi"
        const val DEFAULT_PACKAGE = "cn.enaium.tri.generated"
    }
}

private class TsTypeMapper(private val logger: KSPLogger) {
    val types = LinkedHashMap<String, TriTypeSchema>()
    private val inProgress = HashSet<String>()

    fun tsType(
        type: KSType,
        env: Map<String, String> = emptyMap(),
        asReturn: Boolean = false,
    ): String {
        if (type.isError) return "unknown"
        if (type.isUnitType()) {
            return when {
                asReturn -> "void"
                type.isMarkedNullable -> "Record<string, never> | null"
                else -> "Record<string, never>"
            }
        }
        return if (type.isMarkedNullable) {
            "${tsTypeNonNull(type, env, asReturn)} | null"
        } else {
            tsTypeNonNull(type, env, asReturn)
        }
    }

    private fun tsTypeNonNull(
        type: KSType,
        env: Map<String, String>,
        asReturn: Boolean,
    ): String {
        val declaration = type.declaration
        if (declaration is KSTypeParameter) {
            return env[declaration.simpleName.asString()] ?: "unknown"
        }
        if (declaration is KSTypeAlias) {
            val aliasEnv = LinkedHashMap<String, String>()
            declaration.typeParameters.forEachIndexed { index, parameter ->
                val argument = type.arguments.getOrNull(index)?.type?.resolve()
                aliasEnv[parameter.simpleName.asString()] =
                    argument?.let { tsType(it, env) } ?: "unknown"
            }
            return tsType(declaration.type.resolve(), env + aliasEnv, asReturn)
        }

        val qualified = declaration.qualifiedName?.asString()
        when (qualified) {
            "kotlin.String", "kotlin.Char" -> return "string"
            "kotlin.Boolean" -> return "boolean"
            "kotlin.Byte", "kotlin.Short", "kotlin.Int", "kotlin.Long",
            "kotlin.Float", "kotlin.Double",
            "kotlin.UByte", "kotlin.UShort", "kotlin.UInt", "kotlin.ULong",
            -> return "number"
            "kotlin.ByteArray", "kotlin.ShortArray", "kotlin.IntArray",
            "kotlin.LongArray", "kotlin.FloatArray", "kotlin.DoubleArray",
            "kotlin.UByteArray", "kotlin.UShortArray", "kotlin.UIntArray",
            "kotlin.ULongArray",
            -> return "number[]"
            "kotlin.CharArray" -> return "string[]"
            "kotlin.Any" -> return "unknown"
            "kotlin.Nothing" -> return "never"
            "kotlin.collections.List", "kotlin.collections.MutableList",
            "kotlin.collections.Set", "kotlin.collections.MutableSet",
            "kotlin.collections.Collection", "kotlin.collections.MutableCollection",
            "kotlin.collections.Iterable", "kotlin.collections.MutableIterable",
            "kotlin.collections.ArrayList", "kotlin.collections.HashSet",
            "kotlin.collections.LinkedHashSet", "kotlin.Array",
            -> return arrayOf(type, env)
            "kotlin.collections.Map", "kotlin.collections.MutableMap",
            "kotlin.collections.HashMap", "kotlin.collections.LinkedHashMap",
            -> {
                val value = type.arguments.getOrNull(1)?.type?.resolve()
                val rendered = value?.let { tsType(it, env) } ?: "unknown"
                return "Record<string, $rendered>"
            }
            "kotlin.Pair" -> {
                val first = type.arguments.getOrNull(0)?.type?.resolve()
                    ?.let { tsType(it, env) } ?: "unknown"
                val second = type.arguments.getOrNull(1)?.type?.resolve()
                    ?.let { tsType(it, env) } ?: "unknown"
                return "{ first: $first; second: $second }"
            }
            "kotlin.Triple" -> {
                val first = type.arguments.getOrNull(0)?.type?.resolve()
                    ?.let { tsType(it, env) } ?: "unknown"
                val second = type.arguments.getOrNull(1)?.type?.resolve()
                    ?.let { tsType(it, env) } ?: "unknown"
                val third = type.arguments.getOrNull(2)?.type?.resolve()
                    ?.let { tsType(it, env) } ?: "unknown"
                return "{ first: $first; second: $second; third: $third }"
            }
            "kotlin.time.Duration", "kotlin.uuid.Uuid" -> return "string"
            "kotlinx.datetime.Instant", "kotlinx.datetime.LocalDate",
            "kotlinx.datetime.LocalTime", "kotlinx.datetime.LocalDateTime",
            "kotlinx.datetime.TimeZone", "kotlinx.datetime.UtcOffset",
            "kotlinx.datetime.DatePeriod", "kotlinx.datetime.DateTimePeriod",
            -> return "string"
            "kotlinx.serialization.json.JsonElement" -> return "JsonValue"
            "kotlinx.serialization.json.JsonObject" ->
                return "{ [key: string]: JsonValue }"
            "kotlinx.serialization.json.JsonArray" -> return "JsonValue[]"
            "kotlinx.serialization.json.JsonPrimitive" ->
                return "string | number | boolean"
            "kotlinx.serialization.json.JsonNull" -> return "null"
        }

        val clazz = declaration as? KSClassDeclaration ?: return "unknown"
        if (qualified == null) return "unknown"

        if (clazz.classKind == ClassKind.ENUM_CLASS) {
            addEnum(clazz)
            return tsName(clazz)
        }
        if (clazz.classKind != ClassKind.CLASS &&
            clazz.classKind != ClassKind.INTERFACE &&
            clazz.classKind != ClassKind.OBJECT
        ) {
            logger.error("Unsupported Kotlin type '$qualified' in a @TriApi signature", clazz)
            return "unknown"
        }

        if (Modifier.SEALED in clazz.modifiers) {
            if (!addSealed(clazz)) return "unknown"
            val base = tsName(clazz)
            if (clazz.typeParameters.isEmpty()) return base
            return base + clazz.typeParameters.indices.joinToString(", ", "<", ">") { index ->
                type.arguments.getOrNull(index)?.type?.resolve()?.let { tsType(it, env) }
                    ?: "unknown"
            }
        }

        if (Modifier.VALUE in clazz.modifiers) {
            if (!clazz.hasSerializableAnnotation()) {
                logger.error("Value class '$qualified' must be @Serializable", clazz)
                return "unknown"
            }
            val underlying = clazz.primaryConstructor?.parameters?.firstOrNull()?.type?.resolve()
            if (underlying == null) {
                logger.error("Cannot resolve the underlying type of value class '$qualified'", clazz)
                return "unknown"
            }
            val valueEnv = clazz.typeParameters.mapIndexed { index, parameter ->
                val argument = type.arguments.getOrNull(index)?.type?.resolve()
                parameter.simpleName.asString() to
                    (argument?.let { tsType(it, env) } ?: "unknown")
            }.toMap()
            return tsType(underlying, valueEnv)
        }

        if (!clazz.hasSerializableAnnotation()) {
            logger.error(
                "Type '$qualified' is used in a @TriApi signature but is not @Serializable",
                clazz,
            )
            return "unknown"
        }
        if (clazz.classKind == ClassKind.INTERFACE) {
            logger.error(
                "Interface '$qualified' cannot be serialized directly; make it sealed or use a concrete @Serializable class",
                clazz,
            )
            return "unknown"
        }

        addInterface(clazz)
        val base = tsName(clazz)
        val parameters = clazz.typeParameters
        if (parameters.isEmpty()) return base
        return base + parameters.indices.joinToString(", ", "<", ">") { index ->
            val argument = type.arguments.getOrNull(index)?.type?.resolve()
            argument?.let { tsType(it, env) } ?: "unknown"
        }
    }

    private fun arrayOf(type: KSType, env: Map<String, String>): String {
        val element = type.arguments.firstOrNull()?.type?.resolve()
        if (element == null) return "unknown[]"
        val rendered = tsType(element, env)
        return if (rendered.contains(" | ") || rendered.contains(" & ")) {
            "($rendered)[]"
        } else {
            "$rendered[]"
        }
    }

    private fun addEnum(clazz: KSClassDeclaration) {
        val qualified = clazz.qualifiedName?.asString() ?: return
        if (types.containsKey(qualified) || !inProgress.add(qualified)) return
        val values = clazz.declarations
            .filterIsInstance<KSClassDeclaration>()
            .filter { it.classKind == ClassKind.ENUM_ENTRY }
            .map { it.serialName() ?: it.simpleName.asString() }
            .toList()
        types[qualified] = TriTypeSchema(
            kotlinName = qualified,
            name = tsName(clazz),
            kind = "enum",
            values = values,
        )
        inProgress.remove(qualified)
    }

    private fun addSealed(clazz: KSClassDeclaration): Boolean {
        val qualified = clazz.qualifiedName?.asString() ?: return false
        if (types.containsKey(qualified)) return true
        if (!inProgress.add(qualified)) return true

        if (!clazz.hasSerializableAnnotation()) {
            logger.error("Sealed type '$qualified' must be @Serializable", clazz)
            inProgress.remove(qualified)
            return false
        }
        val baseTypeParameters = clazz.typeParameters.map { it.simpleName.asString() }
        val discriminator = clazz.annotations.firstOrNull {
            it.annotationType.resolve().declaration.qualifiedName?.asString() ==
                "kotlinx.serialization.json.JsonClassDiscriminator"
        }?.arguments?.firstOrNull()?.value as? String ?: "type"

        val variants = ArrayList<TriSealedVariantSchema>()
        for (subclass in clazz.getSealedSubclasses().sortedBy { tsName(it) }) {
            if (!subclass.hasSerializableAnnotation()) {
                logger.error(
                    "Sealed subclass '${subclass.qualifiedName?.asString()}' must be @Serializable",
                    subclass,
                )
                continue
            }

            val subclassTypeParameters = subclass.typeParameters.map { it.simpleName.asString() }
            val added = if (Modifier.SEALED in subclass.modifiers) {
                addSealed(subclass)
            } else {
                addInterface(subclass)
                true
            }
            if (!added) {
                logger.error(
                    "Cannot generate a TypeScript variant for '${subclass.qualifiedName?.asString()}'",
                    subclass,
                )
                continue
            }

            val variantType = variantType(
                base = clazz,
                subclass = subclass,
                baseTypeParameters = baseTypeParameters,
                subclassTypeParameters = subclassTypeParameters,
            )
            variants.add(
                TriSealedVariantSchema(
                    type = variantType,
                    tag = subclass.serialName()
                        ?: subclass.qualifiedName?.asString()
                        ?: subclass.simpleName.asString(),
                ),
            )
        }

        if (variants.isEmpty()) {
            logger.error("Sealed type '$qualified' has no usable variants", clazz)
            inProgress.remove(qualified)
            return false
        }

        types[qualified] = TriTypeSchema(
            kotlinName = qualified,
            name = tsName(clazz),
            kind = "union",
            typeParameters = baseTypeParameters,
            discriminator = discriminator,
            variants = variants,
        )
        inProgress.remove(qualified)
        return true
    }

    private fun variantType(
        base: KSClassDeclaration,
        subclass: KSClassDeclaration,
        baseTypeParameters: List<String>,
        subclassTypeParameters: List<String>,
    ): String {
        val baseName = tsName(subclass)
        if (subclassTypeParameters.isEmpty()) return baseName

        val baseQualified = base.qualifiedName?.asString()
        val baseType = subclass.superTypes
            .map { it.resolve() }
            .firstOrNull {
                (it.declaration as? KSClassDeclaration)?.qualifiedName?.asString() == baseQualified
            }

        val mapping = HashMap<String, String>()
        baseType?.arguments?.forEachIndexed { index, argument ->
            val parameterName = baseTypeParameters.getOrNull(index) ?: return@forEachIndexed
            val typeParameter = argument.type?.resolve()?.declaration as? KSTypeParameter
                ?: return@forEachIndexed
            mapping[typeParameter.simpleName.asString()] = parameterName
        }

        val arguments = subclassTypeParameters.joinToString(", ", "<", ">") { parameter ->
            mapping[parameter] ?: "unknown"
        }
        return baseName + arguments
    }

    private fun addInterface(clazz: KSClassDeclaration) {
        val qualified = clazz.qualifiedName?.asString() ?: return
        if (types.containsKey(qualified) || !inProgress.add(qualified)) return

        val typeParameters = clazz.typeParameters.map { it.simpleName.asString() }
        val env = typeParameters.associateWith { it }
        val properties = LinkedHashMap<String, TriPropertySchema>()

        for (superType in clazz.superTypes) {
            collectInheritedProperties(superType.resolve(), env, properties, HashSet())
        }

        for (property in clazz.getDeclaredProperties()) {
            if (!property.isSerialized()) continue
            val name = property.serialName() ?: property.simpleName.asString()
            properties[name] = TriPropertySchema(
                name = name,
                type = tsType(property.type.resolve(), env),
                optional = property.hasDefaultValue(),
            )
        }

        types[qualified] = TriTypeSchema(
            kotlinName = qualified,
            name = tsName(clazz),
            kind = "interface",
            typeParameters = typeParameters,
            properties = properties.values.toList(),
        )
        inProgress.remove(qualified)
    }

    private fun collectInheritedProperties(
        type: KSType,
        env: Map<String, String>,
        out: MutableMap<String, TriPropertySchema>,
        visited: MutableSet<String>,
    ) {
        val declaration = type.declaration as? KSClassDeclaration ?: return
        val qualified = declaration.qualifiedName?.asString() ?: return
        if (!visited.add(qualified)) return
        if (!declaration.hasSerializableAnnotation()) return
        if (declaration.classKind != ClassKind.CLASS &&
            declaration.classKind != ClassKind.OBJECT
        ) {
            return
        }

        for (superType in declaration.superTypes) {
            collectInheritedProperties(superType.resolve(), env, out, visited)
        }

        for (property in declaration.getDeclaredProperties()) {
            if (!property.isSerialized()) continue
            val name = property.serialName() ?: property.simpleName.asString()
            val resolved = runCatching { property.asMemberOf(type) }
                .getOrElse { property.type.resolve() }
            out[name] = TriPropertySchema(
                name = name,
                type = tsType(resolved, env),
                optional = property.hasDefaultValue(),
            )
        }
    }

    private fun KSPropertyDeclaration.hasDefaultValue(): Boolean =
        (parentDeclaration as? KSClassDeclaration)
            ?.primaryConstructor
            ?.parameters
            ?.firstOrNull { it.name?.asString() == simpleName.asString() }
            ?.hasDefault == true

    private fun KSClassDeclaration.hasSerializableAnnotation(): Boolean =
        annotations.any {
            it.annotationType.resolve().declaration.qualifiedName?.asString() ==
                "kotlinx.serialization.Serializable"
        }

    private fun KSAnnotated.hasAnnotation(qualified: String): Boolean =
        annotations.any {
            it.annotationType.resolve().declaration.qualifiedName?.asString() == qualified
        }

    private fun KSAnnotated.serialName(): String? {
        val annotation = annotations.firstOrNull {
            it.annotationType.resolve().declaration.qualifiedName?.asString() ==
                "kotlinx.serialization.SerialName"
        } ?: return null
        return annotation.arguments.firstOrNull()?.value as? String
    }

    private fun KSPropertyDeclaration.isSerialized(): Boolean =
        extensionReceiver == null &&
            hasBackingField &&
            !isDelegated() &&
            !hasAnnotation("kotlinx.serialization.Transient")

    private fun KSType.isUnitType(): Boolean {
        var current = declaration
        var guard = 0
        while (current is KSTypeAlias && guard++ < 32) {
            current = current.type.resolve().declaration
        }
        return current.qualifiedName?.asString() == "kotlin.Unit"
    }

    private fun tsName(clazz: KSClassDeclaration): String {
        val segments = ArrayDeque<String>()
        var current: KSDeclaration? = clazz
        while (current is KSClassDeclaration) {
            segments.addFirst(current.simpleName.asString())
            current = current.parentDeclaration
        }
        return segments.joinToString("_")
    }
}

private val KOTLIN_KEYWORDS = setOf(
    "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in",
    "interface", "is", "null", "object", "package", "return", "super", "this", "throw", "true",
    "try", "typealias", "typeof", "val", "var", "when", "while", "by", "catch", "constructor",
    "delegate", "dynamic", "field", "file", "finally", "get", "import", "init", "param", "property",
    "receiver", "set", "setparam", "where", "actual", "abstract", "annotation", "companion", "const",
    "crossinline", "data", "enum", "expect", "external", "final", "infix", "inline", "inner",
    "internal", "lateinit", "noinline", "open", "operator", "out", "override", "private",
    "protected", "public", "reified", "sealed", "suspend", "tailrec", "vararg", "value",
)
