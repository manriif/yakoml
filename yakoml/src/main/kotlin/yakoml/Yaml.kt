package yakoml

import org.snakeyaml.engine.v2.api.LoadSettings
import org.snakeyaml.engine.v2.api.lowlevel.Compose
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException
import org.snakeyaml.engine.v2.exceptions.ReaderException
import org.snakeyaml.engine.v2.exceptions.YamlEngineException
import org.snakeyaml.engine.v2.schema.CoreSchema
import java.io.File

/**
 * Reads this file as UTF-8 and parses it with [parseYaml].
 *
 * The path of this file becomes the source of every location and error. A configuration file
 * usually holds a map, which [YamlNode.asMap] returns with its getters:
 *
 * ```
 * val config = File("config.yaml").readYaml().asMap()
 * val name = config.getString("name")
 * ```
 *
 * @throws java.io.IOException if the file cannot be read.
 * @throws YamlException if the content is not valid YAML or breaks a parsing rule.
 */
public fun File.readYaml(): YamlNode = parseYaml(readText(), path)

/**
 * Reads this file with [readYaml], or returns an empty [YamlMap] if the file does not exist.
 *
 * An optional configuration file then reads like an empty one. The `OrNull` getters of [YamlMap]
 * return `null` for every key, so the defaults written after them apply. The empty map is located
 * at the start of this file.
 *
 * @throws java.io.IOException if the file exists but cannot be read.
 * @throws YamlException if the content is not valid YAML or breaks a parsing rule.
 */
public fun File.readYamlOrEmpty(): YamlNode = if (exists()) readYaml() else parseYaml("", path)

/**
 * Parses [text] as a single YAML document, with the YAML 1.2 core schema, and returns its root.
 *
 * [source] names the text in locations and errors. It is usually a file path.
 *
 * Parsing follows these rules:
 * - A null value, written `~`, `null` or nothing at all, reads as a [YamlNull].
 * - An empty document, or a document that only holds null, reads as an empty [YamlMap].
 * - Keys must be scalars and must be unique within their map. A null key reads as a string.
 * - Aliases resolve to the node they refer to. Recursive aliases are rejected.
 * - Merge keys (`<<`) add the entries of the maps they refer to. Keys of the map itself win.
 * - Tags outside the core schema, like `!include` or `!!binary`, are rejected.
 * - A placeholder like `${NAME}` reads as written. Environment variables are not replaced.
 * - A text with several documents is rejected.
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
    } catch (exception: ReaderException) {
        throw exception.toYamlException(text, source)
    } catch (exception: YamlEngineException) {
        throw YamlException(startOf(source), "", exception.message.orEmpty(), exception)
    }

    // An empty document reads as an empty configuration
    return when (val node = root?.toYamlNode(path = "")) {
        null -> YamlMap(startOf(source), "", emptyMap(), emptyMap())
        is YamlNull -> YamlMap(node.location, "", emptyMap(), emptyMap())
        else -> node
    }
}
