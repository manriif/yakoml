package yeek

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YamlMapTest {

    private enum class Case { Pascal, Snake }

    private val root = parseYaml(
        """
        |name: yeek
        |enabled: true
        |count: 3
        |size: 4294967296
        |ratio: 0.5
        |case: snake
        |single: a
        |many: [a, b]
        |nested:
        |  key: value
        """.trimMargin(),
        source = "test.yaml"
    ).asMap()

    @Test
    fun readsRequiredValues() {
        assertEquals("yeek", root.getString("name"))
        assertTrue(root.getBoolean("enabled"))
        assertEquals(3, root.getInt("count"))
        assertEquals(4294967296L, root.getLong("size"))
        assertEquals(0.5, root.getDouble("ratio"))
        assertEquals(Case.Snake, root.getEnum<Case>("case") { it.name.lowercase() })
        assertEquals("value", root.getMap("nested").getString("key"))
        assertEquals(2, root.getList("many").size)
    }

    @Test
    fun readsOptionalValues() {
        assertEquals("yeek", root.getStringOrNull("name"))
        assertNull(root.getStringOrNull("missing"))
        assertNull(root.getBooleanOrNull("missing"))
        assertNull(root.getIntOrNull("missing"))
        assertNull(root.getLongOrNull("missing"))
        assertNull(root.getDoubleOrNull("missing"))
        assertNull(root.getEnumOrNull<Case>("missing"))
        assertNull(root.getListOrNull("missing"))
        assertNull(root.getMapOrNull("missing"))
        assertEquals(10, root.getIntOrNull("missing") ?: 10)
    }

    @Test
    fun missingKeysFailWithLocatedErrors() {
        val exception = assertFailsWith<YamlException> {
            root.getMap("nested").getString("missing")
        }

        assertEquals("test.yaml:10:3: nested: missing key `missing`", exception.message)
    }

    @Test
    fun missingMapsReadAsEmptyMaps() {
        val section = root.getMapOrEmpty("section")

        assertTrue(section.isEmpty())
        assertEquals("section", section.path)
        assertFalse(section.getBooleanOrNull("enabled") ?: false)

        val exception = assertFailsWith<YamlException> {
            section.getString("key")
        }

        assertEquals("test.yaml:1:1: section: missing key `key`", exception.message)
    }

    @Test
    fun readsScalarsFromOneOrMany() {
        assertEquals(listOf("a"), root.getScalars("single").map(YamlScalar::asString))
        assertEquals(listOf("a", "b"), root.getScalars("many").map(YamlScalar::asString))
        assertTrue(root.getScalars("missing").isEmpty())
    }

    @Test
    fun rejectsScalarsFromMaps() {
        val exception = assertFailsWith<YamlException> {
            root.getScalars("nested")
        }

        assertEquals(
            "test.yaml:10:3: nested: expected a scalar or a list, found a map",
            exception.message
        )
    }

    @Test
    fun rejectsNestedListsInScalars() {
        val root = parseYaml("many: [a, [b]]\n", source = "test.yaml").asMap()

        val exception = assertFailsWith<YamlException> {
            root.getScalars("many")
        }

        assertEquals("test.yaml:1:11: many[1]: expected a scalar, found a list", exception.message)
    }

    @Test
    fun acceptsKnownKeys() {
        root.getMap("nested").rejectUnknownKeys("key", "other")
        root.getMapOrEmpty("section").rejectUnknownKeys()
    }

    @Test
    fun rejectsUnknownKeysAtTheirLocation() {
        val exception = assertFailsWith<YamlException> {
            root.getMap("nested").rejectUnknownKeys("value", "other")
        }

        assertEquals(
            "test.yaml:10:3: nested: unknown key `key`, expected value or other",
            exception.message
        )
    }

    @Test
    fun rejectsUnknownKeysWithNullValues() {
        val root = parseYaml("name: yeek\nnmae:\n", source = "test.yaml").asMap()

        val exception = assertFailsWith<YamlException> {
            root.rejectUnknownKeys("name")
        }

        assertEquals("test.yaml:2:1: unknown key `nmae`, expected name", exception.message)
    }

    @Test
    fun rejectsAnyKeyWhenNoneIsKnown() {
        val exception = assertFailsWith<YamlException> {
            root.getMap("nested").rejectUnknownKeys()
        }

        assertEquals("test.yaml:10:3: nested: unknown key `key`", exception.message)
    }
}
