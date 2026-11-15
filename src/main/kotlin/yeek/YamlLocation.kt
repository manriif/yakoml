package yeek

/**
 * A position in a YAML source, formatted as `source:line:column` by [toString].
 *
 * @property source The name of the source, usually a file path.
 * @property line The line number, starting at 1.
 * @property column The column number, starting at 1.
 */
public class YamlLocation internal constructor(
    public val source: String,
    public val line: Int,
    public val column: Int
) {

    override fun toString(): String = "$source:$line:$column"
}
