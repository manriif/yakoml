package yeek

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ParseYamlTest {

    @Test
    fun parsesNestedNodes() {
        val root = parseYaml(
            """
            |name: yeek
            |targets:
            |  - jvm
            |  - js
            |nested:
            |  enabled: true
            """.trimMargin()
        ).asMap()

        assertEquals("yeek", root.getString("name"))
        assertEquals(listOf("jvm", "js"), root.getList("targets").map { it.asScalar().asString() })
        assertTrue(root.getMap("nested").getBoolean("enabled"))
    }

    @Test
    fun locatesNodes() {
        val root = parseYaml("a:\n  b: [x, y]\n", source = "test.yaml").asMap()
        val item = root.getMap("a").getList("b")[1]

        assertEquals("test.yaml:2:10", item.location.toString())
        assertEquals("a.b[1]", item.path)
    }

    @Test
    fun readsEmptyDocumentsAsEmptyMaps() {
        listOf("", "# Only a comment", "~").forEach { text ->
            val root = parseYaml(text).asMap()
            assertTrue(root.isEmpty())
        }
    }

    @Test
    fun dropsNullValues() {
        val root = parseYaml("a:\nb: ~\nc: null\nd: 'null'\n").asMap()

        assertEquals(setOf("d"), root.keys)
        assertEquals("null", root.getString("d"))
    }

    @Test
    fun keepsKeyOrder() {
        val root = parseYaml("c: 1\na: 2\nb: 3\n").asMap()
        assertEquals(listOf("c", "a", "b"), root.keys.toList())
    }

    @Test
    fun reusesAliasedNodes() {
        val root = parseYaml("base: &base {x: 1}\nother: *base\n").asMap()
        assertEquals(1, root.getMap("other").getInt("x"))
    }

    @Test
    fun mergesKeysWithoutOverridingLocalOnes() {
        val root = parseYaml("base: &base {x: 1, y: 2}\nother:\n  x: 3\n  <<: *base\n").asMap()
        val other = root.getMap("other")

        assertEquals(3, other.getInt("x"))
        assertEquals(2, other.getInt("y"))
    }

    @Test
    fun rejectsNullListItems() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("list:\n  - a\n  -\n", source = "test.yaml")
        }

        assertEquals("test.yaml:3:4: list[1]: expected a value, found null", exception.message)
    }

    @Test
    fun rejectsDuplicateKeys() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a: 1\nb: 2\na: 3\n", source = "test.yaml")
        }

        assertEquals("test.yaml:3:1: duplicate key `a`", exception.message)
    }

    @Test
    fun rejectsDuplicateKeysWithNullValues() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a:\na: 1\n", source = "test.yaml")
        }

        assertEquals("test.yaml:2:1: duplicate key `a`", exception.message)
    }

    @Test
    fun rejectsNonScalarKeys() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("? [a, b]\n: c\n", source = "test.yaml")
        }

        assertEquals("test.yaml:1:3: keys must be scalars", exception.message)
    }

    @Test
    fun rejectsRecursiveAliases() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a: &a [*a]\n", source = "test.yaml")
        }

        assertEquals("test.yaml:1:4: a: recursive aliases are not supported", exception.message)
    }

    @Test
    fun rejectsSeveralDocuments() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a: 1\n---\nb: 2\n", source = "test.yaml")
        }

        assertEquals(
            "test.yaml:2:1: expected a single document in the stream, but found another document",
            exception.message
        )
    }

    @Test
    fun locatesSyntaxErrors() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a: [b\nc: d\n", source = "test.yaml")
        }

        assertEquals(
            "test.yaml:2:2: while parsing a flow sequence, expected ',' or ']', but got :",
            exception.message
        )
    }

    @Test
    fun locatesErrorsWithoutContext() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a:\n  <<: 1\n", source = "test.yaml")
        }

        assertEquals(
            "test.yaml:3:1: Expected mapping node or an anchor referencing mapping",
            exception.message
        )
    }

    @Test
    fun readsFilesWithTheirPathAsSource() {
        val file = File.createTempFile("config", ".yaml")
        file.deleteOnExit()
        file.writeText("a: 1\n")

        val root = file.readYaml().asMap()

        assertEquals("${file.path}:1:1", root.location.toString())
        assertEquals(1, root.getInt("a"))
    }
}
