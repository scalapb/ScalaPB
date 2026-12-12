---
title: "SBT Settings"
---

## Basic Installation

Follow the [installation instructions](installation.md#installing-in-sbt-recommended)
to add sbt-protoc and ScalaPB to your project. This page covers additional settings.

Running `compile` in sbt generates Scala sources and compiles them. To generate
sources without compiling them, run `Compile / PB.generate`.

## Test-only protos

Place protos used only by tests under `src/test/protobuf` and add the following
to `build.sbt`:

```scala
Test / PB.targets := Seq(
  scalapb.gen() -> (Test / sourceManaged).value / "scalapb"
)
```

Run `Test / compile` to generate and compile the test sources, or
`Test / protocGenerate` to generate them without compiling. You do not need to
configure `Compile / PB.targets` if there are no main protos.

Starting with sbt-protoc 1.1.0, runtime dependencies required by Test targets are
added automatically in Test scope, without adding them to the Compile classpath.
Earlier versions infer runtime dependencies only from Compile targets, so a
Test-only build can generate sources but fail to compile them. See
[ScalaPB issue #1750](https://github.com/scalapb/ScalaPB/issues/1750).

For earlier sbt-protoc versions, add the runtime explicitly in Test scope:

```scala
libraryDependencies += "com.thesamet.scalapb" %% "scalapb-runtime" % scalapb.compiler.Version.scalapbVersion % Test
```

If your test protos generate gRPC service stubs, also add `scalapb-runtime-grpc`
at the same version in Test scope.

## Defaults

The plugin assumes your `proto` files are under `src/main/protobuf`,
however this is configurable using the `Compile / PB.protoSources` setting.

sbt-protoc downloads and caches the protoc executable. To select a version
explicitly, add this to `build.sbt`:

```scala
PB.protocVersion := "@protoc@"
```

For Editions, choose a protoc version that supports your edition. See
[the Editions guide](editions.md#choosing-an-edition-and-protoc-version).

See all available options in [sbt-protoc documentation](https://github.com/thesamet/sbt-protoc).

## Caching in CI

By default, sbt-protoc uses file timestamps to detect changed inputs. In CI
pipelines that transfer build artifacts between jobs, a fresh checkout or archive
extraction can change timestamps without changing file contents, causing protoc
to run again unnecessarily.

With **sbt-protoc 1.1.0**, you can opt into content-hash caching. Set the
plugin version in `project/plugins.sbt`.

```scala
addSbtPlugin("com.thesamet" % "sbt-protoc" % "1.1.0")
```

Then add this to `build.sbt`:

```scala
Compile / PB.cacheStyle := PB.CacheStyle.ContentHash
```

This hashes proto and include-file contents, so timestamp-only changes do not
invalidate generation. The default remains `PB.CacheStyle.LastModified`.
Changes to generator options or missing generated files still cause regeneration.

Preserve sbt-protoc's caches and generated outputs between jobs, restoring them
at the same paths. This setting does not make caches portable across different
workspace paths, and sandboxed generator classpaths are still tracked by timestamp.

The `Compile` setting also controls extraction of shared protobuf dependencies.
Setting `Test / PB.cacheStyle` affects generation in `Test`, but does not change
the shared dependency extraction strategy.

See [sbt-protoc's additional options](https://github.com/thesamet/sbt-protoc#additional-options)
for the setting reference.

## Java Conversions

To enable Java conversions, set the protoc version and enable both generation
targets. This example uses the protobuf-java version shipped with ScalaPB.

```scala
PB.protocVersion := "@protoc@"
Compile / PB.targets := Seq(
  PB.gens.java("@protoc@") -> (Compile / sourceManaged).value,
  scalapb.gen(javaConversions=true) -> (Compile / sourceManaged).value
)
```

## gRPC

Generating gRPC stubs for services is enabled by default. To disable:

```scala
Compile / PB.targets := Seq(
  scalapb.gen(grpc=false) -> (Compile / sourceManaged).value
)
```

## Additional options to the generator

```scala
scalapb.gen(
  flatPackage = false,
  javaConversions = false,
  grpc = true,
  singleLineToProtoString = false,
  asciiFormatToString = false,
  lenses = true,
  scala3Sources = false
)
```

| Option | scalapbc | Description |
| ------ | -------- | ----------- |
| `flatPackage` | `flat_package` | Omits the protofile base name from the package name. Prefer [file- or package-scoped options](package-scoped-options.md#flat-packages-and-dependencies): this generator-wide setting also affects imported protos unless overridden by proto options. |
| `javaConversions` | `java_conversions` | Generates in the companion object two functions, `toJavaProto` and `fromJavaProto` that convert between the Scala case class and the Java protobufs. For the generated code to compile, the Java protobuf code needs to be generated or available as a library dependency. |
| `grpc` | `grpc` | Generates gRPC code for services. Default is `true` in `scalapb.gen`, and needs to be explicitly specified in `scalapbc`. |
|`singleLineToProtoString` | `single_line_to_proto_string` | By default, ScalaPB generates a `toProtoString()` method that renders the message as a multi-line format (using `TextFormat.printToUnicodeString`). If set, `toProtoString` uses the single-line format. |
|`asciiFormatToString` | `ascii_format_to_string` | Setting this to true, overrides `toString` to return a standard ASCII representation of the message by calling `toProtoString`. |
|`lenses` | `no_lenses` | By default, ScalaPB generates lenses for each message for easy updating. If you are not using this feature and would like to reduce code size or compilation time, you can set this to `false` and lenses will not be generated. |
| `GeneratorOption.RetainSourceCodeInfo` | `retain_source_code_info` | Retain source code information (locations, comments) provided by protoc in the descriptors. Use the `location` accessor to get that information from a descriptor.|
| `scala3Sources` | `scala3_sources` | If set, generates Scala 3-only syntax, including named `given` definitions and `?` wildcards, supporting `-source:future`. Not compatible with Scala 2, even with `-Xsource:3`. Enable only for Scala 3 when cross-building. |

To retain source information, use the `GeneratorOption` overload. Include `Grpc`
if you also want service stubs:

```scala
Compile / PB.targets := Seq(
  scalapb.gen(
    scalapb.GeneratorOption.Grpc,
    scalapb.GeneratorOption.RetainSourceCodeInfo
  ) -> (Compile / sourceManaged).value / "scalapb"
)
```

## Scala 3 wildcard syntax

**Changed in ScalaPB 1.x:** `scala3Sources = true` now generates Scala 3-only
sources using named `given` definitions, given-based lens conversions, and modern
control-flow syntax compatible with `-source:future`. Scala 3.3 remains supported.
In ScalaPB 0.11.x, this
option also supported Scala 2 with `-Xsource:3`; that compatibility no longer
applies in 1.x. Scala 2 builds should leave `scala3Sources` set to `false`.

After upgrading, regenerate your sources. If you import generated contextual
instances through a wildcard import, you may need a `.given` import or an
explicit named import instead.

Select the generated syntax based on the project's Scala version:

```scala
Compile / PB.targets := Seq(
  scalapb.gen(
    scala3Sources = scalaBinaryVersion.value == "3"
  ) -> (Compile / sourceManaged).value / "scalapb"
)
```

For a Scala 3-only project, you can also set `scala3Sources = true` directly.
This emits `?` wildcards, which are required with underscore kind-projector mode.
For the `']' expected, but '<:' found` error and instructions on regenerating old
sources, see the [FAQ](faq.md#why-does-scala-3-report--expected-but--found-in-generated-code).
