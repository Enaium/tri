package cn.enaium.tri.examples.todo

import cn.enaium.tri.annotations.TriApi
import kotlinx.serialization.Serializable

@TriApi
interface TodoApi {
    suspend fun list(): List<Todo>

    suspend fun add(title: String): Todo

    suspend fun toggle(id: Long): Todo

    suspend fun remove(id: Long)
}

@Serializable
data class Todo(
    val id: Long,
    val title: String,
    val done: Boolean,
)
