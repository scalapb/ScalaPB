package scalapb

import com.google.protobuf.CodedInputStream

private[scalapb] object LiteParserPlatform {
  def takeRecursionLimit(input: CodedInputStream): Int = {
    // Count nesting already entered through protobuf-java before reserving a ScalaPB level.
    input.checkRecursionLimit()
    input.setRecursionLimit(0)
  }
}
