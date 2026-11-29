package scalapb.compiler

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class VisibilityAnnotationsSpec extends AnyFlatSpec with Matchers with ProtocInvocationHelper {
  "Visibility annotations" should "apply package options to third-party enums and file objects" in {
    val files = generateFileSet(
      Seq(
        "package.proto" -> """
                             |syntax = "proto3";
                             |package vendor;
                             |import "scalapb/scalapb.proto";
                             |option (scalapb.options) = {
                             |  scope: PACKAGE
                             |  package_name: "example.internal"
                             |  object_annotations: "@FileAnnotation"
                             |  object_annotations: "private[internal]"
                             |  aux_enum_options: [{
                             |    target: "*"
                             |    options: {
                             |      base_annotations: "private[internal]"
                             |      companion_annotations: "@EnumAnnotation"
                             |      companion_annotations: "private[internal]"
                             |    }
                             |  }]
                             |};
                             |""".stripMargin,
        "models.proto" -> """
                            |syntax = "proto3";
                            |package vendor.child;
                            |enum Kind { UNKNOWN = 0; }
                            |message Model {
                            |  enum Nested { UNKNOWN = 0; }
                            |  Kind kind = 1;
                            |}
                            |""".stripMargin,
        "public.proto" -> """
                            |syntax = "proto3";
                            |package unrelated;
                            |enum PublicKind { UNKNOWN = 0; }
                            |""".stripMargin
      )
    )
    for (scala3Sources <- Seq(false, true); singleFile <- Seq(false, true)) {
      val params    = GeneratorParams(scala3Sources = scala3Sources)
      val implicits =
        new DescriptorImplicits(params, files, SecondaryOutputProvider.empty)
      val generator                      = new ProtobufGenerator(params, implicits)
      def generate(name: String): String = {
        val file    = files.find(_.getName == name).get
        val sources =
          if (singleFile) generator.generateSingleScalaFileForFileDescriptor(file)
          else generator.generateMultipleScalaFilesForFileDescriptor(file)
        sources.map(_.getContent).mkString("\n")
      }
      val models = generate("models.proto")
      models must include("@EnumAnnotation\nprivate[internal]\nobject Kind extends")
      models must include("  @EnumAnnotation\n  private[internal]\n  object Nested extends")
      models must include("@FileAnnotation\nprivate[internal]\nobject ModelsProto extends")
      val public = generate("public.proto")
      public must include("object PublicKind extends")
      public must include("object PublicProto extends")
      public must not include "private[internal]"
      public must not include "@EnumAnnotation"
      public must not include "@FileAnnotation"
    }
  }

  it should "merge local annotations after inherited annotations and preserve deprecation" in {
    val files = generateFileSet(
      Seq(
        "package.proto" -> """
                             |syntax = "proto3";
                             |package example;
                             |import "scalapb/scalapb.proto";
                             |option (scalapb.options) = {
                             |  scope: PACKAGE
                             |  object_annotations: "@InheritedFile"
                             |  aux_enum_options: [{
                             |    target: "*"
                             |    options: { companion_annotations: "@InheritedEnum" }
                             |  }]
                             |};
                             |""".stripMargin,
        "local.proto" -> """
                           |syntax = "proto3";
                           |package example;
                           |import "scalapb/scalapb.proto";
                           |option (scalapb.options).object_annotations = "@LocalFile";
                           |enum Kind {
                           |  option deprecated = true;
                           |  option (scalapb.enum_options).companion_annotations = "@LocalEnum";
                           |  UNKNOWN = 0;
                           |}
                           |""".stripMargin
      )
    )
    val params    = GeneratorParams()
    val implicits = new DescriptorImplicits(params, files, SecondaryOutputProvider.empty)
    val generated = new ProtobufGenerator(params, implicits)
      .generateMultipleScalaFilesForFileDescriptor(files.find(_.getName == "local.proto").get)
      .map(_.getContent)
      .mkString("\n")
    generated must include(
      s"${ProtobufGenerator.deprecatedAnnotation}\n@InheritedEnum\n@LocalEnum\nobject Kind extends"
    )
    generated must include("@InheritedFile\n@LocalFile\nobject LocalProto extends")
  }
}
