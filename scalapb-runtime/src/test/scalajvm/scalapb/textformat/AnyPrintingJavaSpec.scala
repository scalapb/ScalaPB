package scalapb.textformat

import com.google.protobuf.{
  Any => JavaAny,
  Int32Value => JavaInt32Value,
  TypeRegistry => JavaRegistry
}
import com.google.protobuf.any.Any
import com.google.protobuf.wrappers.Int32Value
import munit.FunSuite
import scalapb.TextFormat

class AnyPrintingJavaSpec extends FunSuite {
  test("expanded Any printing matches Java's registered printer") {
    val registry    = TypeRegistry.empty.addMessage(Int32Value).addMessage(Any)
    val javaPrinter = com.google.protobuf.TextFormat
      .printer()
      .usingTypeRegistry(
        JavaRegistry
          .newBuilder()
          .add(JavaInt32Value.getDescriptor)
          .add(JavaAny.getDescriptor)
          .build()
      )
    val payload = Any.pack(Int32Value(42))
    for (
      message <- Seq(
        payload,
        Any.pack(Int32Value()),
        payload.withTypeUrl("example.com/custom/google.protobuf.Int32Value"),
        Any.pack(payload),
        payload.withTypeUrl("example.com/Unknown"),
        payload.withValue(com.google.protobuf.ByteString.copyFrom(Array[Byte](8)))
      )
    ) {
      assertEquals(
        TextFormat.printToString(message, registry, false),
        javaPrinter.printToString(JavaAny.parseFrom(message.toByteArray))
      )
    }
  }
}
