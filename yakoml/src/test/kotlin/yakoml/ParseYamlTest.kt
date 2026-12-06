package yakoml

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ParseYamlTest {

    private fun YamlLocation.range(): List<Int> = listOf(line, column, endLine, endColumn)

    @Test
    fun parsesNestedNodes() {
        val root = parseYaml(
            """
            |name: yakoml
            |targets:
            |  - jvm
            |  - js
            |nested:
            |  enabled: true
            """.trimMargin()
        ).asMap()

        assertEquals("yakoml", root.getString("name"))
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
    fun quotesUnusualKeysInPaths() {
        val root = parseYaml(
            """
            |types:
            |  kotlin.String: a
            |  plain_key-1: b
            |rel(ref): [c]
            """.trimMargin()
        ).asMap()

        val types = root.getMap("types")

        assertEquals("types[\"kotlin.String\"]", types.getValue("kotlin.String").path)
        assertEquals("types.plain_key-1", types.getValue("plain_key-1").path)
        assertEquals("[\"rel(ref)\"][0]", root.getList("rel(ref)")[0].path)
    }

    @Test
    fun locatesTheEndOfNodes() {
        val root = parseYaml("a:\n  b: [x, yz]\nc: 1\n").asMap()
        val item = root.getMap("a").getList("b")[1].location
        val map = root.getValue("a").location

        assertEquals(listOf(2, 10, 2, 12), item.range())
        assertEquals(listOf(2, 3, 3, 1), map.range())
    }

    @Test
    fun readsEmptyDocumentsAsEmptyMaps() {
        listOf("", "# Only a comment", "~").forEach { text ->
            val root = parseYaml(text).asMap()
            assertTrue(root.isEmpty())
        }
    }

    @Test
    fun keepsNullValues() {
        val root = parseYaml("a:\nb: ~\nc: null\nd: 'null'\n").asMap()

        assertEquals(listOf("a", "b", "c", "d"), root.keys.toList())
        assertTrue(root.values.take(3).all { it is YamlNull })
        assertIs<YamlString>(root.getValue("d"))
    }

    @Test
    fun keepsNullListItems() {
        val list = parseYaml("list:\n  - a\n  -\n", source = "test.yaml").asMap().getList("list")
        val item = assertIs<YamlNull>(list[1])

        assertEquals("test.yaml:3:4", item.location.toString())
        assertEquals("list[1]", item.path)
    }

    @Test
    fun readsScalarKindsWithTheCoreSchema() {
        val root = parseYaml(
            $$"""
            |text: abc
            |quoted: "8080"
            |block: |
            |  8080
            |boolean: True
            |integer: 0x1F
            |float: 1e3
            |infinity: -.inf
            |tagged: !!int "12"
            |forced: !!str 12
            |placeholder: ${NAME}
            |symbol: <<
            """.trimMargin()
        ).asMap()

        val kinds = root.values.map { it::class.simpleName }

        val expected = listOf(
            "YamlString",
            "YamlString",
            "YamlString",
            "YamlBoolean",
            "YamlInteger",
            "YamlFloat",
            "YamlFloat",
            "YamlInteger",
            "YamlString",
            "YamlString",
            "YamlString"
        )

        assertEquals(expected, kinds)
    }

    @Test
    fun rejectsTagsOutsideTheCoreSchema() {
        listOf(
            "a: !include other.yaml" to "test.yaml:1:4: a: unsupported tag `!include`",
            "a: !!binary aGk=" to "test.yaml:1:4: a: unsupported tag `!!binary`",
            "a: !!set {x: ~}" to "test.yaml:1:4: a: unsupported tag `!!set`",
            "a: !list [x]" to "test.yaml:1:4: a: unsupported tag `!list`",
            "a: !ENV_VARIABLE x" to "test.yaml:1:4: a: unsupported tag `!ENV_VARIABLE`"
        ).forEach { (text, message) ->
            val exception = assertFailsWith<YamlException> {
                parseYaml(text, source = "test.yaml")
            }

            assertEquals(message, exception.message)
        }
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
    fun locatesAliasedNodesAtTheirAnchor() {
        val root = parseYaml("base: &base {x: http}\nother: *base\n", source = "test.yaml").asMap()

        val exception = assertFailsWith<YamlException> {
            root.getMap("other").getInt("x")
        }

        assertEquals("test.yaml:1:17: other.x: expected an Int, found `http`", exception.message)
    }

    @Test
    fun mergesKeysWithoutOverridingLocalOnes() {
        val root = parseYaml("base: &base {x: 1, y: 2}\nother:\n  x: 3\n  <<: *base\n").asMap()
        val other = root.getMap("other")

        assertEquals(3, other.getInt("x"))
        assertEquals(2, other.getInt("y"))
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
    fun readsNullKeysAsStrings() {
        val root = parseYaml("~: a\nnull: b\n").asMap()

        assertEquals(listOf("~", "null"), root.keys.toList())
        assertTrue(root.keyNodes.values.all { it is YamlString })
    }

    @Test
    fun keepsTheNodesOfKeys() {
        val root = parseYaml("name: a\n8080: b\n", source = "test.yaml").asMap()
        val port = assertIs<YamlInteger>(root.keyNodes.getValue("8080"))

        assertEquals(8080, port.asInt())
        assertEquals("test.yaml:2:1", port.location.toString())
        assertEquals("8080", port.path)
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
    fun locatesRejectedCharacters() {
        val exception = assertFailsWith<YamlException> {
            parseYaml("a: 1\nb: x\u0001\n", source = "test.yaml")
        }

        assertEquals("test.yaml:2:5", exception.location.toString())
        assertEquals("", exception.path)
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

    @Test
    fun readsMissingFilesAsEmptyMaps() {
        val file = File.createTempFile("config", ".yaml")
        assertTrue(file.delete())

        val root = file.readYamlOrEmpty().asMap()

        assertTrue(root.isEmpty())
        assertEquals("${file.path}:1:1", root.location.toString())
    }
}
