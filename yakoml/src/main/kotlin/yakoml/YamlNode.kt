package yakoml

/**
 * A node of a parsed YAML document: a [YamlScalar], a [YamlList], a [YamlMap] or a [YamlNull].
 *
 * Every node knows where it comes from, so the errors it raises point to the right place.
 *
 * [asScalar], [asList] and [asMap] return a node in the shape that the document must have, and
 * fail with a located error otherwise. [fold] accepts several shapes. The class is sealed, so a
 * `when` on these four classes covers every node without an `else` branch.
 *
 * @property location Where the node is written in the source.
 * @property path Where the node sits in the document, like `server.ports[1]`. Empty for the root.
 * A key with characters other than letters, digits, `_` and `-` goes in brackets, like
 * `types["kotlin.String"]`, so that its dots do not read as levels.
 */
public sealed class YamlNode(
    public val location: YamlLocation,
    public val path: String
) {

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
     * lists the accepted ones, so a null fails unless [onNull] is passed. It reads values that
     * have a short and a full form:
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
        onMap: ((YamlMap) -> T)? = null,
        onNull: ((YamlNull) -> T)? = null
    ): T {
        require(onScalar != null || onList != null || onMap != null || onNull != null) {
            "At least one callback is required"
        }

        fun unexpected(): Nothing = throw unexpectedShape(
            expected = listOfNotNull(
                SCALAR.takeIf { onScalar != null },
                LIST.takeIf { onList != null },
                MAP.takeIf { onMap != null },
                NULL.takeIf { onNull != null }
            )
        )

        return when (this) {
            is YamlScalar -> (onScalar ?: unexpected())(this)
            is YamlList -> (onList ?: unexpected())(this)
            is YamlMap -> (onMap ?: unexpected())(this)
            is YamlNull -> (onNull ?: unexpected())(this)
        }
    }

    private fun unexpectedShape(expected: List<String>): YamlException {
        val shape = when (this) {
            is YamlScalar -> SCALAR
            is YamlList -> LIST
            is YamlMap -> MAP
            is YamlNull -> NULL
        }

        return YamlException(this, "expected ${expected.joinToOr()}, found $shape")
    }
}
