package scalapb.compiler

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class DeprecatedFieldsSpec extends AnyFlatSpec with Matchers with ProtocInvocationHelper {
  "Deprecated fields" should "suppress internal warnings while keeping field and lens deprecations" in {
    val files = generateFileSet(
      Seq(
        "deprecated.proto" -> """
                              |syntax = "proto2";
                              |message DeprecatedFields {
                              |  optional int32 optional_value = 1 [deprecated = true];
                              |  required string required_value = 2 [deprecated = true];
                              |  repeated int32 repeated_value = 3 [deprecated = true];
                              |  map<string, int32> map_value = 4 [deprecated = true];
                              |  oneof choice {
                              |    int32 old_choice = 5 [deprecated = true];
                              |    string current_choice = 6;
                              |  }
                              |}
                              |message CurrentFields { optional int32 value = 1; }
                              |""".stripMargin
      )
    )
    for (scala3Sources <- Seq(false, true); javaConversions <- Seq(false, true)) {
      val params = GeneratorParams(scala3Sources = scala3Sources, javaConversions = javaConversions)
      val implicits = new DescriptorImplicits(params, files, SecondaryOutputProvider.empty)
      val generator = new ProtobufGenerator(params, implicits)
      val sources = generator.generateMultipleScalaFilesForFileDescriptor(files.head)
      val deprecated = sources.find(_.getName.endsWith("/DeprecatedFields.scala")).get.getContent
      val current = sources.find(_.getName.endsWith("/CurrentFields.scala")).get.getContent
      deprecated must include(ProtobufGenerator.ignoreDeprecatedAnnotation + "\nfinal case class")
      current must not include ProtobufGenerator.ignoreDeprecatedAnnotation
      for (name <- Seq("optionalValue", "optionalOptionalValue", "requiredValue", "repeatedValue", "mapValue", "oldChoice")) {
        deprecated must include(ProtobufGenerator.deprecatedAnnotation + s" def $name:")
      }
      deprecated must not include (ProtobufGenerator.deprecatedAnnotation + " def currentChoice:")
      if (javaConversions) {
        deprecated must include(ProtobufGenerator.ignoreDeprecatedAnnotation + "\n  def toJavaProto")
        deprecated must include(ProtobufGenerator.ignoreDeprecatedAnnotation + "\n  def fromJavaProto")
      }
    }
  }
}
