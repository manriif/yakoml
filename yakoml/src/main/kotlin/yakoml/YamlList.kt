@file:Suppress("JavaDefaultMethodsNotOverriddenByDelegation")

package yakoml

/**
 * A YAML sequence, readable as a [List] of nodes.
 *
 * A null item is a [YamlNull]. Two lists are equal when they hold equal items, like any [List].
 * Locations are ignored.
 */
public class YamlList internal constructor(
    location: YamlLocation,
    path: String,
    private val items: List<YamlNode>
) : YamlNode(location, path),
    List<YamlNode> by items {

    override fun equals(other: Any?): Boolean = items == other

    override fun hashCode(): Int = items.hashCode()

    override fun toString(): String = items.toString()
}
