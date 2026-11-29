package scalapb.perf

import org.openjdk.jmh.annotations.{Param, Scope, State}

@State(Scope.Thread)
class EnumTest
    extends ProtobufBenchmark[protos.Enum, Protos.Enum](
      protos.Enum,
      Protos.Enum.parser()
    ) {
  def sample: protos.Enum = TestCases.makeEnumScala
}

@State(Scope.Thread)
class EnumVectorTest
    extends ProtobufBenchmark[protos.EnumVector, Protos.EnumVector](
      protos.EnumVector,
      Protos.EnumVector.parser()
    ) {
  @Param(Array("0", "1", "100", "10000"))
  var size: Int = _

  def sample: protos.EnumVector = TestCases.makeEnumVectorScala(size)
}

@State(Scope.Thread)
class IntVectorTest
    extends ProtobufBenchmark[protos.IntVector, Protos.IntVector](
      protos.IntVector,
      Protos.IntVector.parser()
    ) {
  @Param(Array("0", "1", "100", "10000"))
  var size: Int = _

  def sample: protos.IntVector = TestCases.makeIntVectorScala(size)
}

@State(Scope.Thread)
class MessageContainerTest
    extends ProtobufBenchmark[protos.MessageContainer, Protos.MessageContainer](
      protos.MessageContainer,
      Protos.MessageContainer.parser()
    ) {
  def sample: protos.MessageContainer = TestCases.makeMessageContainerScala
}

@State(Scope.Thread)
class SimpleMessageTest
    extends ProtobufBenchmark[protos.SimpleMessage, Protos.SimpleMessage](
      protos.SimpleMessage,
      Protos.SimpleMessage.parser()
    ) {
  def sample: protos.SimpleMessage = TestCases.makeSimpleMessageScala
}

@State(Scope.Thread)
class StringMessageTest
    extends ProtobufBenchmark[protos.StringMessage, Protos.StringMessage](
      protos.StringMessage,
      Protos.StringMessage.parser()
    ) {
  def sample: protos.StringMessage = TestCases.makeStringMessageScala
}

@State(Scope.Thread)
class LargeStringMessageTest
    extends ProtobufBenchmark[protos.LargeStringMessage, Protos.LargeStringMessage](
      protos.LargeStringMessage,
      Protos.LargeStringMessage.parser()
    ) {
  def sample: protos.LargeStringMessage = TestCases.makeLargeStringMessageScala
}

@State(Scope.Thread)
class LargeNestedStringMessageTest
    extends ProtobufBenchmark[protos.LargeNestedStringMessage, Protos.LargeNestedStringMessage](
      protos.LargeNestedStringMessage,
      Protos.LargeNestedStringMessage.parser()
    ) {
  def sample: protos.LargeNestedStringMessage = TestCases.makeLargeNestedStringMessageScala
}

@State(Scope.Thread)
class LargeNestedStringMessageNonAsciiTest
    extends ProtobufBenchmark[
      protos.LargeNestedStringMessageNonAscii,
      Protos.LargeNestedStringMessageNonAscii
    ](
      protos.LargeNestedStringMessageNonAscii,
      Protos.LargeNestedStringMessageNonAscii.parser()
    ) {
  def sample: protos.LargeNestedStringMessageNonAscii =
    TestCases.makeLargeNestedStringMessageNonAsciiScala
}

@State(Scope.Thread)
class LargeByteMessageTest
    extends ProtobufBenchmark[protos.LargeByteMessage, Protos.LargeByteMessage](
      protos.LargeByteMessage,
      Protos.LargeByteMessage.parser()
    ) {
  def sample: protos.LargeByteMessage = TestCases.makeLargeByteMessageScala
}

@State(Scope.Thread)
class LazyFieldsStringMessageTest
    extends ProtobufBenchmark[protos.LazyFieldsStringMessage, Protos.LazyFieldsStringMessage](
      protos.LazyFieldsStringMessage,
      Protos.LazyFieldsStringMessage.parser()
    ) {
  def sample: protos.LazyFieldsStringMessage = TestCases.makeLazyFieldsStringMessageScala
}

@State(Scope.Thread)
class LazyFieldsNoValidationTest
    extends ProtobufBenchmark[
      protos.LazyFieldsNoValidation,
      ProtosNoValidation.LazyFieldsNoValidation
    ](
      protos.LazyFieldsNoValidation,
      ProtosNoValidation.LazyFieldsNoValidation.parser()
    ) {
  def sample: protos.LazyFieldsNoValidation = TestCases.makeLazyFieldsNoValidationScala
}

@State(Scope.Thread)
class LazyFieldsNonAsciiTest
    extends ProtobufBenchmark[protos.LazyFieldsNonAscii, Protos.LazyFieldsNonAscii](
      protos.LazyFieldsNonAscii,
      Protos.LazyFieldsNonAscii.parser()
    ) {
  def sample: protos.LazyFieldsNonAscii = TestCases.makeLazyFieldsNonAsciiScala
}
