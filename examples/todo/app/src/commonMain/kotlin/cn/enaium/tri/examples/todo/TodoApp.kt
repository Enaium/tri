package cn.enaium.tri.examples.todo

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.examples.todo.assets.Resources
import cn.enaium.tri.resource.TriResourceProvider
import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonNull

internal val todoResources: TriResourceProvider =
    TriResourceProvider.fromResources(Resources.paths, Resources::readBytes)

internal class TodoApiImpl(private val runtime: TriRuntime) : TodoApi {
    private val mutex = Mutex()
    private val todos = mutableListOf<Todo>()
    private var nextId = 1L

    override suspend fun list(): List<Todo> {
        val snapshot = mutex.withLock { todos.toList() }
        println("tri-todo: list -> ${snapshot.size} item(s)")
        return snapshot
    }

    override suspend fun add(title: String): Todo {
        require(title.isNotBlank()) { "Todo title must not be blank" }
        println("tri-todo: add(\"$title\")")
        val todo = mutex.withLock {
            val value = Todo(id = nextId++, title = title.trim(), done = false)
            todos += value
            value
        }
        runtime.events.emit("todos-changed", JsonNull)
        return todo
    }

    override suspend fun toggle(id: Long): Todo {
        println("tri-todo: toggle($id)")
        val updated = mutex.withLock {
            val index = todos.indexOfFirst { it.id == id }
            if (index < 0) throw TriRpcException("TODO_NOT_FOUND", "Todo $id does not exist")
            val value = todos[index].copy(done = !todos[index].done)
            todos[index] = value
            value
        }
        runtime.events.emit("todos-changed", JsonNull)
        return updated
    }

    override suspend fun remove(id: Long) {
        println("tri-todo: remove($id)")
        val removed = mutex.withLock {
            val index = todos.indexOfFirst { it.id == id }
            if (index < 0) return@withLock false
            todos.removeAt(index)
            true
        }
        if (!removed) throw TriRpcException("TODO_NOT_FOUND", "Todo $id does not exist")
        runtime.events.emit("todos-changed", JsonNull)
    }
}

/** Registers the todo API. Call before [TriRuntime.start] when possible. */
fun TriRuntime.installTodo() {
    println("tri-todo: registering generated APIs")
    registerGeneratedApis()
}

internal expect fun TriRuntime.registerGeneratedApis()

internal expect fun platformName(): String

internal expect fun processorCount(): Int
