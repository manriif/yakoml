package yeek

private const val SCALAR = "a scalar"
private const val LIST = "a list"
private const val MAP = "a map"

/**
 * A node of a parsed YAML document: a [YamlScalar], a [YamlList] or a [YamlMap].
 *
 * Every node knows where it comes from, so the errors it raises point to the right place.
 *
 * @property location Where the node starts in the source.
 * @property path Where the node sits in the document, like `server.ports[1]`. Empty for the root.
 */
public sealed class YamlNode(
    public val location: YamlLocation,
    public val path: String
) {

    private val shape: String
        get() = when (this) {
            is YamlScalar -> SCALAR
            is YamlList -> LIST
            is YamlMap -> MAP
        }

    /**
     * Returns this node as a [YamlScalar].
     *
     * @throws YamlException if this node is not a scalar.
     */
    public fun asScalar(): YamlScalar = when (this) {
        is YamlScalar -> this
        else -> throw unexpectedShape(listOf(SCALAR))
    }

    /**
     * Returns this node as a [YamlList].
     *
     * @throws YamlException if this node is not a list.
     */
    public fun asList(): YamlList = when (this) {
        is YamlList -> this
        else -> throw unexpectedShape(listOf(LIST))
    }

    /**
     * Returns this node as a [YamlMap].
     *
     * @throws YamlException if this node is not a map.
     */
    public fun asMap(): YamlMap = when (this) {
        is YamlMap -> this
        else -> throw unexpectedShape(listOf(MAP))
    }

    /**
     * Calls the callback that matches the shape of this node and returns its result.
     *
     * Pass only the callbacks for the shapes you accept. Any other shape fails with an error that
     * lists the accepted ones. It reads values that have a short and a full form:
     *
     * ```
     * val version = node.fold(
     *     onScalar = { it.asString() },
     *     onMap = { it.getString("version") }
     * )
     * ```
     *
     * @throws IllegalArgumentException if no callback is passed.
     * @throws YamlException if this node has a shape without a callback.
     */
    public fun <T> fold(
        onScalar: ((YamlScalar) -> T)? = null,
        onList: ((YamlList) -> T)? = null,
        onMap: ((YamlMap) -> T)? = null
    ): T {
        require(onScalar != null || onList != null || onMap != null) {
            "At least one callback is required"
        }

        fun unexpected(): Nothing = throw unexpectedShape(
            expected = listOfNotNull(
                SCALAR.takeIf { onScalar != null },
                LIST.takeIf { onList != null },
                MAP.takeIf { onMap != null }
            )
        )

        return when (this) {
            is YamlScalar -> (onScalar ?: unexpected())(this)
            is YamlList -> (onList ?: unexpected())(this)
            is YamlMap -> (onMap ?: unexpected())(this)
        }
    }

    private fun unexpectedShape(expected: List<String>): YamlException {
        return YamlException(this, "expected ${expected.joinToOr()}, found $shape")
    }
}

///////////////////////////////////////////////////////////////////////////
// Helpers
///////////////////////////////////////////////////////////////////////////

internal fun childPath(parent: String, key: String): String {
    return if (parent.isEmpty()) key else "$parent.$key"
}

// Joins as "a, b or c"
@PublishedApi
internal fun List<String>.joinToOr(): String = when (size) {
    1 -> single()
    else -> "${dropLast(1).joinToString()} or ${last()}"
}
