package yakoml.serialization

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import yakoml.YamlException
import yakoml.YamlMap
import yakoml.YamlNode
import yakoml.YamlNull
import yakoml.parseYaml
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DecodeTest {

    @Serializable
    enum class Mode {

        @SerialName("debug")
        Debug,

        @SerialName("release")
        Release
    }

    @Serializable
    data class Server(val host: String = "localhost", val port: Int = 8080)

    @Serializable
    data class Config(
        val name: String,
        val mode: Mode = Mode.Debug,
        val targets: List<String> = emptyList(),
        val server: Server = Server(),
        val comment: String?
    )

    @Serializable
    data class Pair(val first: String, val second: String)

    @Serializable
    data class Dependency(@ShortForm val version: String, val strict: Boolean = false)

    @Serializable
    data class Source(@ShortForm val path: String = "", @ShortForm val url: String = "")

    @Serializable
    sealed interface Body

    @Serializable
    @SerialName("text")
    data class TextBody(val content: String) : Body

    @Serializable
    @SerialName("json")
    data class JsonBody(@Contextual val content: YamlNode) : Body

    @Serializable
    data class Request(@Contextual val body: YamlNode? = null)

    @Serializable
    data class Function(@SerialName("verify_jwt") val verifyJwt: Boolean = true)

    @Serializable
    data class Port(val value: Int) {

        init {
            require(value >= 1024) { "must be 1024 or more" }
        }
    }

    @Serializable
    data class Listener(val port: Port)

    @Serializable
    @JvmInline
    value class Version(val text: String)

    @Serializable
    data class Library(val version: Version, val downloads: Short = 0)

    private inline fun <reified T> decode(text: String): T {
        return parseYaml(text, source = "test.yaml").decode()
    }

    private inline fun <reified T> failure(text: String): String? {
        return assertFailsWith<YamlException> { decode<T>(text) }.message
    }

    @Test
    fun decodesClasses() {
        val config = decode<Config>(
            """
            |name: demo
            |mode: release
            |targets: [jvm, js]
            |server:
            |  port: 9090
            """.trimMargin()
        )

        val expected = Config(
            name = "demo",
            mode = Mode.Release,
            targets = listOf("jvm", "js"),
            server = Server(port = 9090),
            comment = null
        )

        assertEquals(expected, config)
    }

    @Test
    fun appliesDefaultValues() {
        assertEquals(Config(name = "demo", comment = null), decode<Config>("name: demo\n"))
        assertEquals(Server(), decode<Server>(""))
    }

    @Test
    fun rejectsUnknownKeys() {
        assertEquals(
            "test.yaml:2:1: unknown key `mdoe`, expected name, mode, targets, server or comment",
            failure<Config>("name: demo\nmdoe: release\n")
        )
    }

    @Test
    fun rejectsMissingKeys() {
        assertEquals("test.yaml:1:1: missing key `name`", failure<Config>("mode: release\n"))
        assertEquals("test.yaml:1:1: missing keys `first` and `second`", failure<Pair>(""))
    }

    @Test
    fun readsNullValuesAsMissing() {
        val config = decode<Config>("name: demo\nmode: ~\nserver:\ncomment:\n")
        assertEquals(Config(name = "demo", comment = null), config)
    }

    @Test
    fun failsOnNullValuesOfRequiredProperties() {
        assertEquals(
            "test.yaml:1:6: name: expected a scalar, found null",
            failure<Config>("name:\n")
        )
    }

    @Test
    fun readsSingleValuesAsLists() {
        assertEquals(listOf("jvm"), decode<Config>("name: demo\ntargets: jvm\n").targets)
        assertEquals(listOf("a", null), decode<List<String?>>("[a, ~]"))

        assertEquals(
            "test.yaml:1:5: [1]: expected a scalar, found null",
            failure<List<String>>("[a, ~]")
        )
    }

    @Test
    fun locatesWrongValues() {
        assertEquals(
            "test.yaml:2:16: server.port: expected an Int, found `http`",
            failure<Config>("name: demo\nserver: {port: http}\n")
        )

        assertEquals(
            "test.yaml:2:7: mode: expected debug or release, found `test`",
            failure<Config>("name: demo\nmode: test\n")
        )

        assertEquals(
            "test.yaml:1:12: downloads: expected a Short, found `70000`",
            failure<Library>("downloads: 70000\nversion: 1\n")
        )
    }

    @Test
    fun readsKeysByTheirSerialName() {
        assertEquals(Function(verifyJwt = false), decode<Function>("verify_jwt: false\n"))

        assertEquals(
            "test.yaml:1:1: unknown key `verifyJwt`, expected verify_jwt",
            failure<Function>("verifyJwt: false\n")
        )
    }

    @Test
    fun readsShortForms() {
        val text = "a: 1.0.0\nb: {version: 2.0.0, strict: true}"
        val dependencies = decode<Map<String, Dependency>>(text)

        val expected = mapOf(
            "a" to Dependency("1.0.0"),
            "b" to Dependency("2.0.0", strict = true)
        )

        assertEquals(expected, dependencies)

        assertEquals(
            "test.yaml:1:4: a: expected a scalar or a map, found a list",
            failure<Map<String, Dependency>>("a: [1.0.0]")
        )
    }

    @Test
    fun failsOnTwoShortForms() {
        val exception = assertFailsWith<IllegalStateException> { decode<Source>("build/libs") }

        assertEquals(
            "yakoml.serialization.DecodeTest.Source marks more than one property with @ShortForm",
            exception.message
        )
    }

    @Test
    fun readsMapKeysAsTheirType() {
        val counts = decode<Map<Mode, Int>>("debug: 1\nrelease: 2\n")
        assertEquals(mapOf(Mode.Debug to 1, Mode.Release to 2), counts)

        assertEquals(
            "test.yaml:2:1: x: expected an Int, found `x`",
            failure<Map<Int, String>>("1: a\nx: b\n")
        )
    }

    @Test
    fun readsSealedClassesByType() {
        val text = "- {type: text, content: hi}\n- {type: json, content: {a: 1}}\n"
        val bodies = decode<List<Body>>(text)

        assertEquals(TextBody("hi"), bodies[0])
        assertEquals(1, assertIs<JsonBody>(bodies[1]).content.asMap().getInt("a"))
    }

    @Test
    fun rejectsUnknownTypes() {
        assertEquals(
            "test.yaml:1:7: type: expected json or text, found `xml`",
            failure<Body>("type: xml\ncontent: x\n")
        )

        assertEquals("test.yaml:1:1: missing key `type`", failure<Body>("content: x\n"))
    }

    @Test
    fun readsNodesAsWritten() {
        val body = assertIs<YamlMap>(decode<Request>("body: {deleted_at: null, ids: [1, 2]}").body)

        assertIs<YamlNull>(body.getValue("deleted_at"))
        assertEquals("body.ids", body.getValue("ids").path)
    }

    @Test
    fun locatesValidationErrors() {
        assertEquals(
            "test.yaml:1:7: port: must be 1024 or more",
            failure<Listener>("port: {value: 80}")
        )
    }

    @Test
    fun readsValueClasses() {
        assertEquals(Version("1.0"), decode<Library>("version: 1.0\n").version)
    }
}
