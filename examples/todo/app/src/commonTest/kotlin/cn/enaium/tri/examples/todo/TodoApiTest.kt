package cn.enaium.tri.examples.todo

import cn.enaium.tri.TriRuntime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import cn.enaium.tri.rpc.TriRpcException

class TodoApiTest {
    @Test
    fun crudFlow() = runTest {
        val runtime = TriRuntime()
        try {
            val api = TodoApiImpl(runtime)

            assertTrue(api.list().isEmpty())

            val first = api.add("Write tests")
            val second = api.add("Ship example")
            assertEquals(listOf(first, second), api.list())

            val toggled = api.toggle(first.id)
            assertTrue(toggled.done)
            assertFalse(api.toggle(first.id).done)

            api.remove(second.id)
            assertEquals(listOf(first), api.list())

            assertFailsWith<TriRpcException> { api.toggle(999) }
            assertFailsWith<TriRpcException> { api.remove(999) }
        } finally {
            runtime.close()
        }
    }
}
