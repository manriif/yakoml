package yakoml.serialization

import kotlinx.serialization.SerialInfo

/**
 * Marks the property that a scalar fills, when its class is written in short form.
 *
 * ```
 * @Serializable
 * data class Dependency(@ShortForm val version: String, val strict: Boolean = false)
 * ```
 *
 * `yakoml: 1.0.0` then reads like `yakoml: {version: 1.0.0}`, and the other properties take their
 * default values. Mark one property per class. Decoding a class with two marked properties fails
 * with an [IllegalStateException].
 */
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class ShortForm
