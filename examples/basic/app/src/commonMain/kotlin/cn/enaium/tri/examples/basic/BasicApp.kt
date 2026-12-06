package cn.enaium.tri.examples.basic

import cn.enaium.tri.TriRuntime
import cn.enaium.tri.examples.basic.assets.Resources
import cn.enaium.tri.resource.TriResourceProvider
import cn.enaium.tri.rpc.TriRpcException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

internal val basicResources: TriResourceProvider =
    TriResourceProvider.fromResources(Resources.paths, Resources::readBytes)

internal class BasicAppApi : AppApi {
    private val sampleUser = User(
        id = UserId("user-1"),
        name = "Ada",
        address = Address("1 Analytical Engine Way", "London", null),
        roles = listOf(Role.ADMIN, Role.USER),
        metadata = mapOf("logins" to listOf(1, 2, 3)),
    )

    override suspend fun hello(name: String): Greeting {
        println("tri-basic: RPC hello($name)")
        return Greeting(
            message = "Hello, $name!",
            platform = platformName(),
        )
    }

    override suspend fun stats(): SystemStats {
        println("tri-basic: RPC stats()")
        return SystemStats(
            platform = platformName(),
            processors = processorCount(),
        )
    }

    override suspend fun user(): User = sampleUser

    override suspend fun users(): List<User> = listOf(sampleUser)

    override suspend fun userPage(): Page<User> = Page(listOf(sampleUser), null)

    override suspend fun userEnvelope(): Envelope<List<User>> =
        Envelope(listOf(sampleUser), mapOf("source" to null))

    override suspend fun usersById(): Map<String, User?> =
        mapOf("user-1" to sampleUser, "missing" to null)

    override suspend fun settings(): Profile.Settings = Profile.Settings("dark", true)

    override suspend fun event(): AppEvent = AppEvent.Tick(7)

    override suspend fun pair(): Pair<String, User> = "owner" to sampleUser

    override suspend fun json(): JsonElement = JsonObject(
        mapOf("ok" to JsonPrimitive(true), "items" to JsonPrimitive(3)),
    )

    override suspend fun userId(): UserId = UserId("user-1")

    override suspend fun record(): NamedRecord = NamedRecord("example")

    override suspend fun aliasedPage(): UserPage = Page(listOf(sampleUser), "next")

    override suspend fun maybeName(): String? = null

    override suspend fun genericPage(): GenericPage<User> =
        Page(listOf(listOf(sampleUser)), null)

    override suspend fun genericRecord(): StringRecord = StringRecord("example")

    override suspend fun deep(): DeepTypes = DeepTypes(
        nested = mapOf("users" to listOf(sampleUser, null)),
        events = listOf(AppEvent.Tick(1), AppEvent.Alert("test", Severity.LOW)),
        tags = setOf("a", "b"),
    )

    override suspend fun outcome(): Outcome<User> = Outcome.Ok(sampleUser)

    override suspend fun tree(): TreeNode = TreeNode(
        name = "root",
        children = listOf(TreeNode("leaf")),
    )

    override suspend fun fail() {
        throw TriRpcException(
            code = "DEMO_FAILURE",
            message = "This error was thrown by Kotlin",
        )
    }
}

/**
 * Registers the API and starts a one-second ticker pushed to the frontend.
 *
 * Call this before [TriRuntime.start] when possible; early events are buffered until the JS
 * bootstrap completes its handshake.
 */
fun TriRuntime.installBasic() {
    println("tri-basic: registering generated APIs")
    registerGeneratedApis()

    events.on("from-vue") { payload ->
        val message = (payload as? JsonObject)?.get("message")?.jsonPrimitive?.content
            ?: payload.toString()
        println("tri-basic: event from Vue: $message")
        events.emit("vue-ack", JsonPrimitive("Kotlin received: $message"))
    }

    launch {
        var tick = 0
        while (true) {
            delay(1_000)
            events.emit("tick", JsonPrimitive(++tick))
        }
    }
}

internal expect fun TriRuntime.registerGeneratedApis()

internal expect fun platformName(): String

internal expect fun processorCount(): Int
