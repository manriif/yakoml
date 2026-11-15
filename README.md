[yeek_docs]: https://manriif.github.io/yeek

# Yeek

[![Maven Central](https://img.shields.io/maven-central/v/io.github.manriif.yeek/yeek?label=Maven%20Central&logo=apache-maven&color=teal)](https://central.sonatype.com/artifact/io.github.manriif.yeek/yeek)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![API](https://img.shields.io/badge/API-dokka-green)][yeek_docs]

This project was not meant to be found, which explains its meaningless name... But since you're
here, here's what it is.

Yeek reads YAML configuration files on the JVM. It wraps
[SnakeYAML Engine](https://codeberg.org/snakeyaml/snakeyaml-engine) with helpers that make reading a
configuration easy. Every error points to the file, line and column at fault.

Yeek is small and considered complete. Expect fixes, not new features.

## Table of contents

- [Installation](#installation)
- [Usage](#usage)
- [Errors](#errors)
- [Parsing rules](#parsing-rules)
- [Documentation](#documentation)
- [License](#license)

## Installation

```kotlin
dependencies {
    implementation("io.github.manriif.yeek:yeek:1.0.0")
}
```

Yeek needs Java 17 or newer. In Gradle build logic, it needs Gradle 9.7.0 or newer, the first
version that embeds Kotlin 2.4.

## Usage

Given this `config.yaml`:

```yaml
name: demo
mode: release
targets: jvm
server:
  port: 8080
dependencies:
  yeek: 1.0.0
  snakeyaml-engine:
    version: 3.2
    strict: true
```

Read it like this:

```kotlin
val config = File("config.yaml").readYaml().asMap()
config.rejectUnknownKeys("name", "mode", "targets", "server", "dependencies")

val name = config.getString("name")
val mode = config.getEnumOrNull<Mode>("mode") { it.name.lowercase() } ?: Mode.Debug
val targets = config.getScalars("targets").map { it.asString() }

val server = config.getMapOrEmpty("server")
server.rejectUnknownKeys("host", "port")

val host = server.getStringOrNull("host") ?: "localhost"
val port = server.getIntOrNull("port") ?: 8080
```

`parseYaml(text)` reads a string instead of a file. Both entry points live in
[Yaml.kt](src/main/kotlin/yeek/Yaml.kt) and return the root node.

### Nodes

A document is a tree of nodes, rooted in [YamlNode.kt](src/main/kotlin/yeek/YamlNode.kt):

- `YamlScalar` holds a single value.
- `YamlList` is a `List<YamlNode>`.
- `YamlMap` is a `Map<String, YamlNode>` that keeps the order of the source.

`asScalar()`, `asList()` and `asMap()` cast a node. They fail with a located error when the node
has another shape.

### Values

[YamlMap.kt](src/main/kotlin/yeek/YamlMap.kt) has a getter per type: `getString`, `getBoolean`,
`getInt`, `getLong`, `getDouble`, `getEnum`, `getScalar`, `getList` and `getMap`. Each one fails
when the key is missing. Its `OrNull` variant returns `null` instead, so the elvis operator gives
the default value.

Scalars keep the text written in the source, so `1.10` reads back as `1.10`. Conversions follow
the YAML 1.2 core schema and fail instead of guessing, see
[YamlScalar.kt](src/main/kotlin/yeek/YamlScalar.kt):

| Conversion        | Accepts                                                                    |
|-------------------|----------------------------------------------------------------------------|
| `asString`        | Any scalar, as written                                                     |
| `asBoolean`       | `true`, `True`, `TRUE`, `false`, `False`, `FALSE`                          |
| `asInt`, `asLong` | Decimal with optional sign, `0x` hexadecimal, `0o` octal                   |
| `asDouble`        | Decimal with optional sign, fraction and exponent, `.inf`, `-.inf`, `.nan` |
| `asEnum`          | An entry name, or the spelling returned by a mapping function              |

Quotes make no difference: `"8080"` reads as an Int just like `8080`.

### Optional sections

`getMapOrEmpty` returns an empty map when a section is missing. Its errors stay located. They
point to the parent map, with the path of the missing section.

### One or many

`getScalars` reads a key written either as a single scalar or as a list of scalars, like
`targets: jvm` or `targets: [jvm, js]`. A missing key reads as an empty list.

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

### Unknown keys

A typo in a configuration file reads as a missing key, and its default silently applies.
`rejectUnknownKeys` fails on any key outside the given ones, including keys with a null value. It
only checks the map it is called on, so call it on each map that has fixed keys.

### Custom validation

`YamlException(node, message)` creates an error located at a node:

```kotlin
val port = server.getScalar("port")

if (port.asInt() < 1024) {
    throw YamlException(port, "must be 1024 or more")
}
```

## Errors

Every error is a [YamlException](src/main/kotlin/yeek/YamlException.kt), which extends
`IllegalArgumentException`. Its message starts with the location, followed by the path of the
node unless it is the root. Some errors for the configuration above:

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

## Parsing rules

- A null value, written `~`, `null` or nothing at all, counts as a missing key. A quoted `'null'`
  stays a string.
- An empty document, or a document that only holds null, reads as an empty map.
- Keys must be scalars and must be unique within their map.
- List items must not be null.
- Aliases resolve to the node they refer to. Recursive aliases are rejected.
- Merge keys (`<<`) add the entries of the maps they refer to. Keys of the map itself win.
- A text with several documents is rejected.

[ParseYamlTest.kt](src/test/kotlin/yeek/ParseYamlTest.kt) covers each of these rules.

## Documentation

The [API reference][yeek_docs] documents every public declaration.

## License

[MIT](LICENSE)
