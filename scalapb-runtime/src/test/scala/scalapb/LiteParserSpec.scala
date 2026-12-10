package scalapb

import java.io.{ByteArrayInputStream, ByteArrayOutputStream}

import com.google.protobuf.{CodedInputStream, InvalidProtocolBufferException}
import com.google.protobuf.descriptor.DescriptorProto

class LiteParserSpec extends munit.FunSuite {
  private val leaf = DescriptorProto(name = Some("Leaf"))

  private def nested(depth: Int): DescriptorProto =
    (1 to depth).foldLeft(leaf) { (child, _) =>
      DescriptorProto(nestedType = Seq(child))
    }

  private def delimited(message: DescriptorProto): Array[Byte] = {
    val output = new ByteArrayOutputStream()
    message.writeDelimitedTo(output)
    output.toByteArray
  }

  test("embedded messages honor the configured limit and restore it for siblings") {
    val child   = nested(1)
    val message = DescriptorProto(nestedType = Seq(child, child))
    val bytes   = message.toByteArray

    for (
      input <- Seq(
        CodedInputStream.newInstance(bytes),
        CodedInputStream.newInstance(new ByteArrayInputStream(bytes))
      )
    ) {
      input.setRecursionLimit(2)
      assertEquals(DescriptorProto.parseFrom(input), message)
      assertEquals(input.setRecursionLimit(2), 2)
    }

    val input = CodedInputStream.newInstance(bytes)
    input.setRecursionLimit(1)
    intercept[InvalidProtocolBufferException](DescriptorProto.parseFrom(input))
    assertEquals(input.setRecursionLimit(1), 1)
    assertEquals(input.getBytesUntilLimit, bytes.length - input.getTotalBytesRead())
  }

  test("embedded messages honor the default recursion limit") {
    val boundary = nested(100)
    assertEquals(DescriptorProto.parseFrom(boundary.toByteArray), boundary)
    intercept[InvalidProtocolBufferException](DescriptorProto.parseFrom(nested(101).toByteArray))
  }

  test("merging into an existing embedded message honors the remaining limit") {
    val bytes = delimited(nested(1))
    val input = CodedInputStream.newInstance(bytes)
    input.setRecursionLimit(1)
    intercept[InvalidProtocolBufferException](LiteParser.readMessage(input, leaf))
    assertEquals(input.setRecursionLimit(1), 1)
  }

  test("reparsing a merged message preserves a caller-supplied limit") {
    val message = nested(101)
    val input   = CodedInputStream.newInstance(delimited(message))
    input.setRecursionLimit(102)
    assertEquals(LiteParser.readMessage(input, leaf), message.withName(leaf.getName))
  }

  test("delimited framing leaves the budget available for embedded messages") {
    val message = nested(1)
    val frame   = delimited(message)
    val input   = CodedInputStream.newInstance(frame ++ frame)
    input.setRecursionLimit(1)
    assertEquals(DescriptorProto.parseDelimitedFrom(input), Some(message))
    assertEquals(DescriptorProto.parseDelimitedFrom(input), Some(message))
    assertEquals(DescriptorProto.parseDelimitedFrom(input), None)
  }
}
