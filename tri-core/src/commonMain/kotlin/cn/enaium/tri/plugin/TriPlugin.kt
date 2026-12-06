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

package cn.enaium.tri.plugin

import cn.enaium.tri.TriConfig
import cn.enaium.tri.TriRuntime
import cn.enaium.tri.event.TriEventBus
import cn.enaium.tri.event.TriSubscription
import cn.enaium.tri.rpc.TriApiAdapter
import cn.enaium.tri.rpc.TriRpcHandler
import cn.enaium.tri.rpc.TriRpcRegistry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

/**
 * A unit of optional runtime functionality.
 *
 * Plugins are installed before [TriRuntime.start] when possible. All RPC and event names
 * registered through [TriPluginContext] are owned by the plugin and are removed when its
 * [TriPluginHandle] is closed or the runtime shuts down.
 */
public interface TriPlugin {
    /** Stable identifier used as the namespace for this plugin's RPC methods and events. */
    public val id: String

    /** Registers the plugin's RPC handlers, event listeners, and resources. */
    public fun install(context: TriPluginContext)
}

/** Handle that removes a plugin and all of its runtime registrations. */
public class TriPluginHandle internal constructor(
    public val id: String,
    private val manager: TriPluginManager,
) : AutoCloseable {
    override fun close() {
        manager.uninstall(id)
    }
}

/**
 * Per-installation facade passed to [TriPlugin.install].
 *
 * RPC methods and events are automatically namespaced as `plugin.<id>.<name>` so plugins cannot
 * accidentally collide with application API names. Every registration made through this context
 * is removed when the plugin is uninstalled.
 */
public class TriPluginContext internal constructor(
    public val pluginId: String,
    public val runtime: TriRuntime,
) {
    private val methods = mutableListOf<String>()
    private val subscriptions = mutableListOf<TriSubscription>()
    private val disposables = mutableListOf<() -> Unit>()
    private var disposed = false

    public val config: TriConfig
        get() = runtime.config

    public val rpc: TriRpcRegistry
        get() = runtime.rpc

    public val events: TriEventBus
        get() = runtime.events

    /** Returns the fully qualified RPC name for [method] in this plugin. */
    public fun rpcName(method: String): String {
        requireMethodName(method)
        return "plugin.$pluginId.$method"
    }

    /** Returns the fully qualified event name for [name] in this plugin. */
    public fun eventName(name: String): String {
        requireMethodName(name)
        return "plugin.$pluginId.$name"
    }

    /** Registers [handler] under the plugin's namespace. */
    public fun rpc(method: String, handler: TriRpcHandler) {
        checkNotDisposed()
        val name = rpcName(method)
        rpc.register(name, handler)
        methods += name
    }

    /**
     * Registers a KSP-generated API adapter through the plugin's lifecycle.
     *
     * Adapters that use [cn.enaium.tri.annotations.TriApi.rpcPrefix] already carry their full RPC
     * names, so they are registered verbatim and unregistered when the plugin is disposed.
     */
    public fun <T : Any> rpcAdapter(adapter: TriApiAdapter<T>, api: T) {
        checkNotDisposed()
        val adapterMethods = mutableListOf<String>()
        val tracking = object : TriRpcRegistry {
            override fun register(name: String, handler: TriRpcHandler) {
                rpc.register(name, handler)
                adapterMethods += name
            }

            override fun unregister(name: String) {
                rpc.unregister(name)
                adapterMethods -= name
            }

            override suspend fun dispatch(method: String, args: JsonElement): JsonElement =
                rpc.dispatch(method, args)
        }
        try {
            adapter.register(tracking, api)
        } catch (throwable: Throwable) {
            adapterMethods.forEach(rpc::unregister)
            throw throwable
        }
        methods += adapterMethods
    }

    /** Emits a plugin-namespaced event to JavaScript and local listeners. */
    public fun emit(name: String, payload: JsonElement = JsonNull): Boolean {
        checkNotDisposed()
        return events.emit(eventName(name), payload)
    }

    /** Listens for a plugin-namespaced event; the subscription is canceled on dispose. */
    public fun onEvent(name: String, handler: (JsonElement) -> Unit) {
        checkNotDisposed()
        subscriptions += events.on(eventName(name), handler)
    }

    /** Launches a coroutine on the runtime scope. */
    public fun launch(block: suspend CoroutineScope.() -> Unit): Job =
        runtime.launch(block)

    /** Registers cleanup work run when the plugin is removed. */
    public fun onDispose(block: () -> Unit) {
        checkNotDisposed()
        disposables += block
    }

    internal fun dispose() {
        if (disposed) return
        disposed = true
        disposables.asReversed().forEach { callback ->
            try {
                callback()
            } catch (_: Throwable) {
                // Cleanup must continue even when one callback fails.
            }
        }
        subscriptions.forEach { subscription ->
            try {
                subscription.cancel()
            } catch (_: Throwable) {
                // Cleanup must continue even when one subscription fails.
            }
        }
        methods.forEach(rpc::unregister)
        disposables.clear()
        subscriptions.clear()
        methods.clear()
    }

    private fun checkNotDisposed() {
        check(!disposed) { "Plugin '$pluginId' is already disposed" }
    }

    private fun requireMethodName(name: String) {
        require(NAME_PATTERN.matches(name)) {
            "Plugin method and event names must match ${NAME_PATTERN.pattern}"
        }
    }

    private companion object {
        private val NAME_PATTERN = Regex("[A-Za-z0-9][A-Za-z0-9_.-]*")
    }
}

/**
 * Installs plugins and owns their lifecycle.
 *
 * Installation is intended to happen during application setup. A plugin id can only be installed
 * once; uninstalling it immediately unregisters its RPC methods and cancels its subscriptions.
 */
public class TriPluginManager internal constructor(
    private val runtime: TriRuntime,
) : AutoCloseable {
    private val installed = MutableStateFlow<Map<String, TriPluginContext>>(emptyMap())
    private var closed = false

    /** IDs of currently installed plugins. */
    public val installedPlugins: Set<String>
        get() = installed.value.keys

    public fun isInstalled(id: String): Boolean = installed.value.containsKey(id)

    /** Installs [plugin] and returns a handle that can uninstall it. */
    public fun install(plugin: TriPlugin): TriPluginHandle {
        check(!closed) { "TriRuntime is closed" }
        require(PLUGIN_ID_PATTERN.matches(plugin.id)) {
            "Plugin id '${plugin.id}' must match ${PLUGIN_ID_PATTERN.pattern}"
        }

        val context = TriPluginContext(plugin.id, runtime)
        while (true) {
            val current = installed.value
            if (current.containsKey(plugin.id)) {
                throw IllegalStateException("Plugin '${plugin.id}' is already installed")
            }
            if (installed.compareAndSet(current, current + (plugin.id to context))) {
                break
            }
        }

        try {
            plugin.install(context)
        } catch (throwable: Throwable) {
            uninstall(plugin.id)
            throw throwable
        }
        return TriPluginHandle(plugin.id, this)
    }

    internal fun uninstall(id: String) {
        val context = installed.value[id] ?: return
        installed.value = installed.value - id
        context.dispose()
    }

    override fun close() {
        if (closed) return
        closed = true
        val contexts = installed.value.values.toList()
        installed.value = emptyMap()
        contexts.forEach(TriPluginContext::dispose)
    }

    private companion object {
        private val PLUGIN_ID_PATTERN = Regex("[a-z0-9][a-z0-9-]*")
    }
}
