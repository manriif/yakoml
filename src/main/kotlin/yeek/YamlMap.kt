package yeek

/**
 * A YAML mapping, readable as a [Map] from keys to nodes.
 *
 * Entries keep the order of the source. A key with a null value is absent from the map, so it
 * reads as missing.
 *
 * Getters come in pairs. `getX` fails when the key is missing and `getXOrNull` returns `null`.
 * Both fail when the value has the wrong type. Write defaults with the elvis operator:
 *
 * ```
 * val port = server.getIntOrNull("port") ?: 8080
 * ```
 *
 * Two maps are equal when they hold equal entries, like any [Map]. Locations are ignored.
 */
public class YamlMap internal constructor(
    location: YamlLocation,
    path: String,
    private val nodes: Map<String, YamlNode>,
    private val keyLocations: Map<String, YamlLocation>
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
     * Returns the scalar at [key], or `null` if [key] is missing.
     *
     * @throws YamlException if the value is not a scalar.
     */
    public fun getScalarOrNull(key: String): YamlScalar? = get(key)?.asScalar()

    /**
     * Returns the text at [key], as [YamlScalar.asString] does.
     *
     * @throws YamlException if [key] is missing or its value is not a scalar.
     */
    public fun getString(key: String): String = getScalar(key).asString()

    /**
     * Returns the text at [key], or `null` if [key] is missing.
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
     * Returns the Boolean at [key], or `null` if [key] is missing.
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
     * Returns the Int at [key], or `null` if [key] is missing.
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
     * Returns the Long at [key], or `null` if [key] is missing.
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
     * Returns the Double at [key], or `null` if [key] is missing.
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
     * Returns the entry of [E] at [key], or `null` if [key] is missing.
     *
     * @throws YamlException if no entry matches the value.
     */
    public inline fun <reified E : Enum<E>> getEnumOrNull(
        key: String,
        noinline name: (E) -> String = { it.name }
    ): E? = getScalarOrNull(key)?.asEnum(name)

    /**
     * Returns the scalars at [key], written either as a single scalar or as a list of scalars.
     *
     * Returns an empty list if [key] is missing.
     *
     * @throws YamlException if the value is a map, or a list holding anything but scalars.
     */
    public fun getScalars(key: String): List<YamlScalar> = get(key)?.fold(
        onScalar = { listOf(it) },
        onList = { it.map(YamlNode::asScalar) }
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
     * Returns the list at [key], or `null` if [key] is missing.
     *
     * @throws YamlException if the value is not a list.
     */
    public fun getListOrNull(key: String): YamlList? = get(key)?.asList()

    /**
     * Returns the map at [key].
     *
     * @throws YamlException if [key] is missing or its value is not a map.
     */
    public fun getMap(key: String): YamlMap = getNode(key).asMap()

    /**
     * Returns the map at [key], or `null` if [key] is missing.
     *
     * @throws YamlException if the value is not a map.
     */
    public fun getMapOrNull(key: String): YamlMap? = get(key)?.asMap()

    /**
     * Returns the map at [key], or an empty map if [key] is missing.
     *
     * It reads optional sections without null checks. The empty map takes the location of this
     * map and the path of [key], so its errors stay located.
     *
     * @throws YamlException if the value is not a map.
     */
    public fun getMapOrEmpty(key: String): YamlMap =
        getMapOrNull(key) ?: YamlMap(location, childPath(path, key), emptyMap(), emptyMap())

    private fun getNode(key: String): YamlNode =
        get(key) ?: throw YamlException(this, "missing key `$key`")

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
        val key = keyLocations.keys.firstOrNull { it !in known } ?: return
        val location = keyLocations.getValue(key)
        val expected = if (known.isEmpty()) "" else ", expected ${known.asList().joinToOr()}"

        throw YamlException(locatedMessage(location, path, "unknown key `$key`$expected"))
    }

    ///////////////////////////////////////////////////////////////////////////
    // Any
    ///////////////////////////////////////////////////////////////////////////

    override fun equals(other: Any?): Boolean = nodes == other

    override fun hashCode(): Int = nodes.hashCode()

    override fun toString(): String = nodes.toString()
}
