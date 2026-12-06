package yakoml

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YamlScalarTest {

    private enum class Case { Pascal, Snake }

    private fun scalar(text: String): YamlScalar {
        return parseYaml("value: $text", source = "test.yaml").asMap().getScalar("value")
    }

    private fun assertInvalid(expected: String, text: String, convert: YamlScalar.() -> Any) {
        val exception = assertFailsWith<YamlException> {
            scalar(text).convert()
        }

        assertEquals("test.yaml:1:8: value: expected $expected, found `$text`", exception.message)
    }

    @Test
    fun readsStrings() {
        assertEquals("text", scalar("text").asString())
        assertEquals("42", scalar("42").asString())
        assertEquals("quoted text", scalar("\"quoted text\"").asString())
    }

    @Test
    fun readsBooleans() {
        listOf("true", "True", "TRUE").forEach { assertTrue(scalar(it).asBoolean()) }
        listOf("false", "False", "FALSE").forEach { assertFalse(scalar(it).asBoolean()) }
    }

    @Test
    fun rejectsInvalidBooleans() {
        listOf("yes", "on", "1", "abc").forEach { text ->
            assertInvalid("a Boolean", text, YamlScalar::asBoolean)
        }
    }

    @Test
    fun readsIntegers() {
        assertEquals(42, scalar("42").asInt())
        assertEquals(42, scalar("+42").asInt())
        assertEquals(-42, scalar("-42").asInt())
        assertEquals(42, scalar("0x2A").asInt())
        assertEquals(42, scalar("0o52").asInt())
        assertEquals(4294967296L, scalar("4294967296").asLong())
    }

    @Test
    fun rejectsInvalidIntegers() {
        listOf("4294967296", "1.5", "0x-5", "1_000", "abc").forEach { text ->
            assertInvalid("an Int", text, YamlScalar::asInt)
        }

        assertInvalid("a Long", "9223372036854775808", YamlScalar::asLong)
    }

    @Test
    fun readsDoubles() {
        assertEquals(1.5, scalar("1.5").asDouble())
        assertEquals(-2.0, scalar("-2").asDouble())
        assertEquals(0.5, scalar(".5").asDouble())
        assertEquals(1.0, scalar("1.").asDouble())
        assertEquals(1000.0, scalar("1e3").asDouble())
        assertEquals(Double.POSITIVE_INFINITY, scalar(".inf").asDouble())
        assertEquals(Double.POSITIVE_INFINITY, scalar("+.INF").asDouble())
        assertEquals(Double.NEGATIVE_INFINITY, scalar("-.Inf").asDouble())
        assertTrue(scalar(".nan").asDouble().isNaN())
    }

    @Test
    fun rejectsInvalidDoubles() {
        listOf("1.5f", "0x1p3", "Infinity", "abc").forEach { text ->
            assertInvalid("a Double", text, YamlScalar::asDouble)
        }
    }

    @Test
    fun readsEnums() {
        assertEquals(Case.Snake, scalar("Snake").asEnum<Case>())
        assertEquals(Case.Snake, scalar("snake").asEnum<Case> { it.name.lowercase() })
    }

    @Test
    fun rejectsUnknownEnums() {
        assertInvalid("pascal or snake", "camel") {
            asEnum<Case> { it.name.lowercase() }
        }
    }
}
