package yakoml.serialization

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.modules.SerializersModule
import yakoml.YamlMap
import yakoml.YamlNode
import yakoml.YamlNull

private const val DISCRIMINATOR = "type"

/**
 * Decodes the elements of a structure, each from its own node.
 */
internal abstract class StructureDecoder : CompositeDecoder {

    override val serializersModule: SerializersModule
        get() = NodeSerializers

    /**
     * Returns the decoder of the element at [index].
     */
    protected abstract fun elementDecoder(descriptor: SerialDescriptor, index: Int): NodeDecoder

    override fun endStructure(descriptor: SerialDescriptor) {}

    override fun decodeBooleanElement(descriptor: SerialDescriptor, index: Int): Boolean =
        elementDecoder(descriptor, index).decodeBoolean()

    override fun decodeByteElement(descriptor: SerialDescriptor, index: Int): Byte =
        elementDecoder(descriptor, index).decodeByte()

    override fun decodeCharElement(descriptor: SerialDescriptor, index: Int): Char =
        elementDecoder(descriptor, index).decodeChar()

    override fun decodeShortElement(descriptor: SerialDescriptor, index: Int): Short =
        elementDecoder(descriptor, index).decodeShort()

    override fun decodeIntElement(descriptor: SerialDescriptor, index: Int): Int =
        elementDecoder(descriptor, index).decodeInt()

    override fun decodeLongElement(descriptor: SerialDescriptor, index: Int): Long =
        elementDecoder(descriptor, index).decodeLong()

    override fun decodeFloatElement(descriptor: SerialDescriptor, index: Int): Float =
        elementDecoder(descriptor, index).decodeFloat()

    override fun decodeDoubleElement(descriptor: SerialDescriptor, index: Int): Double =
        elementDecoder(descriptor, index).decodeDouble()

    override fun decodeStringElement(descriptor: SerialDescriptor, index: Int): String =
        elementDecoder(descriptor, index).decodeString()

    override fun decodeInlineElement(descriptor: SerialDescriptor, index: Int): Decoder =
        elementDecoder(descriptor, index)

    override fun <T> decodeSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T>,
        previousValue: T?
    ): T = elementDecoder(descriptor, index).decodeSerializableValue(deserializer)

    override fun <T : Any> decodeNullableSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T?>,
        previousValue: T?
    ): T? = elementDecoder(descriptor, index).decodeNullableSerializableValue(deserializer)
}

///////////////////////////////////////////////////////////////////////////
// Classes
///////////////////////////////////////////////////////////////////////////

/**
 * Decodes a class from the [values] of its properties, by index, then gives `null` to the
 * nullable properties in [missingNulls].
 */
internal class ClassDecoder(
    private val values: Map<Int, YamlNode>,
    missingNulls: List<Int>
) : StructureDecoder() {

    private val indices = (values.keys + missingNulls).iterator()

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        if (indices.hasNext()) indices.next() else CompositeDecoder.DECODE_DONE

    override fun elementDecoder(descriptor: SerialDescriptor, index: Int): NodeDecoder =
        NodeDecoder(values.getValue(index))

    override fun <T : Any> decodeNullableSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T?>,
        previousValue: T?
    ): T? = when (index) {
        in values -> {
            super.decodeNullableSerializableElement(descriptor, index, deserializer, previousValue)
        }

        else -> null
    }
}

/**
 * Returns the decoder of a class read from [node]: a map, or a scalar when a property of the class
 * is marked [ShortForm]. The map ignores the [discriminator] key.
 */
internal fun classDecoder(
    node: YamlNode,
    descriptor: SerialDescriptor,
    discriminator: String?
): ClassDecoder {
    val shortForms = (0 until descriptor.elementsCount).filter { index ->
        descriptor.getElementAnnotations(index).any { it is ShortForm }
    }

    check(shortForms.size <= 1) {
        "${descriptor.serialName} marks more than one property with @ShortForm"
    }

    val values = when (val shortForm = shortForms.singleOrNull()) {
        null -> node.asMap().elementValues(descriptor, discriminator)

        else -> node.fold(
            onScalar = { mapOf(shortForm to it) },
            onMap = { it.elementValues(descriptor, discriminator) }
        )
    }

    val missingNulls = (0 until descriptor.elementsCount).filter { index ->
        index !in values &&
                !descriptor.isElementOptional(index) &&
                descriptor.getElementDescriptor(index).isNullable
    }

    return ClassDecoder(values, missingNulls)
}

// A null value is left out where a default value applies, as a missing key
private fun YamlMap.elementValues(
    descriptor: SerialDescriptor,
    discriminator: String?
): Map<Int, YamlNode> {
    rejectUnknownKeys(*(descriptor.elementNames + listOfNotNull(discriminator)).toTypedArray())

    return buildMap {
        for ((key, node) in this@elementValues) {
            if (key == discriminator) {
                continue
            }

            val index = descriptor.getElementIndex(key)

            if (node !is YamlNull || !descriptor.isElementOptional(index)) {
                put(index, node)
            }
        }
    }
}

///////////////////////////////////////////////////////////////////////////
// Collections
///////////////////////////////////////////////////////////////////////////

/**
 * Decodes the elements of a list from its [items].
 */
internal class ListDecoder(private val items: List<YamlNode>) : StructureDecoder() {

    private var next = 0

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        if (next < items.size) next++ else CompositeDecoder.DECODE_DONE

    override fun elementDecoder(descriptor: SerialDescriptor, index: Int): NodeDecoder =
        NodeDecoder(items[index])
}

/**
 * Decodes the entries of [map], each key from its node and then its value.
 */
internal class MapDecoder(private val map: YamlMap) : StructureDecoder() {

    private val keys = map.keys.toList()
    private var next = 0

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        if (next < keys.size * 2) next++ else CompositeDecoder.DECODE_DONE

    override fun elementDecoder(descriptor: SerialDescriptor, index: Int): NodeDecoder {
        val key = keys[index / 2]
        return NodeDecoder(if (index % 2 == 0) map.keyNodes.getValue(key) else map.getValue(key))
    }
}

///////////////////////////////////////////////////////////////////////////
// Polymorphism
///////////////////////////////////////////////////////////////////////////

/**
 * Decodes a polymorphic value from [map]: its serial name from the `type` key, then its class
 * from the same map.
 */
internal class PolymorphicDecoder(private val map: YamlMap) : StructureDecoder() {

    private var next = 0

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        if (next < 2) next++ else CompositeDecoder.DECODE_DONE

    override fun decodeStringElement(descriptor: SerialDescriptor, index: Int): String {
        val type = map.getScalar(DISCRIMINATOR)

        // A sealed class lists its subclasses, so that an unknown type fails at its value
        if (descriptor.kind == PolymorphicKind.SEALED) {
            val names = descriptor.getElementDescriptor(1).elementNames.toList()

            if (type.asString() !in names) {
                throw unexpectedValue(type, names.joinToOr())
            }
        }

        return type.asString()
    }

    override fun elementDecoder(descriptor: SerialDescriptor, index: Int): NodeDecoder =
        NodeDecoder(map, DISCRIMINATOR)
}
