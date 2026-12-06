package yakoml.serialization

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.serializer
import yakoml.YamlNode

/**
 * Decodes this node into [T], a class marked `@Serializable`, with the rules of Yakoml.
 *
 * The module that declares [T] needs the compiler plugin of kotlinx.serialization, which generates
 * its serializer.
 *
 * ```
 * @Serializable
 * data class Server(val host: String = "localhost", val port: Int = 8080)
 *
 * val server = File("server.yaml").readYaml().decode<Server>()
 * ```
 *
 * Decoding follows these rules:
 * - A key that names no property fails.
 * - A missing key fails, unless its property has a default value or is nullable. A nullable
 *   property without a default value reads as `null`.
 * - A null value reads as a missing key.
 * - A list also reads a single value, as a list of one.
 * - A scalar fills a class through its property marked [ShortForm].
 * - A sealed class reads its subclass from the `type` key, which holds the `@SerialName` of the
 *   subclass. Without one, it must hold the full name of the class, like `com.example.Step.Run`.
 * - A property of type `YamlNode`, `YamlMap`, `YamlList` or `YamlScalar` marked `@Contextual`
 *   reads the node as written.
 *
 * Every error is a [yakoml.YamlException], located at the node or the key at fault. So is an
 * [IllegalArgumentException] thrown while building a value, like by `require` in an `init`
 * block: it points to the node of that value.
 *
 * @throws yakoml.YamlException if this node does not fit [T].
 */
public inline fun <reified T> YamlNode.decode(): T = decode(serializer())

/**
 * Decodes this node with [deserializer], with the rules of the other [decode].
 *
 * It takes a serializer of your own, or one found when the type is only known at run time.
 *
 * @throws yakoml.YamlException if this node does not fit the class of [deserializer].
 */
public fun <T> YamlNode.decode(deserializer: DeserializationStrategy<T>): T =
    NodeDecoder(this).decodeSerializableValue(deserializer)
