package yakoml

import org.snakeyaml.engine.v2.exceptions.Mark
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException
import org.snakeyaml.engine.v2.exceptions.ReaderException
import org.snakeyaml.engine.v2.nodes.MappingNode
import org.snakeyaml.engine.v2.nodes.Node
import org.snakeyaml.engine.v2.nodes.ScalarNode
import org.snakeyaml.engine.v2.nodes.SequenceNode
import org.snakeyaml.engine.v2.nodes.Tag

/**
 * Converts this node of SnakeYAML Engine and its children into a [YamlNode] at [path].
 */
internal fun Node.toYamlNode(path: String): YamlNode {
    if (isRecursive) {
        throw yamlException(path, "recursive aliases are not supported")
    }

    val location = location()

    return when (this) {
        is ScalarNode -> toYamlNode(location, path)
        is SequenceNode -> YamlList(location, path, toItems(path))
        is MappingNode -> toYamlMap(location, path)
        else -> error("Unexpected node type $nodeType at $location")
    }
}

private fun ScalarNode.toYamlNode(location: YamlLocation, path: String): YamlNode = when (tag) {
    Tag.NULL -> YamlNull(location, path)
    else -> toYamlScalar(location, path)
}

// A key always reads as text, so a null key like `~` reads as a string
private fun ScalarNode.toKey(path: String): YamlScalar = when (tag) {
    Tag.NULL -> YamlString(location(), path, value)
    else -> toYamlScalar(location(), path)
}

private fun ScalarNode.toYamlScalar(location: YamlLocation, path: String): YamlScalar = when (tag) {
    Tag.STR -> YamlString(location, path, value)
    Tag.BOOL -> YamlBoolean(location, path, value)
    Tag.INT -> YamlInteger(location, path, value)
    Tag.FLOAT -> YamlFloat(location, path, value)
    // SnakeYAML Engine resolves a plain `${NAME}` or `<<` to tags that YAML 1.2 does not have
    else if isResolved -> YamlString(location, path, value)
    else -> throw unsupportedTag(path)
}

private fun SequenceNode.toItems(path: String): List<YamlNode> {
    if (tag != Tag.SEQ) {
        throw unsupportedTag(path)
    }

    return value.mapIndexed { index, node -> node.toYamlNode("$path[$index]") }
}

private fun MappingNode.toYamlMap(location: YamlLocation, path: String): YamlMap {
    if (tag != Tag.MAP) {
        throw unsupportedTag(path)
    }

    val keyNodes = mutableMapOf<String, YamlScalar>()

    val nodes = buildMap {
        value.forEach { tuple ->
            val keyNode = tuple.keyNode

            val key = when (keyNode) {
                is ScalarNode -> keyNode.toKey(childPath(path, keyNode.value))
                else -> throw keyNode.yamlException(path, "keys must be scalars")
            }

            if (keyNodes.put(key.asString(), key) != null) {
                throw keyNode.yamlException(path, "duplicate key `${key.asString()}`")
            }

            this[key.asString()] = tuple.valueNode.toYamlNode(key.path)
        }
    }

    return YamlMap(location, path, nodes, keyNodes)
}

///////////////////////////////////////////////////////////////////////////
// Errors
///////////////////////////////////////////////////////////////////////////

internal fun startOf(source: String): YamlLocation = YamlLocation(source, 1, 1, 1, 1)

private fun Mark.toLocation(): YamlLocation {
    return YamlLocation(name, line + 1, column + 1, line + 1, column + 1)
}

private fun Node.location(): YamlLocation {
    val start = startMark.orElseThrow()
    val end = endMark.orElseThrow()

    return YamlLocation(start.name, start.line + 1, start.column + 1, end.line + 1, end.column + 1)
}

private fun Node.yamlException(path: String, reason: String): YamlException {
    return YamlException(location(), path, reason)
}

// Shows the tags of the YAML schemas in their short form, like `!!binary`
private fun Node.unsupportedTag(path: String): YamlException {
    val name = tag.value
    val shortName = if (name.startsWith(Tag.PREFIX)) "!!${name.removePrefix(Tag.PREFIX)}" else name

    return yamlException(path, "unsupported tag `$shortName`")
}

internal fun MarkedYamlEngineException.toYamlException(source: String): YamlException {
    val mark = problemMark.orElse(null) ?: contextMark.orElse(null)

    // For example "while parsing a flow sequence, expected ',' or ']'"
    val reason = listOf(context, problem).filterNot { it.isNullOrEmpty() }.joinToString(", ")

    return YamlException(mark?.toLocation() ?: startOf(source), "", reason, this)
}

// SnakeYAML Engine gives the index of the rejected character in code points, without a mark
internal fun ReaderException.toYamlException(text: String, source: String): YamlException {
    val index = text.offsetByCodePoints(0, position)
    val line = text.substring(0, index).count { it == '\n' } + 1
    val column = index - text.lastIndexOf('\n', index - 1)
    val location = YamlLocation(source, line, column, line, column + 1)

    return YamlException(location, "", message.orEmpty(), this)
}
