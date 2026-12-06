[yakoml_docs]: https://manriif.github.io/yakoml/docs/

# Yakoml

[![Maven Central](https://img.shields.io/maven-central/v/io.github.manriif.yakoml/yakoml?label=Maven%20Central&logo=apache-maven&color=teal)](https://central.sonatype.com/artifact/io.github.manriif.yakoml/yakoml)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![API](https://img.shields.io/badge/API-dokka-green)][yakoml_docs]

Reads YAML configuration files on the JVM, as typed nodes or as Kotlin classes, with errors that
point to the file, line and column at fault.

## Table of contents

- [Why Yakoml](#why-yakoml)
- [What it offers](#what-it-offers)
- [Requirements](#requirements)
- [Getting started](#getting-started)
- [Usage](#usage)
- [Things to know](#things-to-know)
- [Project state](#project-state)
- [Modules](#modules)
- [Documentation](#documentation)
- [License](#license)

## Why Yakoml

The goal of Yakoml is to let app and library code focus on the data it reads, rather than on
parsing logic. It started in one of my projects, where a Gradle plugin had to read several YAML
configuration files written by hand and map them to Kotlin classes. When other projects needed it
too, I turned it into a standalone library.

It is built on [SnakeYAML Engine](https://codeberg.org/snakeyaml/snakeyaml-engine), a YAML parser
that follows the 1.2 specification.

## What it offers

- **Typed getters.** `getInt("port")` reads an Int, and `getIntOrNull("port") ?: 8080` gives a
  default.
- **Located errors.** Every node and every key knows its range in the file. Each error names the
  file, the line and the column at fault, and a tool can read them to underline the range.
- **Strict conversions.** `yes` is not a Boolean and `1.0` is not an Int, as in the YAML 1.2 core
  schema.
- **Typo checks.** A key outside the expected ones fails, instead of reading as missing.
- **The shapes of a configuration.** Optional files and sections, values written once or as a
  list, and entries with a short and a full form each take one call.
- **Documents read as written.** Scalars keep their kind under the YAML 1.2 core schema and nulls
  keep their place, so a section converts to JSON unchanged.
- **Kotlin classes.** `yakoml-serialization` decodes a configuration into classes marked
  `@Serializable`, with the same rules and errors, so a class needs no reading code.

Yakoml runs on the JVM. It reads YAML and does not write it.

## Requirements

- Java 17 or later.
- Gradle 9.7.0 or later.
- Kotlin 2.4 or later.

## Getting started

```kotlin
dependencies {
    implementation("io.github.manriif.yakoml:yakoml:1.0.0")

    // To decode Kotlin classes
    implementation("io.github.manriif.yakoml:yakoml-serialization:1.0.0")
}
```

`yakoml-serialization` also needs the compiler plugin of kotlinx.serialization. Apply it in the
`plugins` block with `kotlin("plugin.serialization")`, at the version of the Kotlin plugin of the
build.

## Usage

Given this `config.yaml`:

```yaml
name: demo
mode: release
targets: jvm
server:
  port: 8080
dependencies:
  yakoml: 1.0.0
  snakeyaml-engine:
    version: 3.2
    strict: true
```

Read it like this:

```kotlin
enum class Mode { Debug, Release }

// Fails when the file is missing, is not valid YAML or does not hold a map
val config = File("config.yaml").readYaml().asMap()

// Fails on a key outside these ones, like a typo
config.rejectUnknownKeys("name", "mode", "targets", "server", "dependencies")

// Fails unless `name` holds a single value, like `demo`
val name = config.getString("name")

// Reads `release` as Mode.Release, and takes Mode.Debug when `mode` is missing or null
val mode = config.getEnumOrNull<Mode>("mode") { it.name.lowercase() } ?: Mode.Debug

// Reads `targets: jvm` and `targets: [jvm, js]` alike
val targets = config.getStrings("targets")

// Reads a missing or null section as an empty map, so the defaults below apply
val server = config.getMapOrEmpty("server")
server.rejectUnknownKeys("host", "port")

val host = server.getStringOrNull("host") ?: "localhost"
val port = server.getIntOrNull("port") ?: 8080
```

`readYamlOrEmpty()` reads a file that may not exist, as an empty map when it is missing.
`parseYaml(text)` reads a string. These entry points live in
[Yaml.kt](yakoml/src/main/kotlin/yakoml/Yaml.kt) and return the root node.

### Nodes

A document is a tree of nodes, rooted in [YamlNode.kt](yakoml/src/main/kotlin/yakoml/YamlNode.kt):

- `YamlScalar` holds a single value. Its class tells how the YAML 1.2 core schema reads it:
  `YamlString`, `YamlBoolean`, `YamlInteger` or `YamlFloat`.
- `YamlList` is a `List<YamlNode>`.
- `YamlMap` is a `Map<String, YamlNode>` that keeps the order of the source.
- `YamlNull` is a null, written `~`, `null` or nothing at all.

`asScalar()`, `asList()` and `asMap()` cast a node. They fail with a located error when the node
has another shape.

### Values

[YamlMap.kt](yakoml/src/main/kotlin/yakoml/YamlMap.kt) has a getter per type: `getString`,
`getBoolean`, `getInt`, `getLong`, `getDouble`, `getEnum`, `getScalar`, `getList` and `getMap`.
Each one fails when the key is missing. Its `OrNull` variant returns `null` instead, also for a null value, so
a default written after the elvis operator `?:` applies.

Scalars keep the text written in the source, so `1.10` reads back as `1.10`. Conversions follow
the YAML 1.2 core schema and fail instead of guessing.
[YamlScalar.kt](yakoml/src/main/kotlin/yakoml/YamlScalar.kt) has the conversions:

| Conversion        | Accepts                                                                    |
|-------------------|----------------------------------------------------------------------------|
| `asString`        | Any scalar, as written                                                     |
| `asBoolean`       | `true`, `True`, `TRUE`, `false`, `False`, `FALSE`                          |
| `asInt`, `asLong` | Decimal with optional sign, `0x` hexadecimal, `0o` octal                   |
| `asDouble`        | Decimal with optional sign, fraction and exponent, `.inf`, `-.inf`, `.nan` |
| `asEnum`          | An entry name, or the spelling returned by a mapping function              |

Quotes make no difference: `"8080"` reads as an Int just like `8080`.

### Optional sections

`getMapOrEmpty` returns an empty map when a section is missing or null. Its errors stay located.
They point to the null, or else to the parent map, with the path of the section.

### Several values

`getStrings` reads a key written either as a single scalar or as a list of scalars, like
`targets: jvm` or `targets: [jvm, js]`. `getEnums` and `getScalars` read the same shapes as enum
entries and as nodes, and `getMaps` reads a single map or a list of maps. `getStringMap` reads a
map of texts, like `namespaces: {public: main}`, in the order of the source. A missing key or a
null value reads as an empty collection.

### Short and full forms

`fold` calls the callback that matches the shape of a node. Any shape without a callback fails
with a located error. It reads entries that have a short and a full form, like the dependencies
above:

```kotlin
val dependencies = config.getMapOrEmpty("dependencies").map { (name, node) ->
    node.fold(
        onScalar = { Dependency(name, version = it.asString()) },
        onMap = { map ->
            map.rejectUnknownKeys("version", "strict")
            Dependency(name, map.getString("version"), map.getBooleanOrNull("strict") ?: false)
        }
    )
}
```

`singleEntry()` reads a map written as a single key, like the item `- users: [id, name]`, and
fails when the map holds no entry or several.

### Pass-through

A `when` on the node classes converts a section as written, here to the JSON of
kotlinx.serialization:

```kotlin
fun YamlNode.toJson(): JsonElement = when (this) {
    is YamlNull -> JsonNull
    is YamlString -> JsonPrimitive(asString())
    is YamlBoolean -> JsonPrimitive(asBoolean())
    is YamlInteger -> JsonPrimitive(asLong())
    is YamlFloat -> JsonPrimitive(asDouble())
    is YamlList -> JsonArray(map { it.toJson() })
    is YamlMap -> JsonObject(mapValues { (_, node) -> node.toJson() })
}
```

Quoted and block scalars are strings, so `"123456"` stays a string while `123456` is an integer.
A tag of the core schema, like `!!str` or `!!int`, sets the kind itself.

### Unknown keys

A typo in a configuration file reads as a missing key, and its default silently applies.
`rejectUnknownKeys` fails on any key outside the given ones, including keys with a null value. It
only checks the map it is called on, so call it on each map that has fixed keys.

For a map that fills a class, it takes the properties instead, like
`server.rejectUnknownKeys(Server::host, Server::port)`. Read the values by the same names, like
`server.getString(Server::host.name)`, so that renaming a property in the IDE renames both.

### Custom validation

`YamlException(node, reason)` creates an error located at a node:

```kotlin
val port = server.getScalar("port")

if (port.asInt() < 1024) {
    throw YamlException(port, "must be 1024 or more")
}
```

`YamlException(map, key, reason)` points to a key instead, for a rule about the key itself, like
two keys that exclude each other. `keyNodes` holds the node of each key of a map, for a message
that names another place, like `first defined at ${map.keyNodes.getValue(name).location}`.

### Kotlin classes

`yakoml-serialization` decodes a node into a class marked `@Serializable`, with the rules above:

```kotlin
@Serializable
data class Config(
    val name: String,
    val mode: Mode = Mode.Debug,
    val targets: List<String> = emptyList(),
    val server: Server = Server(),
    val dependencies: Map<String, Dependency> = emptyMap()
)

@Serializable
enum class Mode {

    @SerialName("debug")
    Debug,

    @SerialName("release")
    Release
}

@Serializable
data class Server(val host: String = "localhost", val port: Int = 8080)

@Serializable
data class Dependency(@ShortForm val version: String, val strict: Boolean = false)

// Fails like the getters, at the key or the value at fault
val config = File("config.yaml").readYaml().decode<Config>()
```

A key that names no property fails, so a class needs no `rejectUnknownKeys`. A missing key or a
null value takes the default value of its property, and a nullable property without one reads as
`null`. A list also reads a single value, and `@ShortForm` marks the property that a scalar fills,
like `yakoml: 1.0.0` above. `@SerialName` gives a key or an enum entry another spelling.

A sealed class reads its subclass from the `type` key:

```kotlin
@Serializable
sealed class Step {

    // Reads `{type: run, command: ./gradlew build}`
    @Serializable
    @SerialName("run")
    data class Run(val command: String) : Step()

    // Reads `{type: copy, from: build/libs, into: dist}`
    @Serializable
    @SerialName("copy")
    data class Copy(val from: String, val into: String) : Step()
}
```

The `type` key holds the `@SerialName` of the subclass. Without one, `type: run` fails, because
the name of a subclass is then its full class name, like `com.example.Step.Run`. So give each
subclass a `@SerialName`.

A property of a node type marked `@Contextual`, like `@Contextual val body: YamlNode`, reads the
node as written. An `IllegalArgumentException` thrown while building a value, like by `require`
in an `init` block, fails at the node of that value.

### Errors

Every error is a [YamlException](yakoml/src/main/kotlin/yakoml/YamlException.kt), which extends
`IllegalArgumentException`. Its message starts with the location, followed by the path of the
node unless it is the root. Its `location`, `path` and `reason` hold these parts, and the location
also tells where the node ends, for a tool that underlines it. Some errors for the configuration
above:

```
config.yaml:2:1: unknown key `mdoe`, expected name, mode, targets, server or dependencies
config.yaml:5:9: server.port: expected an Int, found `http`
config.yaml:5:3: server: missing key `host`
config.yaml:5:9: server.port: must be 1024 or more
```

A missing key points to the map that should hold it. Syntax errors come from SnakeYAML Engine and
are located too, here for an unclosed `[8080`:

```
config.yaml:3:1: while parsing a flow sequence, expected ',' or ']', but got <stream end>
```

## Things to know

These rules decide how a document reads.
[ParseYamlTest.kt](yakoml/src/test/kotlin/yakoml/ParseYamlTest.kt) and
[YamlMapTest.kt](yakoml/src/test/kotlin/yakoml/YamlMapTest.kt) cover each of them.

- **A null value reads as missing to the `OrNull` getters.** A key written `~`, `null` or with no
  value at all gets its default, and a required getter fails on it. The map still holds it, as a
  `YamlNull`. A quoted `'null'` stays a string.
- **An empty document reads as an empty map**, and so does a document that only holds null.
- **Keys must be scalars, unique within their map.** A list or a map used as a key fails, and so
  does a duplicate key.
- **Aliases resolve to the node they refer to.** Errors in an aliased node point to its anchor,
  where it is written. A recursive alias fails.
- **Merge keys (`<<`) add the entries of the maps they refer to.** Keys of the map itself win.
- **Tags outside the core schema fail**, like `!include` or `!!binary`.
- **A placeholder like `${NAME}` reads as written.** Yakoml leaves environment variables to the
  code that reads the value. In a flow collection, like `[${NAME}]`, parsing fails, because a
  brace opens a map there. Quote the placeholder, like `['${NAME}']`.
- **Keys with dots read as one key.** Their paths put them in brackets, like
  `types["kotlin.String"]`.
- **A text holds one document.** A text with several documents fails.

## Project state

Yakoml is small and considered complete. Expect fixes, not new features.

## Modules

| Module | What it holds |
|---|---|
| [`yakoml`](yakoml/README.md) | The parser, the nodes with their getters, and the errors |
| [`yakoml-serialization`](yakoml-serialization/README.md) | `decode`, which reads a node into a class marked `@Serializable` |

## Documentation

- [API reference][yakoml_docs], generated by Dokka

## License

Yakoml is released under the [MIT License](LICENSE).
