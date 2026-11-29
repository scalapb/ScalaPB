package scalapb

import com.google.protobuf.descriptor.{DescriptorProto, FieldDescriptorProto, FileDescriptorProto}
import com.google.protobuf.descriptor.FieldDescriptorProto.{Label, Type}
import munit.FunSuite
import scalapb.descriptors.FileDescriptor
import scalapb.options.{FieldOptions, ScalapbProto}

class RequiredFieldDiagnosticsSpec extends FunSuite {
  test("required-bit ordering ignores interleaved optional, repeated and group fields") {
    for (count <- Seq(0, 1, 63, 64, 65, 127, 128, 129)) {
      val fields = (0 until count).flatMap { i =>
        val base = FieldDescriptorProto(
          name = Some(s"field_$i"),
          number = Some(1000 - i * 4),
          `type` = Some(Type.TYPE_INT32),
          label = Some(Label.LABEL_OPTIONAL)
        )
        val required =
          if (i % 2 == 0) base.withLabel(Label.LABEL_REQUIRED)
          else
            base.withOptions(
              com.google.protobuf.descriptor
                .FieldOptions()
                .withExtension(
                  ScalapbProto.field
                )(
                  Some(FieldOptions(required = Some(true), scalaName = Some(s"renamed$i")))
                )
            )
        Seq(
          base.withName(s"optional_$i").withNumber(base.getNumber - 1),
          required,
          base
            .withName(s"repeated_$i")
            .withNumber(base.getNumber - 2)
            .withLabel(Label.LABEL_REPEATED),
          base
            .withName(s"group_$i")
            .withNumber(base.getNumber - 3)
            .withLabel(Label.LABEL_OPTIONAL)
            .withType(Type.TYPE_GROUP)
            .withTypeName(".M.Group")
        )
      }
      val descriptor = FileDescriptor
        .buildFrom(
          FileDescriptorProto(
            name = Some("diagnostics.proto"),
            syntax = Some("proto2"),
            messageType = Seq(
              DescriptorProto(
                name = Some("M"),
                field = fields,
                nestedType = Seq(DescriptorProto(name = Some("Group")))
              )
            )
          ),
          Nil
        )
        .messages
        .head
      val masks = new Array[Long]((count + 63) / 64)
      assertEquals(
        LiteParser.missingRequiredFields(descriptor, masks).getMessage,
        "Message missing required fields: "
      )
      for (i <- 0 until count) {
        masks(i / 64) |= 1L << (i % 64)
        val names = (0 to i).map(j => if (j % 2 == 0) s"field_$j" else s"renamed$j")
        assertEquals(
          LiteParser.missingRequiredFields(descriptor, masks).getMessage,
          "Message missing required fields: " + names.mkString(", ")
        )
      }
    }
  }
}
