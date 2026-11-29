---
sidebar_label: "Introduction"
slug: "/"
title: "ScalaPB: Scala Protocol Buffer Compiler"
---

ScalaPB is a protocol buffer compiler (`protoc`) plugin for Scala. It will
generate Scala case classes, parsers and serializers for your protocol
buffers.

ScalaPB is hosted on [GitHub](https://github.com/scalapb/ScalaPB).

## Main features

* Built on top of Google's protocol buffer compiler to generate code from your protocol buffer definitions.

* Supports both proto2 and proto3.

* Nested updates are easy by using lenses:
```scala
val newOrder = order.update(_.creditCard.expirationYear := 2015)
```

* Generated case classes can co-exist alongside the Java-generated code (the
  class names will not clash). This allows gradual transition from Java to
  Scala.

* Can optionally generate conversion methods between the Java generated
  version of Protocol Buffers to the Scala generated version. This makes
  it possible to migrate your project gradually.

* Supports [oneof fields](generated-code.md#oneof-fields) and
  [sealed oneofs](sealed-oneofs.md).

* Supports [Scala 3](dotty.md) and [Scala.js](scala.js.md).

* Supports [gRPC](grpc.md).

* Integrates with [Spark](sparksql.md).

* Supports [converting to and from JSON](json.md).

* Supports [user-defined options](user_defined_options.md).

## Getting started

Start with [installation](installation.md), then follow the
[tutorial](getting-started.md) to generate and use your first messages.
