package yakoml.serialization

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.MissingFieldException
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.modules.SerializersModule
import yakoml.YamlException
import yakoml.YamlMap
import yakoml.YamlNode
import yakoml.YamlNull
import yakoml.YamlScalar

/**
 * Decodes a value from [node], and its structures with a [StructureDecoder].
 *
 * @property node The node that the value is read from.
 * @property discriminator The key that holds the type of a polymorphic value, which the class
 * read from the same map ignores.
 */
internal class NodeDecoder(
    val node: YamlNode,
    private val discriminator: String? = null
) : Decoder {

    override val serializersModule: SerializersModule
        get() = NodeSerializers

    override fun decodeNotNullMark(): Boolean = node !is YamlNull

    override fun decodeNull(): Nothing? = null

    override fun decodeBoolean(): Boolean = node.asScalar().asBoolean()

    override fun decodeByte(): Byte =
        decodeInteger("a Byte", Byte.MIN_VALUE..Byte.MAX_VALUE).toByte()

    override fun decodeShort(): Short =
        decodeInteger("a Short", Short.MIN_VALUE..Short.MAX_VALUE).toShort()

    override fun decodeInt(): Int = node.asScalar().asInt()

    override fun decodeLong(): Long = node.asScalar().asLong()

    override fun decodeFloat(): Float {
        val scalar = node.asScalar()
        val value = scalar.asDouble()
        val float = value.toFloat()

        if (float.isInfinite() && value.isFinite()) {
            throw unexpectedValue(scalar, "a Float")
        }

        return float
    }

    override fun decodeDouble(): Double = node.asScalar().asDouble()

    override fun decodeChar(): Char {
        val scalar = node.asScalar()
        return scalar.asString().singleOrNull() ?: throw unexpectedValue(scalar, "a Char")
    }

    override fun decodeString(): String = node.asScalar().asString()

    override fun decodeEnum(enumDescriptor: SerialDescriptor): Int {
        val scalar = node.asScalar()
        val index = enumDescriptor.getElementIndex(scalar.asString())

        if (index == CompositeDecoder.UNKNOWN_NAME) {
            throw unexpectedValue(scalar, enumDescriptor.elementNames.toList().joinToOr())
        }

        return index
    }

    override fun decodeInline(descriptor: SerialDescriptor): Decoder = this

    override fun beginStructure(descriptor: SerialDescriptor): CompositeDecoder {
        return when (descriptor.kind) {
            StructureKind.LIST -> ListDecoder(items())
            StructureKind.MAP -> MapDecoder(node.asMap())
            is PolymorphicKind -> PolymorphicDecoder(node.asMap())
            else -> classDecoder(node, descriptor, discriminator)
        }
    }

    override fun <T> decodeSerializableValue(deserializer: DeserializationStrategy<T>): T = try {
        deserializer.deserialize(this)
    } catch (exception: YamlException) {
        throw exception
    } catch (exception: MissingFieldException) {
        throw YamlException(node, missingKeys(exception.missingFields), exception)
    } catch (exception: IllegalArgumentException) {
        throw YamlException(node, exception.message ?: exception.toString(), exception)
    }

    // A single value reads as a list of one
    private fun items(): List<YamlNode> = when (node) {
        is YamlScalar, is YamlMap -> listOf(node)
        else -> node.asList()
    }

    private fun decodeInteger(expected: String, range: IntRange): Int {
        val scalar = node.asScalar()

        val value = try {
            scalar.asInt()
        } catch (_: YamlException) {
            throw unexpectedValue(scalar, expected)
        }

        return value.takeIf { it in range } ?: throw unexpectedValue(scalar, expected)
    }
}

///////////////////////////////////////////////////////////////////////////
// Messages
///////////////////////////////////////////////////////////////////////////

internal fun unexpectedValue(scalar: YamlScalar, expected: String): YamlException {
    return YamlException(scalar, "expected $expected, found `${scalar.asString()}`")
}

// Joins as "a, b or c"
internal fun List<String>.joinToOr(): String = when (size) {
    1 -> single()
    else -> "${dropLast(1).joinToString()} or ${last()}"
}

// Says "missing key `a`" or "missing keys `a`, `b` and `c`"
private fun missingKeys(names: List<String>): String {
    val keys = names.map { "`$it`" }

    return when (keys.size) {
        1 -> "missing key ${keys.single()}"
        else -> "missing keys ${keys.dropLast(1).joinToString()} and ${keys.last()}"
    }
}
