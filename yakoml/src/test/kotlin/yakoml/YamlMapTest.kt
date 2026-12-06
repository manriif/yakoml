package yakoml

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YamlMapTest {

    private enum class Case { Pascal, Snake }

    private class Server(val host: String, val port: Int)

    private val root = parseYaml(
        """
        |name: yakoml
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
        assertEquals("yakoml", root.getString("name"))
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
        assertEquals("yakoml", root.getStringOrNull("name"))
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
    fun readsNullValuesAsMissing() {
        val root = parseYaml("a:\nb: ~\n", source = "test.yaml").asMap()

        assertNull(root.getStringOrNull("a"))
        assertNull(root.getListOrNull("a"))
        assertNull(root.getMapOrNull("b"))
        assertTrue(root.getScalars("b").isEmpty())
    }

    @Test
    fun requiredGettersFailOnNullValues() {
        val root = parseYaml("server:\n  port:\n", source = "test.yaml").asMap()

        val exception = assertFailsWith<YamlException> {
            root.getMap("server").getInt("port")
        }

        assertEquals("test.yaml:2:8: server.port: expected a scalar, found null", exception.message)
    }

    @Test
    fun locatesEmptySectionsAtTheirNull() {
        val section = parseYaml("section:\n", source = "test.yaml").asMap().getMapOrEmpty("section")

        val exception = assertFailsWith<YamlException> {
            section.getString("key")
        }

        assertEquals("test.yaml:1:9: section: missing key `key`", exception.message)
    }

    @Test
    fun readsScalarsFromOneOrMany() {
        assertEquals(listOf("a"), root.getScalars("single").map(YamlScalar::asString))
        assertEquals(listOf("a", "b"), root.getScalars("many").map(YamlScalar::asString))
        assertTrue(root.getScalars("missing").isEmpty())
    }

    @Test
    fun readsStringsFromOneOrMany() {
        assertEquals(listOf("a"), root.getStrings("single"))
        assertEquals(listOf("a", "b"), root.getStrings("many"))
        assertTrue(root.getStrings("missing").isEmpty())
    }

    @Test
    fun readsEnumsFromOneOrMany() {
        val root = parseYaml("one: snake\nmany: [pascal, snake]\n").asMap()

        assertEquals(listOf(Case.Snake), root.getEnums<Case>("one") { it.name.lowercase() })
        assertEquals(Case.entries, root.getEnums<Case>("many") { it.name.lowercase() })
        assertTrue(root.getEnums<Case>("missing").isEmpty())
    }

    @Test
    fun readsMapsFromOneOrMany() {
        val text = "one: {a: 1}\nmany: [{a: 2}, {a: 3}]\nscalar: x\n"
        val root = parseYaml(text, source = "test.yaml").asMap()

        assertEquals(listOf(1), root.getMaps("one").map { it.getInt("a") })
        assertEquals(listOf(2, 3), root.getMaps("many").map { it.getInt("a") })
        assertTrue(root.getMaps("missing").isEmpty())

        val exception = assertFailsWith<YamlException> {
            root.getMaps("scalar")
        }

        assertEquals(
            "test.yaml:3:9: scalar: expected a list or a map, found a scalar",
            exception.message
        )
    }

    @Test
    fun readsStringMaps() {
        val text = "names: {public: main, count: 2}\nlists: {a: [x]}\n"
        val root = parseYaml(text, source = "test.yaml").asMap()

        assertEquals(mapOf("public" to "main", "count" to "2"), root.getStringMap("names"))
        assertTrue(root.getStringMap("missing").isEmpty())

        val exception = assertFailsWith<YamlException> {
            root.getStringMap("lists")
        }

        assertEquals("test.yaml:2:12: lists.a: expected a scalar, found a list", exception.message)
    }

    @Test
    fun readsSingleEntries() {
        val text = "one: {users: [id]}\ntwo: {a: 1, b: 2}\n"
        val root = parseYaml(text, source = "test.yaml").asMap()
        val (key, node) = root.getMap("one").singleEntry()

        assertEquals("users", key)
        assertEquals("one.users", node.path)

        val exception = assertFailsWith<YamlException> {
            root.getMap("two").singleEntry()
        }

        assertEquals("test.yaml:2:6: two: expected one entry, found 2", exception.message)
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
        val root = parseYaml("name: yakoml\nnmae:\n", source = "test.yaml").asMap()

        val exception = assertFailsWith<YamlException> {
            root.rejectUnknownKeys("name")
        }

        assertEquals("test.yaml:2:1: unknown key `nmae`, expected name", exception.message)
    }

    @Test
    fun rejectsUnknownKeysByProperty() {
        val text = "valid: {host: a, port: 1}\ntypo: {host: a, prot: 1}\n"
        val root = parseYaml(text, source = "test.yaml").asMap()
        root.getMap("valid").rejectUnknownKeys(Server::host, Server::port)

        val exception = assertFailsWith<YamlException> {
            root.getMap("typo").rejectUnknownKeys(Server::host, Server::port)
        }

        assertEquals(
            "test.yaml:2:17: typo: unknown key `prot`, expected host or port",
            exception.message
        )
    }

    @Test
    fun rejectsAnyKeyWhenNoneIsKnown() {
        val exception = assertFailsWith<YamlException> {
            root.getMap("nested").rejectUnknownKeys()
        }

        assertEquals("test.yaml:10:3: nested: unknown key `key`", exception.message)
    }
}
