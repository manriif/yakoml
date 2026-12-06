package yakoml

///////////////////////////////////////////////////////////////////////////
// Paths
///////////////////////////////////////////////////////////////////////////

private val PlainKey = Regex("[\\p{L}\\p{N}_-]+")

internal fun childPath(parent: String, key: String): String = when {
    !PlainKey.matches(key) -> "$parent[\"$key\"]"
    parent.isEmpty() -> key
    else -> "$parent.$key"
}

///////////////////////////////////////////////////////////////////////////
// Messages
///////////////////////////////////////////////////////////////////////////

internal const val SCALAR = "a scalar"
internal const val LIST = "a list"
internal const val MAP = "a map"
internal const val NULL = "null"

internal fun locatedMessage(location: YamlLocation, path: String, reason: String): String {
    return if (path.isEmpty()) "$location: $reason" else "$location: $path: $reason"
}

// Joins as "a, b or c"
internal fun List<String>.joinToOr(): String = when (size) {
    1 -> single()
    else -> "${dropLast(1).joinToString()} or ${last()}"
}

///////////////////////////////////////////////////////////////////////////
// Scalars
///////////////////////////////////////////////////////////////////////////

// YAML 1.2 core schema
internal val DecimalPattern = Regex("[-+]?[0-9]+")
internal val OctalPattern = Regex("0o[0-7]+")
internal val HexadecimalPattern = Regex("0x[0-9a-fA-F]+")
internal val FloatPattern = Regex("[-+]?(\\.[0-9]+|[0-9]+(\\.[0-9]*)?)([eE][-+]?[0-9]+)?")
internal val InfinityPattern = Regex("[-+]?\\.(inf|Inf|INF)")
internal val NanPattern = Regex("\\.(nan|NaN|NAN)")
