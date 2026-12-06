package yakoml

/**
 * A null value, written `~`, `null` or nothing at all.
 *
 * It keeps its place in maps and lists, so that a document reads as written. The `OrNull`
 * getters of [YamlMap] read it as a missing key, and the other getters fail on it.
 *
 * Two nulls are always equal. Locations are ignored.
 */
public class YamlNull internal constructor(
    location: YamlLocation,
    path: String
) : YamlNode(location, path) {

    override fun equals(other: Any?): Boolean = other is YamlNull

    override fun hashCode(): Int = 0

    override fun toString(): String = "null"
}
