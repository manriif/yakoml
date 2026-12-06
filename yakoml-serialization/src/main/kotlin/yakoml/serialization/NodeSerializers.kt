package yakoml.serialization

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.modules.SerializersModule
import yakoml.YamlList
import yakoml.YamlMap
import yakoml.YamlNode
import yakoml.YamlScalar

/**
 * The serializers of the nodes, so that a property of a node type marked `@Contextual` reads the
 * node as written.
 */
internal val NodeSerializers: SerializersModule = SerializersModule {
    contextual(YamlNode::class, NodeSerializer("yakoml.YamlNode") { it })
    contextual(YamlMap::class, NodeSerializer("yakoml.YamlMap", YamlNode::asMap))
    contextual(YamlList::class, NodeSerializer("yakoml.YamlList", YamlNode::asList))
    contextual(YamlScalar::class, NodeSerializer("yakoml.YamlScalar", YamlNode::asScalar))
}

// Hands over the node of the decoder, so that only Yakoml can decode it
private class NodeSerializer<T : YamlNode>(
    name: String,
    private val cast: (YamlNode) -> T
) : KSerializer<T> {

    override val descriptor: SerialDescriptor = buildClassSerialDescriptor(name)

    override fun deserialize(decoder: Decoder): T {
        val nodeDecoder = decoder as? NodeDecoder
            ?: throw SerializationException("Only Yakoml decodes a YAML node")

        return cast(nodeDecoder.node)
    }

    override fun serialize(encoder: Encoder, value: T): Nothing {
        throw SerializationException("Yakoml does not write YAML")
    }
}
