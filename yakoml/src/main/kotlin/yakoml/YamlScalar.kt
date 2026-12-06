package yakoml

import kotlin.enums.EnumEntries
import kotlin.enums.enumEntries

/**
 * A scalar value, kept as the text written in the source.
 *
 * Its class tells how the YAML 1.2 core schema reads it: [YamlString], [YamlBoolean],
 * [YamlInteger] or [YamlFloat]. Quoted and block scalars are strings, unless a tag like `!!int`
 * says otherwise. A null is a [YamlNull], which is not a scalar.
 *
 * The conversions accept every class, so quotes make no difference to them: `"8080"` reads as an
 * Int just like `8080`. They follow the core schema and fail instead of guessing.
 *
 * Two scalars are equal when they have the same class and the same text. Locations are ignored.
 */
public sealed class YamlScalar(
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
     * By default the text must match the entry name exactly, like `Release`. Pass [name] to give
     * each entry another spelling:
     *
     * ```
     * enum class Mode { Debug, Release }
     *
     * // Reads `release` as Mode.Release
     * val mode = scalar.asEnum<Mode> { it.name.lowercase() }
     * ```
     *
     * @throws YamlException if no entry matches. Its message lists the accepted spellings.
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

    override fun equals(other: Any?): Boolean {
        return other is YamlScalar && other.javaClass == javaClass && other.content == content
    }

    override fun hashCode(): Int = content.hashCode()

    override fun toString(): String = content
}

///////////////////////////////////////////////////////////////////////////
// Kinds
///////////////////////////////////////////////////////////////////////////

/**
 * A scalar that the YAML 1.2 core schema reads as a string.
 *
 * Quoted and block scalars are strings, and so is any plain text that is not a Boolean, a number
 * or a null.
 */
public class YamlString internal constructor(
    location: YamlLocation,
    path: String,
    content: String
) : YamlScalar(location, path, content)

/**
 * A scalar that the YAML 1.2 core schema reads as a Boolean, like `true` or `False`.
 */
public class YamlBoolean internal constructor(
    location: YamlLocation,
    path: String,
    content: String
) : YamlScalar(location, path, content)

/**
 * A scalar that the YAML 1.2 core schema reads as an integer, like `-12`, `0x1F` or `0o17`.
 *
 * Its value may not fit in a Long, and [asLong] then fails.
 */
public class YamlInteger internal constructor(
    location: YamlLocation,
    path: String,
    content: String
) : YamlScalar(location, path, content)

/**
 * A scalar that the YAML 1.2 core schema reads as a float, like `1.5`, `1e3`, `.inf` or `.nan`.
 */
public class YamlFloat internal constructor(
    location: YamlLocation,
    path: String,
    content: String
) : YamlScalar(location, path, content)
