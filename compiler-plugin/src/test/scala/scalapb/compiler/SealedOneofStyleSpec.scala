package scalapb.compiler

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class SealedOneofStyleSpec extends AnyFlatSpec with Matchers with ProtocInvocationHelper {
  private def schema(option: String, body: String): String =
    s"""syntax = "proto3";
       |import "scalapb/scalapb.proto";
       |message CaseA {}
       |message CaseB {}
       |message Choice {
       |  $option
       |  $body
       |}
       |""".stripMargin

  private def setting(style: String): String =
    if (style.isEmpty) "" else s"option (scalapb.message).sealed_oneof_style = $style;"

  for {
    style <- Seq("", "INFER", "WITH_EMPTY", "OPTIONAL")
    name  <- Seq("kind", "sealed_value", "sealed_value_optional")
  } {
    "sealed_oneof_style" should s"resolve '$style' with oneof '$name'" in {
      val files = generateFileSet(
        Seq("test.proto" -> schema(setting(style), s"oneof $name { CaseA a = 1; CaseB b = 2; }"))
      )
      val implicits = new DescriptorImplicits(
        new GeneratorParams(),
        files,
        SecondaryOutputProvider.empty
      )
      import implicits._
      new ProtoValidation(implicits).validateFiles(files)
      val message  = files.find(_.getName == "test.proto").get.findMessageTypeByName("Choice")
      val expected = style match {
        case "WITH_EMPTY" => Some(SealedOneofStyle.Default)
        case "OPTIONAL"   => Some(SealedOneofStyle.Optional)
        case _            =>
          name match {
            case "sealed_value"          => Some(SealedOneofStyle.Default)
            case "sealed_value_optional" => Some(SealedOneofStyle.Optional)
            case _                       => None
          }
      }
      message.isSealedOneofType must be(expected.isDefined)
      expected.foreach(message.sealedOneofStyle must be(_))
    }
  }

  for {
    style         <- Seq("WITH_EMPTY", "OPTIONAL")
    (body, error) <- Seq(
      ""                                                                -> "exactly one real oneof",
      "optional int32 value = 1;"                                       -> "exactly one real oneof",
      "oneof first { CaseA a = 1; } oneof second { CaseB b = 2; }"      -> "single oneof",
      "oneof kind { CaseA a = 1; } int32 extra = 2;"                    -> "single oneof",
      "oneof kind { CaseA a = 1; } optional int32 extra = 2;"           -> "single oneof",
      "oneof kind { int32 a = 1; }"                                     -> "message types",
      "oneof kind { CaseA a = 1; CaseA b = 2; }"                        -> "distinct message type",
      "oneof kind { CaseA a = 1; } message Nested {}"                   -> "nested messages",
      "oneof kind { CaseA a = 1; } enum Nested { ZERO = 0; }"           -> "nested enums",
      "oneof kind { CaseA a = 1 [(scalapb.field).type = \"Custom\"]; }" -> "custom types"
    )
  } {
    it should s"reject $style with '$body'" in {
      val files     = generateFileSet(Seq("test.proto" -> schema(setting(style), body)))
      val implicits = new DescriptorImplicits(
        new GeneratorParams(),
        files,
        SecondaryOutputProvider.empty
      )
      intercept[GeneratorException] {
        new ProtoValidation(implicits).validateFiles(files)
      }.message must include(error)
    }
  }
}
