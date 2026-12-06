package cn.enaium.tri.examples.basic

import cn.enaium.tri.annotations.TriApi
import kotlin.jvm.JvmInline
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@TriApi
interface AppApi {
    suspend fun hello(name: String): Greeting

    suspend fun stats(): SystemStats

    suspend fun user(): User

    suspend fun users(): List<User>

    suspend fun userPage(): Page<User>

    suspend fun userEnvelope(): Envelope<List<User>>

    suspend fun usersById(): Map<String, User?>

    suspend fun settings(): Profile.Settings

    suspend fun event(): AppEvent

    suspend fun pair(): Pair<String, User>

    suspend fun json(): JsonElement

    suspend fun userId(): UserId

    suspend fun record(): NamedRecord

    suspend fun aliasedPage(): UserPage

    suspend fun genericPage(): GenericPage<User>

    suspend fun maybeName(): String?

    suspend fun genericRecord(): StringRecord

    suspend fun deep(): DeepTypes

    suspend fun tree(): TreeNode

    suspend fun outcome(): Outcome<User>

    suspend fun fail()
}

@Serializable
data class Greeting(
    val message: String,
    val platform: String,
)

@Serializable
data class SystemStats(
    val platform: String,
    val processors: Int,
)

@Serializable
data class User(
    val id: UserId,
    val name: String,
    val address: Address?,
    val roles: List<Role>,
    val metadata: Map<String, List<Int>>,
)

@Serializable
data class Address(
    val street: String,
    val city: String,
    val zip: String?,
)

@Serializable
@JvmInline
value class UserId(val value: String)

@Serializable
enum class Role {
    ADMIN,
    USER,

    @SerialName("guest")
    GUEST,
}

@Serializable
data class Page<T>(
    val items: List<T>,
    val next: String?,
)

@Serializable
data class Envelope<T>(
    val data: T,
    val meta: Map<String, String?>,
)

class Profile(val user: User) {
    @Serializable
    data class Settings(
        val theme: String,
        val compact: Boolean,
    )
}

@Serializable
sealed interface AppEvent {
    @Serializable
    @SerialName("tick")
    data class Tick(val count: Int) : AppEvent

    @Serializable
    @SerialName("alert")
    data class Alert(
        val message: String,
        val severity: Severity,
    ) : AppEvent
}

@Serializable
enum class Severity {
    LOW,
    HIGH,
}

@Serializable
open class BaseRecord(val id: String)

@Serializable
class NamedRecord(val name: String) : BaseRecord("record-1")

@Serializable
open class GenericBase<T>(val value: T)

@Serializable
class StringRecord(val name: String) : GenericBase<String>("base")

@Serializable
data class DeepTypes(
    val nested: Map<String, List<User?>>,
    val events: List<AppEvent>,
    val tags: Set<String>,
)

typealias UserPage = Page<User>

typealias GenericPage<T> = Page<List<T>>

@Serializable
sealed class Outcome<out T>(val requestId: String) {
    @Serializable
    @SerialName("ok")
    data class Ok<U>(val value: U) : Outcome<U>("ok")

    @Serializable
    @SerialName("failure")
    data class Failure(val message: String) : Outcome<Nothing>("failure")
}

@Serializable
data class TreeNode(
    val name: String,
    val children: List<TreeNode> = emptyList(),
    val parent: TreeNode? = null,
)
