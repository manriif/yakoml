package yeek

import kotlin.enums.EnumEntries
import kotlin.enums.enumEntries

// YAML 1.2 core schema
private val DecimalPattern = Regex("[-+]?[0-9]+")
private val OctalPattern = Regex("0o[0-7]+")
private val HexadecimalPattern = Regex("0x[0-9a-fA-F]+")
private val FloatPattern = Regex("[-+]?(\\.[0-9]+|[0-9]+(\\.[0-9]*)?)([eE][-+]?[0-9]+)?")
private val InfinityPattern = Regex("[-+]?\\.(inf|Inf|INF)")
private val NanPattern = Regex("\\.(nan|NaN|NAN)")

/**
 * A scalar value, kept as the text written in the source.
 *
 * Conversions follow the YAML 1.2 core schema and fail instead of guessing. Quotes make no
 * difference: `"8080"` reads as an Int just like `8080`.
 *
 * Two scalars are equal when they hold the same text. Locations are ignored.
 */
public class YamlScalar internal constructor(
    location: YamlLocation,
    path: String,
    private val content: String
) : YamlNode(location, path) {

    /**
     * Returns the text of this scalar, without conversion. `1.10` stays `1.10`.
     */
    public fun asString(): String = content

    /**
     * Returns this scalar as a Boolean.
     *
     * Accepts `true`, `True`, `TRUE`, `false`, `False` and `FALSE`.
     *
     * @throws YamlException if the text is none of them.
     */
    public fun asBoolean(): Boolean = when (content) {
        "true", "True", "TRUE" -> true
        "false", "False", "FALSE" -> false
        else -> throw unexpectedValue("a Boolean")
    }

    /**
     * Returns this scalar as an Int.
     *
     * Accepts decimal numbers with an optional sign, hexadecimal numbers prefixed with `0x` and
     * octal numbers prefixed with `0o`.
     *
     * @throws YamlException if the text is not an integer or does not fit in an Int.
     */
    public fun asInt(): Int =
        parseInteger(String::toIntOrNull) ?: throw unexpectedValue("an Int")

    /**
     * Returns this scalar as a Long.
     *
     * Accepts the same forms as [asInt].
     *
     * @throws YamlException if the text is not an integer or does not fit in a Long.
     */
    public fun asLong(): Long =
        parseInteger(String::toLongOrNull) ?: throw unexpectedValue("a Long")

    /**
     * Returns this scalar as a Double.
     *
     * Accepts decimal numbers with an optional sign, fraction and exponent, like `-1.5e3`.
     * Also accepts `.inf`, `+.inf`, `-.inf` and `.nan`, in lower case, capitalized or upper case.
     *
     * @throws YamlException if the text is not a number.
     */
    public fun asDouble(): Double = when {
        FloatPattern.matches(content) -> content.toDouble()
        NanPattern.matches(content) -> Double.NaN
        InfinityPattern.matches(content) -> when (content.first()) {
            '-' -> Double.NEGATIVE_INFINITY
            else -> Double.POSITIVE_INFINITY
        }
        else -> throw unexpectedValue("a Double")
    }

    /**
     * Returns the entry of [E] whose [name] equals the text of this scalar.
     *
     * By default the text must match the entry name exactly. Pass [name] to accept another
     * spelling, like `{ it.name.lowercase() }`.
     *
     * @throws YamlException if no entry matches.
     */
    public inline fun <reified E : Enum<E>> asEnum(
        noinline name: (E) -> String = { it.name }
    ): E = findEnum(enumEntries<E>(), name)

    @PublishedApi
    internal fun <E : Enum<E>> findEnum(entries: EnumEntries<E>, name: (E) -> String): E {
        return entries.firstOrNull { name(it) == content }
            ?: throw unexpectedValue(entries.map(name).joinToOr())
    }

    private inline fun <T : Any> parseInteger(parse: String.(radix: Int) -> T?): T? = when {
        DecimalPattern.matches(content) -> content.parse(10)
        OctalPattern.matches(content) -> content.substring(2).parse(8)
        HexadecimalPattern.matches(content) -> content.substring(2).parse(16)
        else -> null
    }

    private fun unexpectedValue(expected: String): YamlException {
        return YamlException(this, "expected $expected, found `$content`")
    }

    ///////////////////////////////////////////////////////////////////////////
    // Any
    ///////////////////////////////////////////////////////////////////////////

    override fun equals(other: Any?): Boolean = other is YamlScalar && other.content == content

    override fun hashCode(): Int = content.hashCode()

    override fun toString(): String = content
}
