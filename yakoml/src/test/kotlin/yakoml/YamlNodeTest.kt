package yakoml

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class YamlNodeTest {

    private val root = parseYaml(
        "scalar: x\nlist: [x]\nmap: {x: y}\nnull: ~\n",
        source = "test.yaml"
    ).asMap()

    @Test
    fun castsReturnTheNode() {
        assertEquals("x", root.getValue("scalar").asScalar().asString())
        assertEquals(1, root.getValue("list").asList().size)
        assertEquals(setOf("x"), root.getValue("map").asMap().keys)
    }

    @Test
    fun castsFailWithLocatedErrors() {
        val exception = assertFailsWith<YamlException> {
            root.getValue("list").asScalar()
        }

        assertEquals("test.yaml:2:7: list: expected a scalar, found a list", exception.message)
    }

    @Test
    fun foldDispatchesOnShape() {
        val shapes = root.values.map { node ->
            node.fold(
                onScalar = { "scalar" },
                onList = { "list" },
                onMap = { "map" },
                onNull = { "null" }
            )
        }

        assertEquals(listOf("scalar", "list", "map", "null"), shapes)
    }

    @Test
    fun foldFailsWhenTheShapeHasNoCallback() {
        val exception = assertFailsWith<YamlException> {
            root.getValue("list").fold(onScalar = { 1 }, onMap = { 2 })
        }

        assertEquals(
            "test.yaml:2:7: list: expected a scalar or a map, found a list",
            exception.message
        )
    }

    @Test
    fun foldFailsOnNullWithoutItsCallback() {
        val exception = assertFailsWith<YamlException> {
            root.getValue("null").fold(onScalar = { 1 })
        }

        assertEquals("test.yaml:4:7: null: expected a scalar, found null", exception.message)
    }

    @Test
    fun foldAcceptsNullResults() {
        assertNull(root.getValue("scalar").fold<String?>(onScalar = { null }))
    }

    @Test
    fun foldRequiresACallback() {
        val exception = assertFailsWith<IllegalArgumentException> {
            root.getValue("scalar").fold<Unit>()
        }

        assertFalse(exception is YamlException)
    }

    @Test
    fun customErrorsAreLocated() {
        val exception = YamlException(root.getScalar("scalar"), "unsupported value")

        assertEquals("test.yaml:1:9: scalar: unsupported value", exception.message)
        assertEquals("test.yaml:1:9", exception.location.toString())
        assertEquals("scalar", exception.path)
        assertEquals("unsupported value", exception.reason)
    }

    @Test
    fun customErrorsCanPointToKeys() {
        val root = parseYaml("a:\n  x: 1\n  b:\n    c: 1\n", source = "test.yaml").asMap()
        val map = root.getMap("a")

        val present = YamlException(map, "b", "remove it")
        assertEquals("test.yaml:3:3: a.b: remove it", present.message)

        val absent = YamlException(map, "d", "add it")
        assertEquals("test.yaml:2:3: a.d: add it", absent.message)
    }

    @Test
    fun nodesCompareByContent() {
        val other = parseYaml("map: {x: y}\nlist: [x]\nscalar: x\nnull:\n").asMap()

        assertEquals(root, other)
        assertEquals(root.hashCode(), other.hashCode())
    }

    @Test
    fun scalarsOfAnotherKindDiffer() {
        val root = parseYaml("text: '1'\nnumber: 1\n").asMap()
        assertNotEquals(root.getValue("text"), root.getValue("number"))
    }
}
