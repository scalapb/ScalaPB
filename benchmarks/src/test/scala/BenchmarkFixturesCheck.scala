package scalapb.perf

/** Run with Test/runMain scalapb.perf.BenchmarkFixturesCheck. */
object BenchmarkFixturesCheck {
  def main(args: Array[String]): Unit = {
    def sameBytes(expected: Array[Byte], actual: Array[Byte]): Unit =
      assert(java.util.Arrays.equals(expected, actual))

    val ascii = TestCases.makeLargeNestedStringMessageScala.toByteArray
    sameBytes(ascii, TestCases.makeLazyFieldsStringMessageScala.toByteArray)
    sameBytes(ascii, TestCases.makeLazyFieldsNoValidationScala.toByteArray)
    sameBytes(
      ascii,
      Protos.LargeNestedStringMessage
        .parseFrom(TestCases.makeLargeNestedStringMessageScala.toByteArray)
        .toByteArray
    )
    sameBytes(
      ascii,
      Protos.LazyFieldsStringMessage
        .parseFrom(TestCases.makeLazyFieldsStringMessageScala.toByteArray)
        .toByteArray
    )
    sameBytes(
      ascii,
      ProtosNoValidation.LazyFieldsNoValidation
        .parseFrom(TestCases.makeLazyFieldsNoValidationScala.toByteArray)
        .toByteArray
    )

    val nonAscii = TestCases.makeLargeNestedStringMessageNonAsciiScala.toByteArray
    sameBytes(nonAscii, TestCases.makeLazyFieldsNonAsciiScala.toByteArray)
    sameBytes(
      nonAscii,
      Protos.LargeNestedStringMessageNonAscii
        .parseFrom(TestCases.makeLargeNestedStringMessageNonAsciiScala.toByteArray)
        .toByteArray
    )
    sameBytes(
      nonAscii,
      Protos.LazyFieldsNonAscii
        .parseFrom(TestCases.makeLazyFieldsNonAsciiScala.toByteArray)
        .toByteArray
    )

    // Unrelated fixture generation must not change the comparison payloads.
    TestCases.makeLargeStringMessageScala
    TestCases.makeLargeByteMessageScala
    sameBytes(ascii, TestCases.makeLargeNestedStringMessageScala.toByteArray)
    sameBytes(nonAscii, TestCases.makeLargeNestedStringMessageNonAsciiScala.toByteArray)
    println("Benchmark fixture byte equality checks passed")
  }
}
