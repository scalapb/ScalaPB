---
title: "Sealed oneofs"
---

Sealed oneofs are a subset of oneofs for which ScalaPB generates idiomatic data types for.

## Example

```protobuf
message Expr {
    oneof sealed_value {
        Literal lit = 1;
        Add add = 2;
        Mul mul = 3;
    }
}

message Literal {
    int32 value = 1;
}

message Add {
    Expr left = 1;
    Expr right = 2;
}

message Mul {
    Expr left = 1;
    Expr right = 2;
}

message Program {
    repeated Expr exprs = 1;
}
```

Note that the name of the oneof name is `sealed_value`. This is what makes ScalaPB treat `Expr` as a sealed oneof and generate code similar to the following:

```scala
sealed trait Expr {
    def isEmpty: Boolean
    def isDefined: Boolean
    def asMessage: ExprMessage  // converts to the standard representation
}

object Expr {
    case object Empty extends Expr
}

case class Literal(value: Int) extends Expr with GeneratedMessage

case class Add(left: Expr, right: Expr) extends Expr with GeneratedMessage

case class Mul(left: Expr, right: Expr) extends Expr with GeneratedMessage

case class Programs(exprs: Seq[Expr]) extends GeneratedMessage

// Standard case class for the Expr message, containing the
// default style of the code that gets generated for oneofs.
case class ExprMessage(sealedValue: ExprMessage.SealedValue)
```

The above Scala representation of the protocol buffer is much nicer to work with than the default oneof representation, as there are no wrapper types around each individual case of the oneof. Also note that optional fields of type `Expr` are not boxed inside an `Option` since we have `Expr.Empty` that represents the empty case.

## Enabling sealed oneofs without renaming a oneof

Starting in ScalaPB 1.0.0, use the message-level `sealed_oneof_style` option to
keep an existing oneof name:

```protobuf
import "scalapb/scalapb.proto";

message Expr {
    option (scalapb.message).sealed_oneof_style = WITH_EMPTY;

    oneof kind {
        Literal lit = 1;
        Add add = 2;
        Mul mul = 3;
    }
}
```

With the case messages from the example above, this generates the same sealed
`Expr` hierarchy, including `Expr.Empty`. The underlying message uses the schema's
name: `ExprMessage(kind: ExprMessage.Kind)`, rather than
`ExprMessage(sealedValue: ExprMessage.SealedValue)`. The `ExprMessage` wrapper and
`asMessage` conversion still exist.

| Setting | Behavior |
| --- | --- |
| `INFER` (the default) | Enable sealed oneofs only for `sealed_value` or `sealed_value_optional`, using their existing styles. Other names remain ordinary oneofs. |
| `WITH_EMPTY` | Enable a sealed trait with an `Empty` case, regardless of the oneof name. Fields of this type use the trait directly. |
| `OPTIONAL` | Enable a sealed trait without an `Empty` case, regardless of the oneof name. Fields of this type use `Option[T]` (including elements of repeated fields and map values). |

Explicit `WITH_EMPTY` and `OPTIONAL` settings take precedence over special names.
For example, `OPTIONAL` on a message containing `oneof sealed_value` selects the
optional representation. Omitting the option, or explicitly setting `INFER`,
preserves existing generation behavior.

This is useful for schemas shared across languages: there is no need to rename
`kind`, `payload`, or `result` just to request a Scala representation. Adding this
option does not change protobuf field numbers or wire encoding. It **does change
the generated Scala API** for a previously ordinary oneof, so regenerate sources
and update Scala callers together. Other language generators can keep using the
original oneof names.

The option applies to one message at a time; there is no file-wide activation.
All the structural rules below still apply. In particular, adding the option to
an empty message, a message with multiple oneofs, or a scalar-valued oneof causes
a generation error; it does not silently fall back to an ordinary message.

## Sealed oneof rules

A sealed oneof is enabled by an explicit `WITH_EMPTY` or `OPTIONAL` style, or inferred from a oneof named `sealed_value` or `sealed_value_optional`. The message containing that oneof is denoted below as the *containing message*. The code generator checks the following rules for each sealed oneof. If any of these rules fail, then the code generator aborts.

1. The containing message must have exactly one real oneof (proto3 optional fields do not count as real oneofs).

2. No additional fields, including proto3 optional fields, may be defined outside that oneof. All alternatives must have distinct message types, rather than scalar or enum types.

3. No nested messages or enums are allowed to be defined in the containing message.

4. All of the oneof cases must be inside the same namespace as the containing message. That is, all messages must either be top-level or direct children of the same parent message.

5. All the oneof cases must defined in the same file as the sealed oneof.

6. A message type can appear in at most one sealed oneof.

7. Sealed oneofs and the fields within them can not be typemapped to custom
   types.

Some of the rules above are inherently required (for example, that the message types need to be distinct). Other rules, such as the one requesting that all involved messages need to be inside the same namespace, were added to make the implementation simpler. That particular rule helps ensuring that all the cases can be generated into a single Scala source file without changing too much the existing way the code generator works. It is possible that some of the rules will change over time, though most likely they are only going to become less restrictive so existing code does not break.

Currently, sealed oneofs are implemented as a custom type defined over the old-style container message. This implementation detail is exposed through `asMessage` which returns the underlying message representing the sealed oneof.  It is possible that in a future version, sealed oneofs would have a direct implementation, and therefore `asMessage` and its return type should be considered an experimental API.

## Optional sealed oneof

This is a variant of _Sealed oneof_, where the optionality is expressed differently.
The `Empty` case is not generated, but instead the sealed trait is put in other classes as `Option[_]`, not directly.
To create an optional sealed oneof, set `(scalapb.message).sealed_oneof_style = OPTIONAL` on the containing message, or use the legacy name `sealed_value_optional` as in the example below:

```protobuf
message Expr {
    oneof sealed_value_optional {
        Literal lit = 1;
        Add add = 2;
        Mul mul = 3;
    }
}
```

```scala
sealed trait Expr {
    def asMessage: ExprMessage  // converts to the standard representation
}

case class Literal(value: Int) extends Expr with GeneratedMessage

case class Add(left: Option[Expr], right: Option[Expr]) extends Expr with GeneratedMessage

case class Mul(left: Option[Expr], right: Option[Expr]) extends Expr with GeneratedMessage

case class Programs(exprs: Seq[Option[Expr]]) extends GeneratedMessage
```
