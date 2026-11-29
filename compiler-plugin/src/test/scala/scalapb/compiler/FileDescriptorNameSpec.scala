package scalapb.compiler

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class FileDescriptorNameSpec extends AnyFlatSpec with Matchers with ProtocInvocationHelper {
  "File descriptor objects" should "avoid generated message names" in {
    for (flatPackage <- Seq(false, true)) {
      val files = generateFileSet(
        Seq("option.proto" -> s"""syntax = "proto3";
                                 |package test;
                                 |import "scalapb/scalapb.proto";
                                 |option (scalapb.options).flat_package = $flatPackage;
                                 |message Option {}""".stripMargin)
      )
      val params    = GeneratorParams()
      val implicits = new DescriptorImplicits(params, files, SecondaryOutputProvider.empty)
      import implicits._

      val file = files.find(_.getName == "option.proto").get
      file.fileDescriptorObject.name must be("OptionProtoCompanion")
      val generated = new ProtobufGenerator(params, implicits)
        .generateMultipleScalaFilesForFileDescriptor(file)
      val prefix = if (flatPackage) "test/" else "test/option/"
      generated.map(_.getName).toSet must be(
        Set(prefix + "OptionProto.scala", prefix + "OptionProtoCompanion.scala")
      )
      generated.size must be(2)
      val message = generated.find(_.getName == prefix + "OptionProto.scala").get.getContent
      message must include("OptionProtoCompanion.scalaDescriptor")
    }
  }
}
