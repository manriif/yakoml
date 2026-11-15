package yeek

/**
 * An error found while parsing or reading a YAML document.
 *
 * The message starts with the location of the error, followed by the path of the node unless it
 * is the root:
 *
 * ```
 * config.yaml:3:9: server.port: expected an Int, found `http`
 * ```
 */
public class YamlException internal constructor(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause) {

    /**
     * Creates an error located at [node], for validation rules of your own.
     *
     * ```
     * val port = server.getScalar("port")
     *
     * if (port.asInt() < 1024) {
     *     throw YamlException(port, "must be 1024 or more")
     * }
     * ```
     */
    public constructor(node: YamlNode, message: String) : this(
        message = locatedMessage(node.location, node.path, message)
    )
}

///////////////////////////////////////////////////////////////////////////
// Message
///////////////////////////////////////////////////////////////////////////

internal fun locatedMessage(location: YamlLocation, path: String, message: String): String {
    return if (path.isEmpty()) "$location: $message" else "$location: $path: $message"
}
