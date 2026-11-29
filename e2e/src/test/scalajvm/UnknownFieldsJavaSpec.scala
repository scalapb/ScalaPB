import com.google.protobuf.{ByteString, ExtensionRegistry, UnknownFieldSet => JavaFields}
import com.google.protobuf.descriptor.FileDescriptorProto
import com.thesamet.proto.e2e.{CustomOptions, JavaUnknownDiscard, JavaUnknownFields, MessageSet}
import com.thesamet.proto.e2e.custom_options.CustomOptionsProto.{messageC, optName}
import com.thesamet.proto.e2e.custom_options_use.FooMessage
import com.thesamet.proto.e2e.java_unknown_fields.{JavaExtensionMessage, JavaUnknownMessage}
import com.thesamet.proto.e2e.java_unknown_discard.JavaDiscardMessage
import com.thesamet.proto.e2e.message_set.LegacyMessageSet
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class UnknownFieldsJavaSpec extends AnyFlatSpec with Matchers {
  private val fields = JavaFields
    .newBuilder()
    .addField(
      500,
      JavaFields.Field
        .newBuilder()
        .addVarint(1L)
        .addVarint(-1L)
        .addFixed32(-1)
        .addFixed64(Long.MinValue)
        .addLengthDelimited(ByteString.copyFromUtf8("unknown"))
        .addGroup(JavaFields.newBuilder().mergeVarintField(501, 7).build())
        .build()
    )
    .build()

  "Java conversions" should "preserve all unknown wire types and nested messages in both directions" in {
    val child = JavaUnknownFields.JavaUnknownMessage
      .newBuilder()
      .setValue(17)
      .setUnknownFields(fields)
      .build()
    val javaValue  = child.toBuilder.setChild(child).build()
    val scalaValue = JavaUnknownMessage.fromJavaProto(javaValue)
    scalaValue.getValue must be(17)
    scalaValue.unknownFields must be(JavaUnknownMessage.parseFrom(child.toByteArray).unknownFields)
    scalaValue.getChild.unknownFields must be(scalaValue.unknownFields)
    JavaUnknownMessage.toJavaProto(scalaValue) must be(javaValue)
    JavaUnknownMessage.fromJavaProto(JavaUnknownMessage.toJavaProto(scalaValue)) must be(scalaValue)
  }

  it should "reuse immutable unknown byte payloads rather than serialize them" in {
    val bytes     = fields.getField(500).getLengthDelimitedList.get(0)
    val converted = scalapb.JavaUnknownFields.fromJava(fields)
    (converted.getField(500).get.lengthDelimited.head eq bytes) must be(true)
    (scalapb.JavaUnknownFields
      .toJava(converted)
      .getField(500)
      .getLengthDelimitedList
      .get(0) eq bytes) must be(true)
  }

  it should "keep registered extension values before unknown values with the same number" in {
    val javaValue = JavaUnknownFields.JavaExtensionMessage
      .newBuilder()
      .setValue(42)
      .setExtension(JavaUnknownFields.javaScalar, Int.box(123))
      .setUnknownFields(JavaFields.newBuilder().mergeVarintField(100, 456).build())
      .build()
    val converted = JavaExtensionMessage.fromJavaProto(javaValue)
    converted.unknownFields.getField(100).get.varint must be(Seq(123L, 456L))
    converted must be(JavaExtensionMessage.parseFrom(javaValue.toByteArray))
  }

  it should "keep packed registered values before unpacked unknown values" in {
    val javaValue = JavaUnknownFields.JavaExtensionMessage
      .newBuilder()
      .setValue(42)
      .addExtension(JavaUnknownFields.javaRepeated, Long.box(7L))
      .setUnknownFields(JavaFields.newBuilder().mergeVarintField(101, 18).build())
      .build()
    val converted = JavaExtensionMessage.fromJavaProto(javaValue)
    converted.unknownFields.toByteString must be(
      JavaExtensionMessage.parseFrom(javaValue.toByteArray).unknownFields.toByteString
    )
  }

  it should "respect disabled unknown-field preservation" in {
    val javaValue = JavaUnknownDiscard.JavaDiscardMessage
      .newBuilder()
      .setValue(9)
      .setUnknownFields(fields)
      .build()
    val scalaValue = JavaDiscardMessage.fromJavaProto(javaValue)
    scalaValue must be(JavaDiscardMessage(value = Some(9)))
    JavaDiscardMessage.toJavaProto(scalaValue).getUnknownFields must be(
      JavaFields.getDefaultInstance
    )
  }

  it should "retain registered and unregistered extensions alongside ordinary and unknown fields" in {
    val registry = ExtensionRegistry.newInstance()
    JavaUnknownFields.registerAllExtensions(registry)
    val javaValue = JavaUnknownFields.JavaExtensionMessage
      .newBuilder()
      .setValue(42)
      .setData(ByteString.copyFromUtf8("declared field"))
      .setUnknownFields(fields)
      .setExtension(JavaUnknownFields.javaScalar, Int.box(123))
      .addExtension(JavaUnknownFields.javaRepeated, Long.box(-7L))
      .addExtension(JavaUnknownFields.javaRepeated, Long.box(9L))
      .setExtension(
        JavaUnknownFields.javaMessage,
        JavaUnknownFields.JavaUnknownMessage
          .newBuilder()
          .setValue(5)
          .setUnknownFields(fields)
          .build()
      )
      .build()
    val expected = JavaExtensionMessage.parseFrom(javaValue.toByteArray)
    Seq(javaValue, JavaUnknownFields.JavaExtensionMessage.parseFrom(javaValue.toByteArray))
      .foreach { source =>
        val converted = JavaExtensionMessage.fromJavaProto(source)
        converted must be(expected)
        // Declared bytes and unknown bytes must not pass through serialization, even when
        // registered extensions are present in the same message.
        (converted.getData eq source.getData) must be(true)
        (converted.unknownFields.getField(500).get.lengthDelimited.head eq
          source.getUnknownFields.getField(500).getLengthDelimitedList.get(0)) must be(true)
        val back = JavaExtensionMessage.toJavaProto(converted)
        (back.getData eq converted.getData) must be(true)
        (back.getUnknownFields.getField(500).getLengthDelimitedList.get(0) eq
          converted.unknownFields.getField(500).get.lengthDelimited.head) must be(true)
        JavaUnknownFields.JavaExtensionMessage.parseFrom(back.toByteArray, registry) must be(
          javaValue
        )
      }
  }

  it should "preserve custom field options from descriptors with and without a Java registry" in {
    val registry = ExtensionRegistry.newInstance()
    CustomOptions.registerAllExtensions(registry)
    val bytes = FooMessage.scalaDescriptor.file.asProto.toByteArray
    Seq(
      com.google.protobuf.DescriptorProtos.FileDescriptorProto.parseFrom(bytes),
      com.google.protobuf.DescriptorProtos.FileDescriptorProto.parseFrom(bytes, registry)
    ).foreach { javaValue =>
      val converted = FileDescriptorProto.fromJavaProto(javaValue)
      val options   = converted.messageType
        .find(_.name.contains("FooMessage"))
        .get
        .field
        .find(_.name.contains("myField1"))
        .get
        .getOptions
      options.extension(messageC).get.c must be(Some("CCC"))
      options.extension(optName).get.firstName must be("John")
      FileDescriptorProto.fromJavaProto(FileDescriptorProto.toJavaProto(converted)) must be(
        converted
      )
    }
  }

  it should "preserve registered MessageSet extensions" in {
    val registry = ExtensionRegistry.newInstance()
    MessageSet.registerAllExtensions(registry)
    val javaValue = MessageSet.LegacyMessageSet
      .newBuilder()
      .setExtension(
        MessageSet.MessageSetPayload.payload,
        MessageSet.MessageSetPayload.newBuilder().setExtra(19).build()
      )
      .build()
    val converted = LegacyMessageSet.fromJavaProto(javaValue)
    converted must be(LegacyMessageSet.parseFrom(javaValue.toByteArray))
    MessageSet.LegacyMessageSet.parseFrom(
      LegacyMessageSet.toJavaProto(converted).toByteArray,
      registry
    ) must be(javaValue)
  }
}
