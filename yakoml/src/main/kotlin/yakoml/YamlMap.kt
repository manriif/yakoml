package yakoml

import kotlin.reflect.KProperty

/**
 * A YAML mapping, readable as a [Map] from keys to nodes.
 *
 * Entries keep the order of the source. A key with a null value maps to a [YamlNull].
 *
 * Getters come in pairs. `getX` fails when the key is missing and `getXOrNull` returns `null`,
 * also for a null value. Both fail when the value has the wrong type. A default written after the
 * elvis operator `?:` applies when the getter returns `null`:
 *
 * ```
 * val port = server.getIntOrNull("port") ?: 8080
 * ```
 *
 * The getters of several values, like [getStrings] or [getStringMap], read a missing key or a
 * null value as an empty collection.
 *
 * Two maps are equal when they hold equal entries, like any [Map]. Locations are ignored.
 *
 * @property keyNodes The node of each key, in the order of the source. A key converts like any
 * scalar, and its location is where it is written, while [location] is where the map starts. A
 * null key, like `~`, is a [YamlString].
 */
public class YamlMap internal constructor(
    location: YamlLocation,
    path: String,
    private val nodes: Map<String, YamlNode>,
    public val keyNodes: Map<String, YamlScalar>
) : YamlNode(location, path),
    Map<String, YamlNode> by nodes {

    ///////////////////////////////////////////////////////////////////////////
    // Scalars
    ///////////////////////////////////////////////////////////////////////////

    /**
     * Returns the scalar at [key].
     *
     * @throws YamlException if [key] is missing or its value is not a scalar.
     */
    public fun getScalar(key: String): YamlScalar = getNode(key).asScalar()

    /**
     * Returns the scalar at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a scalar.
     */
    public fun getScalarOrNull(key: String): YamlScalar? = getValueOrNull(key)?.asScalar()

    /**
     * Returns the text at [key], as [YamlScalar.asString] does.
     *
     * @throws YamlException if [key] is missing or its value is not a scalar.
     */
    public fun getString(key: String): String = getScalar(key).asString()

    /**
     * Returns the text at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a scalar.
     */
    public fun getStringOrNull(key: String): String? = getScalarOrNull(key)?.asString()

    /**
     * Returns the Boolean at [key], as [YamlScalar.asBoolean] reads it.
     *
     * @throws YamlException if [key] is missing or its value is not a Boolean.
     */
    public fun getBoolean(key: String): Boolean = getScalar(key).asBoolean()

    /**
     * Returns the Boolean at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a Boolean.
     */
    public fun getBooleanOrNull(key: String): Boolean? = getScalarOrNull(key)?.asBoolean()

    /**
     * Returns the Int at [key], as [YamlScalar.asInt] reads it.
     *
     * @throws YamlException if [key] is missing or its value is not an Int.
     */
    public fun getInt(key: String): Int = getScalar(key).asInt()

    /**
     * Returns the Int at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not an Int.
     */
    public fun getIntOrNull(key: String): Int? = getScalarOrNull(key)?.asInt()

    /**
     * Returns the Long at [key], as [YamlScalar.asLong] reads it.
     *
     * @throws YamlException if [key] is missing or its value is not a Long.
     */
    public fun getLong(key: String): Long = getScalar(key).asLong()

    /**
     * Returns the Long at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a Long.
     */
    public fun getLongOrNull(key: String): Long? = getScalarOrNull(key)?.asLong()

    /**
     * Returns the Double at [key], as [YamlScalar.asDouble] reads it.
     *
     * @throws YamlException if [key] is missing or its value is not a Double.
     */
    public fun getDouble(key: String): Double = getScalar(key).asDouble()

    /**
     * Returns the Double at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a Double.
     */
    public fun getDoubleOrNull(key: String): Double? = getScalarOrNull(key)?.asDouble()

    /**
     * Returns the entry of [E] at [key], as [YamlScalar.asEnum] finds it.
     *
     * @throws YamlException if [key] is missing or no entry matches its value.
     */
    public inline fun <reified E : Enum<E>> getEnum(
        key: String,
        noinline name: (E) -> String = { it.name }
    ): E = getScalar(key).asEnum(name)

    /**
     * Returns the entry of [E] at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if no entry matches the value.
     */
    public inline fun <reified E : Enum<E>> getEnumOrNull(
        key: String,
        noinline name: (E) -> String = { it.name }
    ): E? = getScalarOrNull(key)?.asEnum(name)

    ///////////////////////////////////////////////////////////////////////////
    // One or many
    ///////////////////////////////////////////////////////////////////////////

    /**
     * Returns the scalars at [key], written either as a single scalar or as a list of scalars.
     *
     * Returns an empty list if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is a map, or a list holding anything but scalars.
     */
    public fun getScalars(key: String): List<YamlScalar> = getValueOrNull(key)?.fold(
        onScalar = { listOf(it) },
        onList = { it.map(YamlNode::asScalar) }
    ).orEmpty()

    /**
     * Returns the texts at [key], written either as a single scalar or as a list of scalars, like
     * `targets: jvm` or `targets: [jvm, js]`.
     *
     * Returns an empty list if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is a map, or a list holding anything but scalars.
     */
    public fun getStrings(key: String): List<String> = getScalars(key).map(YamlScalar::asString)

    /**
     * Returns the entries of [E] at [key], written either as a single scalar or as a list of
     * scalars. Each one is found as [YamlScalar.asEnum] does.
     *
     * Returns an empty list if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is a map, a list holding anything but scalars, or a
     * scalar that matches no entry.
     */
    public inline fun <reified E : Enum<E>> getEnums(
        key: String,
        noinline name: (E) -> String = { it.name }
    ): List<E> = getScalars(key).map { it.asEnum(name) }

    /**
     * Returns the maps at [key], written either as a single map or as a list of maps.
     *
     * Returns an empty list if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is a scalar, or a list holding anything but maps.
     */
    public fun getMaps(key: String): List<YamlMap> = getValueOrNull(key)?.fold(
        onMap = { listOf(it) },
        onList = { it.map(YamlNode::asMap) }
    ).orEmpty()

    ///////////////////////////////////////////////////////////////////////////
    // Collections
    ///////////////////////////////////////////////////////////////////////////

    /**
     * Returns the list at [key].
     *
     * @throws YamlException if [key] is missing or its value is not a list.
     */
    public fun getList(key: String): YamlList = getNode(key).asList()

    /**
     * Returns the list at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a list.
     */
    public fun getListOrNull(key: String): YamlList? = getValueOrNull(key)?.asList()

    /**
     * Returns the map at [key].
     *
     * @throws YamlException if [key] is missing or its value is not a map.
     */
    public fun getMap(key: String): YamlMap = getNode(key).asMap()

    /**
     * Returns the map at [key], or `null` if [key] is missing or its value is null.
     *
     * @throws YamlException if the value is not a map.
     */
    public fun getMapOrNull(key: String): YamlMap? = getValueOrNull(key)?.asMap()

    /**
     * Returns the map at [key], or an empty map if [key] is missing or its value is null.
     *
     * It reads optional sections without null checks. The empty map takes the path of [key], and
     * the location of the null or else of this map, so its errors stay located.
     *
     * @throws YamlException if the value is not a map.
     */
    public fun getMapOrEmpty(key: String): YamlMap = when (val node = get(key)) {
        null -> YamlMap(location, childPath(path, key), emptyMap(), emptyMap())
        is YamlNull -> YamlMap(node.location, node.path, emptyMap(), emptyMap())
        else -> node.asMap()
    }

    /**
     * Returns the map at [key] with the text of each value, like `{public: main}`.
     *
     * Returns an empty map if [key] is missing or its value is null. Entries keep the order of
     * the source.
     *
     * @throws YamlException if the value is not a map, or holds anything but scalars.
     */
    public fun getStringMap(key: String): Map<String, String> =
        getMapOrEmpty(key).mapValues { (_, node) -> node.asScalar().asString() }

    /**
     * Returns the only entry of this map, for an item written as a single key, like
     * `- users: [id, name]`.
     *
     * ```
     * // Reads `- users: [id, name]` as the key `users` and the list `[id, name]`
     * val (table, columns) = item.asMap().singleEntry()
     * ```
     *
     * @throws YamlException if this map holds no entry or several.
     */
    public fun singleEntry(): Map.Entry<String, YamlNode> =
        entries.singleOrNull() ?: throw YamlException(this, "expected one entry, found $size")

    private fun getNode(key: String): YamlNode =
        get(key) ?: throw YamlException(this, "missing key `$key`")

    private fun getValueOrNull(key: String): YamlNode? = get(key)?.takeUnless { it is YamlNull }

    ///////////////////////////////////////////////////////////////////////////
    // Validation
    ///////////////////////////////////////////////////////////////////////////

    /**
     * Fails if this map holds a key that is not in [known].
     *
     * It catches typos, which would otherwise read as missing keys and fall back to defaults.
     * Keys with a null value are checked too. Nested maps are not, so call it on each of them.
     *
     * ```
     * server.rejectUnknownKeys("host", "port")
     * ```
     *
     * @throws YamlException located at the first unknown key.
     */
    public fun rejectUnknownKeys(vararg known: String) {
        val key = keyNodes.keys.firstOrNull { it !in known } ?: return
        val expected = if (known.isEmpty()) "" else ", expected ${known.asList().joinToOr()}"

        throw YamlException(keyNodes.getValue(key).location, path, "unknown key `$key`$expected")
    }

    /**
     * Fails if this map holds a key that is not the name of [property] or of one of [properties].
     *
     * It checks a map against the class it maps to, so that renaming a property in the IDE
     * renames the key it expects:
     *
     * ```
     * server.rejectUnknownKeys(Server::host, Server::port)
     * ```
     *
     * @throws YamlException located at the first unknown key.
     */
    public fun rejectUnknownKeys(property: KProperty<*>, vararg properties: KProperty<*>) {
        rejectUnknownKeys(property.name, *properties.map(KProperty<*>::name).toTypedArray())
    }

    ///////////////////////////////////////////////////////////////////////////
    // Any
    ///////////////////////////////////////////////////////////////////////////

    override fun equals(other: Any?): Boolean = nodes == other

    override fun hashCode(): Int = nodes.hashCode()

    override fun toString(): String = nodes.toString()
}
