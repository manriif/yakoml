package yakoml

/**
 * An error found while parsing or reading a YAML document.
 *
 * The message starts with the location of the error, followed by the path of the node unless it
 * is the root:
 *
 * ```
 * config.yaml:3:9: server.port: expected an Int, found `http`
 * ```
 *
 * [location], [path] and [reason] hold the parts of the message, for a tool that reports them on
 * its own.
 *
 * @property location Where the error is. A syntax error points where SnakeYAML Engine found it,
 * and an error about the whole text, like a size limit, points to its start.
 * @property path The path of the node at fault, like `server.port`. Empty for the root and for
 * syntax errors.
 * @property reason What is wrong, without the location and the path.
 */
public class YamlException internal constructor(
    public val location: YamlLocation,
    public val path: String,
    public val reason: String,
    cause: Throwable? = null
) : IllegalArgumentException(locatedMessage(location, path, reason), cause) {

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
    public constructor(node: YamlNode, reason: String, cause: Throwable? = null) : this(
        location = node.location,
        path = node.path,
        reason = reason,
        cause = cause
    )

    /**
     * Creates an error located at [key] in [map], for a rule about the key rather than its value.
     *
     * It points to the key when [map] holds it, and to [map] otherwise. Its path is the path of
     * the entry, like `dependency.ref`.
     *
     * ```
     * if ("ref" in dependency && "version" in dependency) {
     *     throw YamlException(dependency, "ref", "set either `ref` or `version`")
     * }
     * ```
     */
    public constructor(map: YamlMap, key: String, reason: String, cause: Throwable? = null) : this(
        location = map.keyNodes[key]?.location ?: map.location,
        path = childPath(map.path, key),
        reason = reason,
        cause = cause
    )
}
