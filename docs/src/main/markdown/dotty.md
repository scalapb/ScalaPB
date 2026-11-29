---
sidebar_label: "Scala 3"
title: "Using ScalaPB with Scala 3"
---

## Installing in SBT

Follow the [installation instructions](installation.md). The setup there selects
Scala 3 syntax when your project uses Scala 3, including when cross-building
with Scala 2.

In `build.sbt`, select your Scala version:

```scala
scalaVersion := "@scala3@"
```

For a Scala 3-only project, you can set `scala3Sources = true` directly in
`scalapb.gen`. See [Scala 3 generator settings](sbt-settings.md#scala-3-wildcard-syntax)
for details and the differences between ScalaPB 0.11.x and 1.x.

## Generated code

The generated code is designed to compile on supported Scala versions with the
default compiler settings. Additional settings may require generator options;
see the [Scala 3 troubleshooting guide](faq.md#why-does-scala-3-report--expected-but--found-in-generated-code).

When upgrading to ScalaPB 1.x, regenerate your sources and review the
[upgrade guide](upgrading.md).
