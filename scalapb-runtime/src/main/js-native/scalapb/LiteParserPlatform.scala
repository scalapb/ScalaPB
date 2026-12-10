package scalapb

import com.google.protobuf.CodedInputStream

private[scalapb] object LiteParserPlatform {
  def takeRecursionLimit(input: CodedInputStream): Int =
    input.setRecursionLimit(0)
}
