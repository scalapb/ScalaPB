---
title: "Customizations"
layout: docs
---

## Getting started with scalapb.proto

ScalaPB's code generator provides supports many different customizations. To
get access to these customizations, you need to import `scalapb/scala.proto`
in the proto files you want to customize. You can also have the options apply
to an entire proto3 package by using package-scoped options (see below).

To have `scalapb/scalapb.proto` available to be imported in your project, add
the following SBT setting in your `build.sbt`:

    libraryDependencies += "com.thesamet.scalapb" %% "scalapb-runtime" % scalapb.compiler.Version.scalapbVersion % "protobuf"

If you are invoking `protoc` manually, you will need to ensure that the files in
[`protobuf`](https://github.com/scalapb/ScalaPB/tree/master/protobuf)
directory are available to your project.


## ScalaPB File-level Options

ScalaPB file-level options lets you

- specify the name of the Scala package to use (the default is using the java package name).
- request that ScalaPB will not append the protofile name to the package name.
- specify Scala imports so custom base traits and custom types (see below) do
  not require the full class name.

The file-level options are not required, unless you are interested in those
customizations. If you do not want to customize the defaults, you can safely
skip this section.

## File-level options

```protobuf
import "scalapb/scalapb.proto";

option (scalapb.options) = {
  scope: FILE
  package_name: "com.example.myprotos"
  flat_package: true
  single_file: true
  java_conversions: false
  import: "com.thesamet.pb.MyType"
  import: "com.thesamet.other._"
  preamble: "sealed trait BaseMessage"
  preamble: "sealed trait CommonMessage"
  lenses: true
  getters: true
  retain_source_code_info: false
  no_default_values_in_constructor: false
  preserve_unknown_fields: false
  enum_value_naming: CAMEL_CASE
  enum_strip_prefix: false
  bytes_type: "scodec.bits.ByteVector"
  scala3_sources: false
  public_constructor_parameters: false
};
```

- `scope` controls whether the specified options apply only for this proto
  files or for the entire package. Default is `FILE`. See [package-scoped options](#package-scoped-options)
  for more details.

- `package_name` sets the Scala base package name, if this is not defined,
then it falls back to the `java_package` option. If the `java_package` option
is also not the found, then the package name from file's `package` statement
is used.

- Setting `flat_package` to true (default is `false`) makes ScalaPB not append
the protofile base name to the package name.  You can also apply this option
globally to all files by adding it to your [ScalaPB SBT Settings](sbt-settings.md).

- The `single_file` option makes the generator output all messages and
enums to a single Scala file.

- The `java_conversions` options tells ScalaPB to generate converters to the
  corresponding Java messages in this file. It does not automatically trigger
  Java source code generation for the messages. If you need to generate source code
  in Java, include `PB.gens.java` in the list of targets in sbt-protoc.
  Conversions preserve unknown fields when unknown-field preservation is enabled.
  Declared fields and unknown fields are copied directly. For extendable messages,
  only Java-registered extensions are serialized to preserve their wire data.
  `toJavaProto` retains extension data as unknown fields; for typed Java extension
  access, reparse the result's bytes with an `ExtensionRegistry`. The conversion methods do not take a registry.
  Regenerate sources with the updated generator and use the matching runtime to
  enable unknown-field preservation.

- The `preamble` is a list of strings that is output at the top of the
  generated Scala file. This option requires `single_file` to be set. It is
  commonly used to define sealed traits that are extended using
  `(scalapb.message).extends` - see custom base traits below and [this example](https://github.com/scalapb/ScalaPB/blob/master/e2e/src/main/protobuf/nocode/sealed_trait.proto).

- The `object_name` option lets you customize the name of the generated class
  that contains various file-level members such as descriptors and a list of
  companion objects for the generated messages and enums. This is useful in
  case you are running into issues where the generated class name conflicts
  with other things in your project.

- Setting `lenses` to `false` inhibits generation of lenses (default is `true`).
- Setting `getters` to `false` inhibits generation of getters (default is `true`).

- Setting `retain_source_code_info` to `true` retains information in the descriptor that
  can be used to retrieve source code information from the descriptor at
  runtime (such as comments and source code locations). This option is turned
  off by default to conserve source size and memory at runtime. When this
  option is enabled, use the `location` method on various descriptors to
  access source code information.

- By default, all non-required fields have default values in the constructor of the generated
  case classes. When setting `no_default_values_in_constructor` to `true` no
  default values will be generated for all fields. There is also a
  message-level `no_default_values_in_constructor` and field-level
  `no_default_value_in_constructor`. If the field-level setting is set, it
  overrides the message-level. If the message-level setting is set, it overrides
  the file-level setting.

- Typically, enum values appear in UPPER_CASE in proto files, and ScalaPB generates case objects
  with exactly the same name in Scala. If you would like ScalaPB to transform the names into CamelCase, set `enum_value_naming` to `CAMEL_CASE`.

- It is a common practice in protobufs to prefix each enum value name with the name of the enum.
  For example, an enum name `Size` may have values named `SIZE_SMALL` and `SIZE_LARGE`. When you set `enum_strip_prefix`
  to `true`, ScalaPB will strip the enum's name from each value name, and they would become `SMALL` and `LARGE`.
  Then the name can be transformed to camel-case according to `enum_value_naming`. Note that the prefix that is removed
  is the all-caps version of the enum name followed by an underscore.

- By default, during deserialization only known fields are retained.
  When setting `preserve_unknown_fields` to `true`, all generated messages in this file will preserve unknown fields.
  This is default behaviour in java for Proto3 messages since 3.5.0.
  In ScalaPB 0.10.0: the default of this field became `true` for consistency
  with Java.

- Use `bytes_type` to customize the Scala type used for the `bytes` field
  type. You will need to have an implicit
  `TypeMapper[com.google.protobuf.ByteString, YourType]` instance so ScalaPb
  can convert back and forth to the type of your choice. That implicit will be
  found if it is defined under `YourType` companion object, or on a package
  object that matches the generated code (or any of its parent packages).

- By default, ScalaPB generates Scala sources that are compatible with both Scala 2 and Scala 3. To generate Scala 3-only sources using `given` definitions, compatible with `-source:future`, set `scala3_sources` to `true` or pass the `scala3_sources` generator parameter. Starting with ScalaPB 1.x, this output cannot be compiled with Scala 2, including with `-Xsource:3`; ScalaPB 0.11.x supported that combination. When cross-building, enable this option only for the Scala 3 build. See the [Scala 3 settings and migration guidance](sbt-settings.md#scala-3-wildcard-syntax).

- Use `public_constructor_parameters` to make constructor parameters public, including defaults and TypeMappers. 
  This is helpful for automated schema derivation with e.g. `magnolia` when trying to also derive default fields by 
  using the compiler flag `-Yretain-trees`. Without this flag, the companion object's `_typemapper_*` fields are private.

## Package-scoped options

Note: this option is available in ScalaPB 0.8.2 and later.

Sometimes you want to have the same file-level options applied to all
the proto files in your project.  To accomplish that, add a `package.proto`
file (the name does not matter) next to your proto files that looks like this:

```
import "scalapb/scalapb.proto";

package com.mypackage;

option (scalapb.options) = {
  scope: PACKAGE
  flat_package: true
};
```

All the options in this file will be applied to all proto files in the
package `com.mypackage` and its sub-packages.

There is no need to explicitly import this file from other protos. If you are
using `sbt-protoc` and the file is in the proto source directory (default is
`src/main/protobuf`) then the file will be found and the options applied. If
you are invoking protoc in another way, you need to ensure that this
file is passed to protoc together with the rest of the files.

If you are generating Scala code for proto files that you don't own, you can
use this feature to customize code generation by creating a `package.proto`
file for that third-party package and include it within your proto source
directory.

The following rules are applied when validating package-scoped options:

- At most one file in each package may provide package-scoped options.
- Sub-packages may override package-scoped options provided by their parent
  packages. The options are merged using the Protocol Buffers `mergeFrom`
  semantics. Specifically, this implies that repeated fields such as `import`
  and `preamble` are concatenated.
- Proto files get the most specific package-scoped options for the package
  they are in. File-level options defined in a proto file get merged with the
  package-level options using `mergeFrom`.
- Proto files with package-scoped options must have a `package` statement.
  This is to prevent the possibility of options applied globally. Standard
  classes that are shipped with ScalaPB already assume certain options, so
  overriding options globally may lead to compilation errors.

### Flat packages and dependencies

The generator option `scalapb.gen(flatPackage = true)` (or `flat_package` on the
command line) remains supported. It sets the default package layout for both
the protos being generated and their imports. File- and package-scoped
`flat_package` settings take precedence. The global option does not change the
layout of the bundled `google.protobuf` and `scalapb` proto packages.

When importing protos whose Scala classes are already compiled in a dependency,
the package layout must match the one used to build that dependency. For example,
a message `Widget` in `model.proto` with package `acme` normally generates
`acme.model.Widget`. Enabling the global option makes references to that message
use `acme.Widget` unless the dependency's proto options override it. If the JAR
contains only `acme.model.Widget`, the generated code will fail to compile.

For libraries that publish protos and generated Scala classes, prefer file- or
package-scoped options so consumers can use the same layout. Set
`flat_package: false` explicitly when publishing non-flat classes to prevent a
consumer's global flag from changing references to them. The package-scoped
example above enables flat packaging only for `com.mypackage` and its subpackages;
this scope follows the proto `package`, not `java_package` or ScalaPB's
`package_name`. Use the publishing instructions below to make those options
available to downstream builds.

If you switch an existing project from the global option to package-scoped
options, cover each package that needs flat packaging before removing the global
option. Check imported types against their dependency's layout, and ensure the
options protos are included in downstream generation. Projects whose global
configuration already matches their dependencies do not need to migrate.

### Publishing package-scoped options

If you are publishing a library that includes protos with package-scoped
options, you need to make sure your library users source the package-scoped
option proto file so the customizations are applied when they generate code.

Your users can simply import your package-scoped options from any proto file
in their project to have the settings applied (a single import of
the package-scoped options file makes its settings available to matching packages
throughout that generator invocation).
However, since ScalaPB 0.10.11 and sbt-protoc 1.0.1, sbt-protoc provides a way to automate this with no
need to manually import the package-scoped options file. This is accomplished
by including a special attribute in the manifest of the library you publish. Add the following to
your library's settings:

```scala
Compile / packageBin / packageOptions += (
    Package.ManifestAttributes("ScalaPB-Options-Proto" -> "path/to/package.proto")
)
```

The path above is relative to the root directory of the published JAR (so `src/main/protobuf` is not needed). Users add your library to their projects like this:

```scala
libraryDependencies ++= Seq(
    "com.example" %% "your-library" % "0.1.0",
    "com.example" %% "your-library" % "0.1.0" % "protobuf"
)
```

The first dependency provides the precompiled class files. The second dependency makes it possible
for users to import the protos in the jar file. `sbt-protoc` will look for the
`ScalaPB-Options-Proto` attribute in the jar's manifest and automatically add the package scoped options file
to the protoc command line.

:::note
Since the package-scoped options file is used as a source file in multiple
projects, it should not define any types (messages, enums, services).
This ensures that the package-scoped proto file does not generate any code on its own so we don't
end up with duplicate class files.
:::

### Disabling package-scoped options processing

As a consumer of third-party dependencies that come with options proto, you
can disable the behavior of automatically adding the options proto to protoc
by setting

```scala
Compile / PB.manifestProcessing := false
```

in sbt. In that case, it is your responsibility to either manually `import` the option protos in one
of your own project source files so it gets applied, or ensure that the
generator settigs used in your project are consistent with the ones used to
generate the dependency. Differences in settings can lead to generated code
that does not compile.

## Auxiliary options

In some situations, you may want to set some options in a proto file, but without
modifying the original proto file or adding anything ScalaPB-specific to it. To accomplish
that, you can define auxiliary options under package-scoped options.

For example, if you are given this proto file:

```protobuf
syntax = "proto3";
package a.b.c;
message Foo {
  string hello = 1;
}
```

You can add a file `package.proto` with the following content:
```protobuf
syntax = "proto3";
package a.b.c;
import "scalapb/scalapb.proto";
option (scalapb.options) = {
    scope: PACKAGE
    aux_message_options: [
        {
            target: "a.b.c.Foo"
            options: {
                extends: "com.myexample.SomeTrait"
            }
        }
    ]
    aux_field_options: [
        {
            target: "a.b.c.Foo.hello"
            options: {
                scala_name: "goodbye"
            }
        }
    ]
};
```

The list `aux_message_options` contains options targeted at different messages define under the same proto package of the package-scoped options. The `target` name needs to be fully-qualified message name in the protobuf namespace. Similar to `aux_message_options`, we also have `aux_enum_options`, `aux_enum_value_options` and `aux_field_options`. See [example usage here](https://github.com/scalapb/ScalaPB/tree/master/e2e/src/main/protobuf/scoped). If the target is set `*` then the options will be
applied to all the entities in the file or package (depending on the `scope` option).

### Making third-party models package-private

Since ScalaPB 0.11.22 (and 1.0.0), enum `companion_annotations` and file-level
`object_annotations` complement the message annotation options. Include a
`package.proto` like this in the generation request alongside the third-party
protos:

```protobuf
syntax = "proto3";
package vendor.proto;
import "scalapb/scalapb.proto";

option (scalapb.options) = {
  scope: PACKAGE
  package_name: "com.example.internal.proto"
  object_annotations: "private[internal]"
  aux_message_options: [{
    target: "*"
    options: {
      annotations: "private[internal]"
      companion_annotations: "private[internal]"
    }
  }]
  aux_enum_options: [{
    target: "*"
    options: {
      base_annotations: "private[internal]"
      companion_annotations: "private[internal]"
    }
  }]
};
```

The options apply to `vendor.proto` and its subpackages without modifying their
proto files. The visibility qualifier must name an enclosing generated Scala
package. This hides message classes and companions, enum classes and companions,
and the per-file descriptor objects. Ordinary oneofs are nested inside message
companions and inherit their enclosing visibility. These options do not change
gRPC service visibility.

`object_annotations` can also be set at file scope, and enum
`companion_annotations` directly on an enum. Both accept repeated strings, so
annotations can be combined with a visibility modifier. They work with both
single-file and multiple-file generation; neither adds anything by default.

## Primitive wrappers

In proto 3, unlike proto 2, primitives are not wrapped in an option by default.
The standard technique to obtain an optional primitive is to wrap it inside a
message (since messages are provided inside an `Option`). Google provides
standard wrappers to the primitive types in
[wrappers.proto](https://github.com/protocolbuffers/protobuf/blob/master/src/google/protobuf/wrappers.proto).

`primitive_wrappers` is enabled by default for ScalaPB>=0.6.0. Whenever one
of the standard wrappers is used, it will be mapped to `Option[X]` where `X`
is a primitive type. For example:

```protobuf
syntax = "proto3";

import "google/protobuf/wrappers.proto";

message MyMessage {
  google.protobuf.Int32Value my_int32 = 5;
}
```

would generate

```scala
case class MyMessage(myInt32: Option[Int]) extends ...
```

To disable primitive wrappers in a file:

```protobuf
import "scalapb/scalapb.proto";
option (scalapb.options) = {
  no_primitive_wrappers: true
};
```

In versions of ScalaPB prior to 0.6.0, primitive wrappers had to be turned on
manually in each file:

```protobuf
import "scalapb/scalapb.proto";
option (scalapb.options) = {
  primitive_wrappers: true
};
```

## Custom base traits for messages

Note: this option is available in ScalaPB 0.6.1 and later.

ScalaPBs allows you to specify custom base traits to a generated case
class.  This is useful when you have a few messages that share common fields
and you would like to be able to access those fields through a single trait.

Example:

```protobuf
import "scalapb/scalapb.proto";

message CustomerWithPhone {
  option (scalapb.message).extends = "com.thesamet.pb.BaseCustomer";

  optional string customer_id = 1;
  optional string name = 2;
  optional string phone = 3;
}
```

In your code, define the base trait `BaseCustomer` and include any subset of the fields:

```scala
package com.thesamet.pb

trait BaseCustomer {
  def customerId: Option[String]
  def name: Option[String]
}
```

You can specify any number of base traits for a message.

It is also possible to make the generated companion classes extend a class
or trait, by using the `companion_extends` option. For example:

```protobuf
message MyMessage {
  option (scalapb.message).extends = "MySuperClass";
  option (scalapb.message).companion_extends = "MySuperCompanionClass";
  int32 n = 1;
}
```

Will generate a case class that extends `MySuperClass`, and the companion
object will extend `MySuperCompanionClass`.

## Custom base traits for sealed oneofs

Since 0.9.0, you can use `sealed_one_extends` to define one or more base traits for a generated SealedOneof.

Since 0.11.16, you can also add base traits to the empty case object using `sealed_oneof_empty_extends`.

Use the following options to
```protobuf
message MyEither {
  option (scalapb.message).sealed_oneof_extends = "MyBaseTrait";
  option (scalapb.message).sealed_oneof_empty_extends = "MyEmptyTrait";

  oneof sealed_value {
    Left left = 1;
    Right right = 2;
  }
}
```

As of ScalaPB 0.11.11 you may also use following option to make the generated sealed oneof
trait [universal](https://docs.scala-lang.org/overviews/core/value-classes.html).
It may be useful when your sealed oneof variants are value-classes (e.g. extends `AnyVal`)

```scala
trait MyBaseUniversalTrait extends Any
```

```protobuf
message Left {
  option (scalapb.message).extends = "AnyVal";
  string error = 1;
}

message Right {
  option (scalapb.message).extends = "AnyVal";
  int32 value = 1;
}

message MyEither {
  option (scalapb.message) = {
    sealed_oneof_extends: ["Any", "MyBaseUniversalTrait"]
  };

  oneof sealed_value {
    Left left = 1;
    Right right = 2;
  }
}
```

## Custom base traits for sealed oneofs companion objects

> Note: this option is available in ScalaPB 0.11.11 and later.

Use the following option to define one or more base traits for a generated SealedOneof companion object:

```protobuf
message MyEither {
  option (scalapb.message).sealed_oneof_companion_extends = "MyBaseTrait";
  oneof sealed_value { /* ... */ }
}
```

## Custom base traits for enums

In a similar fashion to custom base traits for messages, it is possible to
define custom base traits for enum types, for the companion objects of enum
types and even for specific values.

For example:

```protobuf
syntax = "proto2";

package enum_example;

import "scalapb/scalapb.proto";

enum MyEnum {
  option (scalapb.enum_options).extends = "example.EnumOptions.EnumBase";
  option (scalapb.enum_options).companion_extends = "example.EnumOptions.EnumCompanionBase";
  Unknown = 0;
  V1 = 1 [(scalapb.enum_value).extends = "example.EnumOptions.ValueMixin"];
  V2 = 2;
}
```

The generated code will look something like this:

```scala
sealed trait MyEnum extends GeneratedEnum
    with example.EnumOptions.EnumBase {
  /* ... */
}

object MyEnum extends GeneratedEnumCompanion[MyEnum]
    with example.EnumOptions.EnumCompanionBase {
  case object Unknown extends MyEnum { /* ... */ }

  case object V1 extends MyEnum
      with example.EnumOptions.ValueMixin { /* ... */ }

  case object V2 extends MyEnum { /* ... */ }

  /* ... */
}
```

## Custom types

You can customize the Scala type of any field.  One use-case for this is when
you would like to use type-safe wrappers around primitive values to enforce unit
correctness. For example, instead of using a raw integer for time fields, you can
wrap them in a `Seconds` class.

```protobuf
import "scalapb/scalapb.proto";

message Connection {
  optional int32 timeout = 1 [(scalapb.field).type = "mydomain.Seconds"];
}
```

We would like to write code like this:

```scala
val c = Connection().update(_.timeout := Seconds(5))
```

How will ScalaPB know how to convert from the original type (`Integer`) to the
custom type `Seconds`? For each custom type you need to define an implicit
`TypeMapper` that will tell ScalaPB how to convert between the custom type and
the base Scala type.  A good place to define this implicit is in the companion
class for your custom type, since the Scala compiler will look for a
typemapper there by default.  If your typemapper is defined elsewhere, you
will need to import it manually by using the `import` file-level option.

```scala
package mydomain

case class Seconds(v: Int) extends AnyVal

object Seconds {
  implicit val typeMapper: TypeMapper[Int, Seconds] = TypeMapper(Seconds.apply)(_.v)
}
```

`TypeMapper` takes two function parameters. The first converts from the original type to
the custom type. The second function converts from the custom type to the
original type.

In addition to primitive values, you can customize enums and messages as well.

For more examples, see:

- [`custom_types.proto`](https://github.com/scalapb/ScalaPB/blob/master/e2e-withjava/src/main/protobuf/custom_types.proto)
- [`PersonId.scala`](https://github.com/scalapb/ScalaPB/blob/master/e2e-withjava/src/main/scala/com/thesamet/pb/PersonId.scala)
- [`CustomTypesSpec.scala`](https://github.com/scalapb/ScalaPB/blob/master/e2e/src/test/scala/CustomTypesSpec.scala)

If you have a TypeMapper that maps a generated type into a type you don't own
(such as `String`, or a third-party class) then you don't have access to the
companion object to define the typemapper in. Instead, you can place the
typemapper in one of the parent package objects of the generated code. For
example, if you want to map an enum to a string, and the message containing it
goes into the `a.b.c` package, you can define the type mapper like this:

```scala
// src/main/scala/a/b/c/package.scala:
package a.b

package object c {
  implicit val segmentType: TypeMapper[SegmentType, String] =
    TypeMapper[SegmentType, String](_.name)(SegmentType.fromName(_).get)
}
```

## Lazy String Fields

Since ScalaPB 1.0.0, you can use `lazy_utf8_string_fields` to decode string fields
only when they are used. This can be useful when your application forwards messages
without reading most of their string fields.

This option is disabled by default. To enable it for a file, add the following option
to your proto file. You can override it for individual messages:

```protobuf
syntax = "proto3";

import "scalapb/scalapb.proto";

option (scalapb.options).lazy_utf8_string_fields = true;

message LazyMessage {
  string name = 1;
  optional string nickname = 2;
  repeated string tags = 3;
  map<string, string> labels = 4;
}

message NotLazyMessage {
  option (scalapb.message).lazy_utf8_string_fields = false;
  string name = 1;
}
```

The message-level option overrides the file-level option, including for that
message's map values. String map keys are not lazy.

Regenerate your Scala sources after changing the option. The protobuf wire format
stays the same, but the generated Scala API changes. With the default collection and
presence settings, the fields above have these types:

| Field | Generated Scala type |
| --- | --- |
| `name` | `LazyField[String]` |
| `nickname` | `Option[LazyField[String]]` |
| `tags` | `Seq[LazyField[String]]` |
| `labels` | `Map[String, LazyField[String]]` |

You may need to update code that uses these fields as strings, particularly
comparisons and collection operations.

If you specify a custom string type with `type` or map `value_type`, that field will
not be lazy. It continues to use your `TypeMapper`:

```protobuf
message MixedLaziness {
  // Lazy when the file enables lazy_utf8_string_fields.
  string display_name = 1;

  // These fields use the specified custom type and are not lazy.
  string person_id = 2 [(scalapb.field).type = "com.thesamet.pb.PersonId"];
  map<int32, string> person_ids = 3 [(scalapb.field).value_type = "com.thesamet.pb.PersonId"];
}
```

### Using lazy fields

When parsing a message, ScalaPB reads the string bytes and validates them according
to the configured UTF-8 policy. It converts the bytes to a `String` the first time
you use the value and caches the result:

```scala
val msg = LazyMessage.parseFrom(bytes)
// The bytes have been read and validated according to the configured policy.
// They have not yet been decoded into Strings.

val name = msg.name              // Gets the wrapper without decoding.
val text: String = name.value    // Decodes once and caches the String.
val upper = name.toUpperCase     // An implicit conversion also accesses .value.
val serialized = msg.toByteArray // Writes the stored bytes without re-encoding.
```

Implicit conversions let you supply strings to generated constructors and pass lazy
fields to functions expecting strings:

```scala
val created = LazyMessage(name = "Alice", tags = Seq("important"))

def greet(name: String): String = s"Hello, $name"
greet(created.name)
```

When you assign a `String` to a lazy field, it is encoded immediately. If you pass a
collection of lazy fields to a function expecting strings, the conversion reads every
value and creates a new collection. You can use `.value` explicitly to control which
fields are decoded.

The following operations can also decode a field: `.value`, String methods,
`toString` (including logging and interpolation), equality between wrappers, and
`hashCode`. Generated message equality and hashing can therefore decode fields too.
JSON and protobuf text-format output decode the fields they emit; binary
serialization does not.

### Equality and collections

A `LazyField` is equal only to another `LazyField` with an equal decoded value.
Comparing it directly with a `String` returns `false` in either direction. Use
`.value` to compare the strings:

```scala
msg.name.value == "Alice"
msg.nickname.map(_.value).contains("Al")
msg.tags.exists(_.value == "important")
msg.labels.get("team").map(_.value).contains("backend")
```

You can enable `-language:strictEquality` in Scala 3 to catch direct comparisons
between a `LazyField` and a `String`. In Scala 2, `-Xfatal-warnings` turns compiler
warnings about these comparisons into errors. These flags do not catch comparisons
through `Any`.

Typed collections can apply implicit conversions when elements are inserted. An
`Any`-typed collection keeps wrappers and strings as distinct elements:

```scala
import scalapb.LazyField

val name = LazyField.from("Alice")
Set[Any](name, "Alice").size    // 2, regardless of insertion order.
Set[String](name, "Alice").size // 1: name is converted to its String value.
```

### UTF-8 validation and Java conversions

Lazy fields follow the same binary parsing policy as regular string fields, including
`use_schema_utf8_validation` and the schema's UTF-8 settings. By default, malformed
UTF-8 fails the parse with `InvalidProtocolBufferException`. String map keys and
values always validate during binary parsing.

When validation is disabled for a field, a lazy field preserves the original bytes.
Accessing its value replaces malformed UTF-8 with U+FFFD in the decoded String but
leaves the stored bytes unchanged. Subsequent binary serialization still writes those
original bytes; JSON and text-format output use decoded values. See [binary string
UTF-8 validation](#binary-string-utf-8-validation).

Validation is performed by generated binary parsers, not by `LazyField.apply`. If you
construct a wrapper directly from a `ByteString`, it is not validated automatically.

Java conversions use byte-string accessors for singular and repeated string fields.
When converting to Java, `set<Name>Bytes`/`add<Name>Bytes` follow the target Java
schema's UTF-8 validation policy and can reject malformed input when validation is
enabled. Full Java protobuf can preserve malformed bytes when validation is disabled.
See [UTF-8 validation in
Java](https://protobuf.dev/reference/java/java-utf8-validation/).

Java map values have String-based accessors, so their conversion requires UTF-8
decoding/encoding. Converting a manually constructed lazy map value containing
malformed bytes to Java replaces those bytes with replacement characters.

### When to use lazy strings

Lazy strings are most useful when forwarding or modifying messages while reading only
a small fraction of their string fields. Avoiding UTF-8 decoding and re-encoding can
be particularly useful for non-ASCII text.

The benefit depends on how many string fields your application reads. Each lazy field
adds a wrapper allocation, and after decoding it retains both its bytes and its
String. Reading most fields, logging whole messages, or using messages as hash keys
can reduce the benefit and increase memory use. You can use the
[benchmarks](https://github.com/scalapb/ScalaPB/tree/master/benchmarks) to measure
the effect on your workload.

## Message-level custom type and boxing

In the previous section you saw how to customize the type generated for a
specific field. ScalaPB also lets you specify a custom type at the message
level. When `type` is set at the message level, that type is used for all the
fields that use that message. This eliminates the need to specify `type` on each field
of this type.

```protobuf
// duration.proto
syntax = "proto3";

package mytypes;

import "scalapb/scalapb.proto";

message Duration {
    option (scalapb.message).type = "mytypes.MyDurationClass";
    int32 seconds = 1;
}
```

In a Scala file define an implicit mapper:

```scala mdoc
import scalapb.TypeMapper
import mytypes.duration.Duration

case class MyDurationClass(seconds: Int)

object MyDurationClass {
    implicit val tm: TypeMapper[Duration, MyDurationClass] = TypeMapper[Duration, MyDurationClass] {
        d: Duration => MyDurationClass(d.seconds) } {
        m: MyDurationClass => Duration(m.seconds)
    }
}
```

Now, each time you reference `Duration` in a proto file, the generated field in Scala code
will be of type `MyDuration`:

```protobuf
syntax = "proto3";

package mytypes;

import "scalapb/scalapb.proto";
import "duration.proto";

message Usage {
    Duration dd = 1;           // will become dd: Option[MyDuration]
    repeated Duration ds = 2;  // will become ds: Seq[MyDuration]

    // You can eliminate the boxing of an optional field in an Option by using
    // no_box
    Duration dd_nobox = 3 [(scalapb.field).no_box = true];  // will become ddNoBox: MyDuration
}
```

If you do not want any instance of your message to be boxed (regardless if it
has a custom type), you can set `no_box` at the message-level:

```protobuf
// duration_nobox.proto
syntax = "proto3";

package mytypes;

import "scalapb/scalapb.proto";

message Duration {
    option (scalapb.message).type = "mytypes.MyDurationType";
    option (scalapb.message).no_box = true;  // do not wrap in Option
    int32 seconds = 1;
}
```

Then when this message is used, it will not be wrapped in an `Option`. If
`no_box` is specified at the field level, it overrides the value specified at
the message level.

## Custom types on maps

Since version 0.6.0 it is possible to customize the key and value types of
maps. Like the custom types described above you will need to have a `TypeMapper`
for the custom type.

Example:

```protobuf
message CustomMaps {
  // Will generate Map[String, com.thesamet.pb.Years]
  map<string, int32> string_to_year = 1 [
      (scalapb.field).value_type = "com.thesamet.pb.Years"];

  // Will generate Map[PersonId, Int]
  map<string, int32> person_to_int = 2 [
      (scalapb.field).key_type = "com.thesamet.pb.PersonId"];

  // Will generate Map[PersonId, com.thesamet.pb.Years]
  map<string, int32> person_to_year = 3 [
      (scalapb.field).key_type = "com.thesamet.pb.PersonId",
      (scalapb.field).value_type = "com.thesamet.pb.Years"];
}
```

Example: see `CustomMaps` in [maps.proto](https://github.com/scalapb/ScalaPB/blob/master/e2e-withjava/src/main/protobuf/maps.proto)

You can also customize the collection type used for a map. See the next
section for details.

## Custom collection types

By default, ScalaPB compiles repeated fields into a `Seq[T]`. When a message
is parsed from bytes, the default implementation instantiates a `Vector[T]`,
which is a subtype of `Seq[T]`.  You can instruct ScalaPB to use a different
collection type for one field by specifying the `collection_type` option. You
can also specify a `collection_type` for the entire proto file by specifying a
`collection_type` at the file-level.

If both are defined then the field-level setting wins.

Similar to `collection_type`, we have `map_type` for map types. By default,
ScalaPB generates `scala.collection.immutable.Map` for maps, and you can
customize it at the field level, or file-level by specifying a `map_type`
option.

`map_type` was introduced in ScalaPB 0.8.5.

```protobuf
import "scalapb/scalapb.proto";

option (scalapb.options) = {
  collection_type: "Set"
};

message CollTest {
    // Will generate Set[Int] due to file-level option.
    repeated int32  rep1 = 1;

    // Will generate an Array[String]
    repeated string rep2 = 2 [
      (scalapb.field).collection_type="Array"];

    // Will generate Seq[collection.immutable.Seq]
    repeated bool rep3 = 3 [
      (scalapb.field).collection_type="collection.immutable.Seq"];

    map<int32, string> my_map = 4 [
      (scalapb.field).map_type="collection.mutable.Map"];
}
```

Note on mutable collection: ScalaPB assumes that all data is immutable. For example, the result
of `serializedSize` is cached in a private field. When choosing mutable collections, you must be
careful not to mutate any collection after it has been passed to any message, or you might get some
surprising results!

Note: using `Array` is not supported along with Java conversions.

Note: Most Scala collections can be used with this feature. If you are trying
to implement your own collection type, it may be useful to check `MyVector`
and `MyMap`, the simplest custom collection that is compatible with ScalaPB:

- [MyVector.scala](https://github.com/scalapb/ScalaPB/blob/master/e2e-withjava/src/main/scala-2.13/com/thesamet/pb/MyVector.scala)
- [MyMap.scala](https://github.com/scalapb/ScalaPB/blob/master/e2e-withjava/src/main/scala-2.13/com/thesamet/pb/MyMap.scala)
- [collection_types.proto](https://github.com/scalapb/ScalaPB/blob/master/e2e-withjava/src/main/protobuf/collection_types.proto)

## Custom names

Sometimes it may be useful to manually specify the name of a field in the
generated code.  For example, if you have a field named `hash_code`, then the
camel-case version of it would be `hashCode`. Since that name would conflict with
the [`hashCode()` method](https://docs.oracle.com/javase/7/docs/api/java/lang/Object.html#hashCode())
we inherit from Java, ScalaPB issues an error. You can tell ScalaPB to use an
alternative name by using the `scala_name` option:

```protobuf
optional string hash_code = 1 [(scalapb.field).scala_name = "myHashCode"];
```

It is also possible to customize the Scala name of an enum value:

```protobuf
enum MyEnum {
  DEFAULT = 0;
  FOO = 1 [(scalapb.enum_value).scala_name = "Bar"];
}
```

The same customization can be applied to `oneof` fields:

```protobuf
oneof notify {
  option (scalapb.oneof).scala_name = "myNotify";

  string foo = 1;
  int32 bar = 2;
}
```

## Adding annotations

Since ScalaPB 0.6.3, you can add annotations to the generated case classes like this:

```protobuf
message BarMessage {
  option (scalapb.message).annotations = "@mypackage.CustomAnnotation";
  option (scalapb.message).annotations = "@mypackage.CustomAnnotation1";
  option (scalapb.message).annotations = "@mypackage.CustomAnnotation2";
}
```

In ScalaPB 0.7.0, you can add annotations to the companion object of a
message and to individual fields:

```protobuf
message BarMessage {
  option (scalapb.message).companion_annotations = "@mypackage.AnotherAnnotation2";

  optional string x = 1 [
      (scalapb.field).annotations = '@deprecated("Will be gone", "1.0")'
  ];
}
```


In ScalaPB 0.10.9, you can also add annotations to the auto generated unknownFields field:

```protobuf
message BarMessage {
  option (scalapb.message).unknown_field_annotations = "@annotation1";
}
```

In ScalaPB 0.11.4, you can also add annotations to the enum values and the `Unrecognized` case class:

```protobuf
enum BarEnum {
  option (scalapb.enum_options) = "@annotation"
}

enum BarEnum {
  // every value will have the annotation added.
  option (scalapb.enum_options).base_annotations = "@annotation1";
  // only known values (case objects) will have the annotation added.
  option (scalapb.enum_options).recognized_annotations = "@annotation2";
  // only the unrecognized case class will have the annotation added.
  option (scalapb.enum_options).unrecognized_annotations = "@annotation3";
  // only this value (case object) will have the annotation added.
  BarValue = 1 [(scalapb.enum_value).annotations = "@annotation4"];
}
```

## Adding derives clause

In ScalaPB 0.11.14, it is possible to add a `derives` clause to generated messages and
sealed oneofs:

```protobuf
message Foo {
  option (scalapb.message).derives = "yourpkg.Show";
  ...
}}}

message Expr {
  option (scalapb.message).sealed_oneof_derives = "yourpkg.Show";
  oneof sealed_value {
    ...
  }
}
```

## Binary string UTF-8 validation

For proto2 and proto3 schemas, ScalaPB validates UTF-8 when parsing ordinary
binary `string` fields by default. To opt into the protobuf Java schema policy:

```protobuf
import "scalapb/scalapb.proto";
option (scalapb.options).use_schema_utf8_validation = true;
```

This option can also be inherited from package-scoped ScalaPB options. Set it to
`false` in a proto2 or proto3 file to retain strict validation. Regenerate your Scala
sources after changing the option; already-generated parsers are unaffected.

With the option enabled, proto2 strings validate when `java_string_check_utf8`
is true, and proto3 strings validate by default. For
[Editions schemas](editions.md#utf-8-validation), the generator always follows the
schema policy, regardless of this option. It uses the Java descriptor
`needsUtf8Check()` API to resolve inherited `features.utf8_validation` settings
and Java-specific overrides.

String map keys **and values always validate**, including in nonvalidating files.
Fields generated with [`lazy_utf8_string_fields`](#lazy-string-fields) follow
the same policy; nonvalidating lazy fields keep the original bytes.
The policy applies equally to singular, repeated, oneof, and custom-mapped strings.

Nonvalidating eager fields decode to Scala `String`, replacing malformed UTF-8 with
replacement characters. **The original malformed bytes are lost** before any
custom type mapper runs. Reserializing is not a byte-preserving round trip, and
replacement grouping can differ between JVM, JavaScript, and Native decoders.
Use a `bytes` field (wire-compatible with `string`) when you need to retain arbitrary
bytes, or enable [lazy string fields](#lazy-string-fields) to preserve the bytes of
nonvalidating string fields. Accessing a lazy field does not discard its stored bytes.
Valid Unicode is unaffected by this option.

This option controls generated binary message parsers. It does not change text
format parsing, JSON support, serialization, or extension accessors (which decode
strings from their stored unknown-field bytes). For the upstream Java policy and
its string-only versus dual representation distinction, see
[UTF-8 Validation in Java](https://protobuf.dev/reference/java/java-utf8-validation/).

JavaScript and Native require `protobuf-runtime-scala` 0.9.0 or newer for strict
malformed-input rejection (included by this release). The 0.9.0 upgrade also makes
the deprecated `ByteString.bytes` return a copy rather than exposing its backing
array; use `toByteArray()`. See the runtime's
[0.9.0 release notes](https://github.com/scalapb/protobuf-scala-runtime/blob/v0.9.0/RELEASE_NOTES.md)
for the stable-path source incompatibility and other validation fixes.
