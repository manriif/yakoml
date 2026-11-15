package yeek

import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.api.lowlevel.Compose
import org.snakeyaml.engine.v2.exceptions.Mark
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException
import org.snakeyaml.engine.v2.exceptions.YamlEngineException
import org.snakeyaml.engine.v2.nodes.MappingNode
import org.snakeyaml.engine.v2.nodes.Node
import org.snakeyaml.engine.v2.nodes.ScalarNode
import org.snakeyaml.engine.v2.nodes.SequenceNode
import org.snakeyaml.engine.v2.nodes.Tag
import org.snakeyaml.engine.v2.schema.CoreSchema
import java.io.File

/**
 * Reads this file as UTF-8 and parses it with [parseYaml].
 *
 * The path of this file becomes the source of every location and error.
 *
 * @throws java.io.IOException if the file cannot be read.
 * @throws YamlException if the content is not valid YAML or breaks a parsing rule.
 */
public fun File.readYaml(): YamlNode = parseYaml(readText(), path)

/**
 * Parses [text] as a single YAML document, with the YAML 1.2 core schema.
 *
 * [source] names the text in locations and errors. It is usually a file path.
 *
 * Parsing follows these rules:
 * - A null value, written `~`, `null` or nothing at all, counts as a missing key.
 * - An empty document, or a document that only holds null, reads as an empty [YamlMap].
 * - Keys must be scalars and must be unique within their map.
 * - List items must not be null.
 * - Aliases resolve to the node they refer to. Recursive aliases are rejected.
 * - A text with several documents is rejected.
 * - Merge keys (`<<`) add the entries of the maps they refer to. Keys of the map itself win.
 *
 * @throws YamlException if [text] is not valid YAML or breaks one of these rules.
 */
public fun parseYaml(text: String, source: String = "<string>"): YamlNode {
    val settings = LoadSettings.builder()
        .setLabel(source)
        .setSchema(CoreSchema())
        .setAllowNonScalarKeys(true) // Rejected with a location during conversion
        .build()

    val root = try {
        Compose(settings).composeString(text).orElse(null)
    } catch (exception: MarkedYamlEngineException) {
        throw exception.toYamlException(source)
    } catch (exception: YamlEngineException) {
        throw YamlException("$source: ${exception.message}", exception)
    }

    // An empty document reads as an empty configuration
    return root?.toYamlNode(path = "")
        ?: YamlMap(YamlLocation(source, 1, 1), "", emptyMap(), emptyMap())
}

///////////////////////////////////////////////////////////////////////////
// Conversion
///////////////////////////////////////////////////////////////////////////

// Returns null for a null scalar
private fun Node.toYamlNode(path: String): YamlNode? {
    if (isRecursive) {
        throw yamlException(path, "recursive aliases are not supported")
    }

    val location = location()

    return when (this) {
        is ScalarNode -> if (tag == Tag.NULL) null else YamlScalar(location, path, value)
        is SequenceNode -> YamlList(location, path, toItems(path))
        is MappingNode -> toYamlMap(location, path)
        else -> error("Unexpected node type $nodeType at $location")
    }
}

private fun SequenceNode.toItems(path: String): List<YamlNode> = value.mapIndexed { index, node ->
    val itemPath = "$path[$index]"

    node.toYamlNode(itemPath) ?: throw node.yamlException(itemPath, "expected a value, found null")
}

private fun MappingNode.toYamlMap(location: YamlLocation, path: String): YamlMap {
    // Also holds the keys with a null value, so they can still be reported as unknown
    val keyLocations = mutableMapOf<String, YamlLocation>()

    val nodes = buildMap {
        value.forEach { tuple ->
            val keyNode = tuple.keyNode

            val key = when (keyNode) {
                is ScalarNode -> keyNode.value
                else -> throw keyNode.yamlException(path, "keys must be scalars")
            }

            if (keyLocations.put(key, keyNode.location()) != null) {
                throw keyNode.yamlException(path, "duplicate key `$key`")
            }

            // A null value counts as a missing key
            val node = tuple.valueNode.toYamlNode(childPath(path, key))

            if (node != null) {
                this[key] = node
            }
        }
    }

    return YamlMap(location, path, nodes, keyLocations)
}

///////////////////////////////////////////////////////////////////////////
// Errors
///////////////////////////////////////////////////////////////////////////

private fun Mark.toLocation(): YamlLocation = YamlLocation(name, line + 1, column + 1)

private fun Node.location(): YamlLocation = startMark.orElseThrow().toLocation()

private fun Node.yamlException(path: String, message: String): YamlException {
    return YamlException(locatedMessage(location(), path, message))
}

private fun MarkedYamlEngineException.toYamlException(source: String): YamlException {
    val mark = problemMark.orElse(null) ?: contextMark.orElse(null)
    val location = mark?.toLocation()?.toString() ?: source

    // For example "while parsing a flow sequence, expected ',' or ']'"
    val description = listOf(context, problem).filterNot { it.isNullOrEmpty() }.joinToString(", ")

    return YamlException("$location: $description", this)
}
