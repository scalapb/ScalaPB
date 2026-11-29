---
title: "Frequently Asked Questions"
sidebar_label: "FAQ"
layout: docs
---

## How do I use ScalaPB from the command line?

Check out [ScalaPBC](scalapbc.md).

## How do I use ScalaPB with Maven?

The ScalaPB code generator can be invoked in your Maven build through
`protoc-jar-maven-plugin`. See the [example project](https://github.com/thesamet/scalapb-maven-example).

Look for the `com.github.os72:protoc-jar-maven-plugin` configuration in its `pom.xml`.

## How do I get grpc, java conversions, flat packages, etc with Maven?

The example Maven project uses `protoc-gen-scala` as the ScalaPB code generation plugin.
Set `outputOptions` in the `scalapb` output target to a comma-separated list of
generator parameters. The example already enables gRPC with `<outputOptions>grpc</outputOptions>`.
For example, to also enable Java conversions and flat packages, use:

```xml
<outputOptions>grpc,java_conversions,flat_package</outputOptions>
```

Java conversions also require the generated Java classes. Add a Java output target
alongside the `scalapb` target inside `outputTargets`:

```xml
<outputTarget>
  <type>java</type>
</outputTarget>
```

See the supported generator parameters in the [ScalaPBC](scalapbc.md) documentation.

## I am getting "Import was not found or had errors"

If you are using sbt-protoc and importing protos like `scalapb/scalapb.proto`,
or common protocol buffers like `google/protobuf/wrappers.proto`:

Add the following to your `build.sbt`:

    libraryDependencies += "com.thesamet.scalapb" %% "scalapb-runtime" % scalapb.compiler.Version.scalapbVersion % "protobuf"

This tells `sbt-protoc` to extract protos from this jar (and all its
dependencies, which includes Google's common protos), and make them available
in the include path that is passed to protoc.

If you are not using sbt (for example, scalapbc), then you need to make those
files available on the file system.

## Why does Scala 3 report `']' expected, but '<:' found` in generated code?

The default `scalapb.gen()` emits Scala 2 wildcard syntax such as
`GeneratedMessageCompanion[_ <: GeneratedMessage]`. With
`-Xkind-projector:underscores` (formerly `-Ykind-projector:underscores`), Scala 3
interprets `_` as a type-lambda placeholder instead of a wildcard and rejects
this declaration. Build plugins such as sbt-typelevel can enable this compiler
option; check `show Compile / scalacOptions` in sbt to see your effective settings.

With ScalaPB 0.11.14 or newer, configure the generator to use syntax appropriate
for your Scala version:

```scala
Compile / PB.targets := Seq(
  scalapb.gen(
    scala3Sources = scalaBinaryVersion.value == "3"
  ) -> (Compile / sourceManaged).value / "scalapb"
)
```

For Scala 3, this emits `? <: GeneratedMessage` instead. Even empty messages have
companion declarations, so this error can appear in many generated files without
depending on any particular protobuf feature.

After changing the setting, run `sbt clean compile` to regenerate managed sources.
If you previously checked generated files into `src/main/scala`, remove those old
generated copies when switching to managed sources, or regenerate them with the
same option if you continue checking them in. Keep your handwritten code and
`.proto` files. `sbt clean` does not remove generated files from `src/main/scala`,
so stale copies will still be compiled and may also conflict with managed sources.

Updating only the runtime dependency does not change the generated syntax.
Value-discard warnings or other remaining diagnostics should be investigated
separately. See the [installation instructions](installation.md) for the complete
sbt setup.

## How do I generate Scala code for protos from another jar?

For some proto packages, we may already provide pre-compiled generated code in
 [ScalaPB's Common Protos project](https://github.com/scalapb/common-protos).
 If what you are looking for is not there, consider adding it by following the
 instructions on the project's page.

To build it yourself using SBT: include the jar as a `protobuf-src` dependency in your libraryDependencies:

```scala
libraryDependencies += "com.somepackage" %% "that-has-jar" % "1.0" % "protobuf-src" intransitive()
```

This will tell sbt-protoc to extract the protos from that jar into
`target/scala-2.vv/protobuf_external_src` and add them both to the import
search path and the set of sources to generate code for (`PB.protoSources`).

The `intransitive` modifier makes it not unpack the dependencies of this
library to the same directory since you may not want to generate classes for them
as well. Many common libraries depend on `protobuf-java`, and generated
classes for them are already shipped with ScalaPB's `scalapb-runtime`. When
using `intransitive()`, you should ensure all the dependencies are provided,
either as `protobuf-src` or `protobuf` (depending if you want to compile them
or just import them).

You may find other protos under `protobuf_external_src` that you do not wish to
compile. You can exclude them by adding an `excludeFilter`:

    PB.generate / excludeFilter := new SimpleFileFilter(
      (f: File) => f.getParent.endsWith("com/thesamet/protos"))

See [full example here](https://github.com/thesamet/sbt-protoc/tree/master/examples/multi-with-external-jar).

<a id="why-message-fields-are-wrapped-in-an-option-in-proto3"></a>

## Why are message fields wrapped in an `Option` in proto3?

For a proto like this:
```protobuf
syntax = "proto3";

message A {}

message B {
    A a = 1;
}
```

The generated case class for `B` will have a field `a: Option[A]`. The reason
is that in the proto3 format, it is valid for an encoded message of type `B` to not
contain a value for the field `a`. Using the `Option[A]` type lets us distinguish
between the case where a value for `A` was not provided and the case where `A`
was explicitly set to a certain value (even if that value is the default value
for `A`). The case where `a` is not set, and the case that `A` is set to its
default value have two distinct binary representations (in both proto2 and
proto3).

You can set a certain message type or a field to not be wrapped in an `Option`
using the [`no_box` option](custom-types.md#message-level-custom-type-and-boxing).

## How do I represent `Option[T]` in proto3 for scalar fields?

Use the `optional` keyword for a scalar field whose presence matters in a
file with `syntax = "proto3";`:

```scala mdoc:passthrough:silent
S.protoExample("presence.proto", "presence")
```

ScalaPB generates `count: Option[Int]`. An unset field is `None`, while a field
explicitly set to zero is `Some(0)`. Without `optional`, the generated field is
an `Int` and an unset value is indistinguishable from zero.

For example:

```scala mdoc
import scalapb.docs.guide.presence.Measurement

val unset = Measurement()
val zero = Measurement(count = Some(0))
assert(unset.count.isEmpty)
assert(Measurement.parseFrom(zero.toByteArray).count.contains(0))
```

Existing schemas may also use [primitive wrappers](custom-types.md#primitive-wrappers),
such as `google.protobuf.Int32Value`, which ScalaPB maps to `Option[Int]`.
For Editions, see [field presence](editions.md#configuring-features).

## Why a certain customization is not available as a global generator parameter?

It turns out that global generator parameters that affect source code compatibility are something that we would like to avoid, as it is creating issues that are tricky to resolve. For example, if:

- package A provides proto files and generate source code with one value of a generator parameter,
- package B is compiled separately with a different value of this generator parameter, and imports protos from package A, as well as its generated classes.

then the code generator for B has no way of knowing that package A has code generated with a different parameter, and that it needs to account for that in the way it references it. This leads to compilation errors in ScalaPB or in user-provided code generators.

In version 0.8.2, we introduced [package-scoped options](package-scoped-options.md#package-scoped-options) which let you set file-level options for an entire package at once.

## How do I write my own Scala code generator for protocol buffers?

Easy! Check out [giter8 template for writing new code generators](https://github.com/scalapb/scalapb-plugin-template.g8).

## How do I mark a generated case class private?

Easy! See this example:

```protobuf
syntax = "proto3";
import "scalapb/scalapb.proto";

message MyPrivateMessage {
    option (scalapb.message).annotations = "private[com.mypkg]";
    option (scalapb.message).companion_annotations = "private[com.mypkg]";
}
```

## How do I define custom field scope?

Easy! See this example:

```protobuf
syntax = "proto3";
import "scalapb/scalapb.proto";

message MyMessage {
  string privateField        = 1 [(scalapb.field).annotations = 'private val'];
  string protectedField      = 2 [(scalapb.field).annotations = 'protected val'];
  string packagePrivateField = 3 [(scalapb.field).annotations = 'private[proto] val'];
}
```

Generated code would be:

```scala
final case class MyMessage(
    private val privateField: String = "",
    protected val protectedField: String = "",
    private[proto] val packagePrivateField: String = ""
) extends ...
```

## How do I customize third-party types?

You can use field-transformations to match on third-party types and apply arbitrary field-level options. See [example here](transformations.md#example-customizing-third-party-types).

## Using Spark, I am getting `No encoder found for ...` or `Unable to find encoder for type`

When using ScalaPB case classes with Spark datasets or dataframes,
you need to be using sparksql-scalapb:

1. Make sure the versions of Spark, sparksql-scalapb and ScalaPB match according to [this table](sparksql.md#setting-up-your-project).

2. In the scope where the exception occurs, make sure you import `scalapb.spark.Implicits._`. **Do not import `spark.implicits._`**.

3. If you use an interactive notebook such as Databricks or spark-shell, there is a default import of `spark.implicits._` that is executed prior to your own code. There is currently no way to disable this behavior. The workaround is to manually pass the encoder
   explicitly in the locations where an encoder is not found, for example:
   ```scala
   import scalapb.spark.Implicits.typedEncoderToEncoder

   df.as[MyMessageType](typedEncoderToEncoder[MyMessageType])

   spark.createDataset(myList, typedEncoderToEncoder[MyMessageType])
   ```

This error is very common for newcomers to ScalaPB and Spark. If the guidance above did not resolve your issue and you would like to get support through the Google Group, GitHub or Stack Overflow, please clearly indicate that you have read this FAQ, and provide the protos and code that triggers the exception, including the relevant imports in scope. Ideally, provide a reproducible example. The easiest way to do it is to fork [this repo](https://github.com/thesamet/sparksql-scalapb-test), adjust so it reproduces the issue you have and provide a link to your fork in your problem report.


## How do I use ScalaPB with Gradle?

You can use ScalaPB with the official [Protobuf Plugin for Gradle](https://github.com/google/protobuf-gradle-plugin).

In your `build.gradle` the `protobuf` section should look like this:

```gradle
ext {
  scalapbVersion = '@scalapb@'
}

dependencies {
  implementation "com.thesamet.scalapb:scalapb-runtime_2.12:${scalapbVersion}"
}

protobuf {
  protoc {
    artifact = 'com.google.protobuf:protoc:@protoc@'
  }
  plugins {
    scalapb {
      artifact = (org.gradle.nativeplatform.platform.internal.DefaultNativePlatform.getCurrentOperatingSystem().isWindows()) ?
          "com.thesamet.scalapb:protoc-gen-scala:${scalapbVersion}:windows@bat" :
          "com.thesamet.scalapb:protoc-gen-scala:${scalapbVersion}:unix@sh"
    }
  }

  generateProtoTasks {
    all().each { task ->
      task.builtins {
          // if you don't want java code to be generated.
          remove java
      }
      task.plugins {
          scalapb {
            // add any ScalaPB generator options here. See: https://scalapb.github.io/docs/scalapbc/#passing-generator-parameters
            // option 'flat_package'
          }
      }
    }
  }
}

// Add generated Scala code as a source directory
sourceSets {
  main {
    scala {
        srcDirs "${protobuf.generatedFilesBaseDir}/main/scalapb"
    }
  }
}
```

See [full example here](https://github.com/scalapb/gradle-demo).

## Does ScalaPB work on Apple M1? I am getting "Bad CPU type".

ScalaPB can run on Apple silicon. If you see "Bad CPU type", check whether the
`protoc` executable matches your machine's architecture. Prefer a native ARM64
binary when one is available for the protoc version you need.

If you use an x86_64 binary, you may need Rosetta. To install it:

```bash
softwareupdate --install-rosetta
```

Use a recent sbt-protoc version and check any explicit `PB.protocVersion` or
`PB.protocExecutable` settings in your build if an older binary is still selected.
