package scalapb

import java.io.ByteArrayOutputStream

import com.google.protobuf.{
  AbstractParser,
  CodedInputStream,
  Empty,
  ExtensionRegistryLite,
  InvalidProtocolBufferException
}
import com.google.protobuf.descriptor.DescriptorProto

class LiteParserJvmSpec extends munit.FunSuite {
  test("embedded messages share the limit with Java protobuf reads") {
    val message = DescriptorProto(nestedType = Seq(DescriptorProto(name = Some("Child"))))
    val output  = new ByteArrayOutputStream()
    message.writeDelimitedTo(output)
    val bytes  = output.toByteArray
    val parser = new AbstractParser[Empty] {
      override def parsePartialFrom(
          input: CodedInputStream,
          registry: ExtensionRegistryLite
      ): Empty = {
        assertEquals(DescriptorProto.parseFrom(input), message)
        Empty.getDefaultInstance
      }
    }
    val registry = ExtensionRegistryLite.getEmptyRegistry

    val allowed = CodedInputStream.newInstance(bytes)
    allowed.setRecursionLimit(2)
    assertEquals(allowed.readMessage(parser, registry), Empty.getDefaultInstance)

    val rejected = CodedInputStream.newInstance(bytes)
    rejected.setRecursionLimit(1)
    intercept[InvalidProtocolBufferException](rejected.readMessage(parser, registry))
  }
}
