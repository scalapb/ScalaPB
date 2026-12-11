---
title: "Upgrade guide"
sidebar_label: "Upgrading"
---

## Before upgrading

Upgrade the code generator and runtime together. Check that integrations such as
[JSON](json.md), [Spark](sparksql.md), [validation](validation.md) and
[Common Protos](common-protos.md) support the ScalaPB release line you select.

Regenerate your Scala sources after changing the generator version. For managed
sources, run `sbt clean compile`. If you check generated sources into your project,
regenerate those files too.

The [changelog](https://github.com/scalapb/ScalaPB/blob/master/CHANGELOG.md)
lists changes for each release, including maintenance releases and prereleases.

## Migrating to ScalaPB 1.x

Use ScalaPB 1.0.0 for both generation and runtime. Regenerate all sources and
recompile their consumers. With sbt, use sbt-protoc 1.1.0 and follow the
[installation guide](installation.md) to align protoc and protobuf-java.

* **Scala 3 sources:** `scala3Sources = true` now generates Scala 3-only syntax,
  including named `given` definitions. This output no longer compiles on Scala 2
  with `-Xsource:3`. When cross-building, enable the option only for Scala 3.
  Imports of generated contextual instances may need `.given` or an explicit
  named import. See [Scala 3 settings](sbt-settings.md#scala-3-wildcard-syntax).
* **Lenses:** regenerate all sources and recompile dependent code. The generated
  lens base is now `scalapb.lenses.ObjectLens` on both Scala 2 and Scala 3. It is
  abstract; replace direct `new ObjectLens(lens)` calls with
  `new ObjectLens(lens) {}` or a named subclass.
* **Text format:** printing omits implicit scalar defaults and empty optional
  unboxed messages. Explicitly present defaults are preserved. If you compare
  text output in tests, review the expected output. See [text format](generated-code.md#ascii-representation).
* **Descriptors and unknown fields.** Recompile code that uses generated
  descriptor case classes such as `FeatureSet` and `FeatureSupport`. Update
  pattern matches for their new arities and for the fifth field in
  `UnknownFieldSet.Field`, which carries group data.
* **Proto3 extensions.** Singular proto3 extensions now have presence. Their
  generated Scala accessors return an `Option`.
* **Binary parsing.** Embedded messages and groups honor the configured input
  recursion limit. If an application sets a limit, check that it covers the
  depth of the valid messages it expects to read.
* **Editions:** follow the [Editions guide](editions.md) for supported versions,
  schema features and differences from legacy proto2 behavior.
* **JavaScript and Native:** the runtime's deprecated `ByteString.bytes` returns
  a copy. Use `toByteArray()`; code that needs a stable path should first assign
  the result to a local `val`.

## Migrating to ScalaPB 0.7.x

See the [legacy upgrade guide](legacy-upgrading.md#migrating-to-scalapb-07x)
for the move from `com.trueaccord.scalapb` to `com.thesamet.scalapb`.

## Migrating from sbt-scalapb to sbt-protoc

See the [legacy sbt plugin migration](legacy-upgrading.md#migrating-from-sbt-scalapb-to-sbt-protoc).
