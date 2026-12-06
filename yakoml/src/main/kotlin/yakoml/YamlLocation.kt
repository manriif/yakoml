package yakoml

/**
 * A range of a YAML source, formatted as `source:line:column` by [toString].
 *
 * Lines and columns start at 1. The range starts at [line] and [column], and ends just before
 * [endLine] and [endColumn]. A tool can underline it, for example through the Problems API of
 * Gradle.
 *
 * @property source The name of the source, usually a file path.
 * @property line The line where the range starts.
 * @property column The column where the range starts.
 * @property endLine The line where the range ends.
 * @property endColumn The column just after the range.
 */
public class YamlLocation internal constructor(
    public val source: String,
    public val line: Int,
    public val column: Int,
    public val endLine: Int,
    public val endColumn: Int
) {

    override fun toString(): String = "$source:$line:$column"
}
