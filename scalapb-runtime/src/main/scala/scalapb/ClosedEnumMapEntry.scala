package scalapb

import com.google.protobuf.{ByteString, CodedInputStream, InvalidProtocolBufferException}

/** Wire inspection used by generated closed-enum map parsers before applying type mappers. */
object ClosedEnumMapEntry {
  def isUnknown[A <: GeneratedEnum](
      bytes: ByteString,
      companion: GeneratedEnumCompanion[A],
      validateKeyUtf8: Boolean
  ): Boolean = isUnknown(bytes.newCodedInput(), companion, validateKeyUtf8)

  def inputFor(bytes: ByteString, parent: CodedInputStream): CodedInputStream = {
    parent.checkRecursionLimit()
    val input = bytes.newCodedInput()
    val _     = input.setRecursionLimit(LiteParser.recursionLimit(parent) - 1)
    input
  }

  def isUnknown[A <: GeneratedEnum](
      input: CodedInputStream,
      companion: GeneratedEnumCompanion[A],
      validateKeyUtf8: Boolean
  ): Boolean = {
    var value = 0 // Map enum values always have a zero-valued default.
    while (!input.isAtEnd) {
      val tag = input.readTag()
      if (tag == 16) value = input.readEnum()
      else if (tag == 10 && validateKeyUtf8) { val _ = input.readStringRequireUtf8() }
      else if (!input.skipField(tag))
        throw new InvalidProtocolBufferException("Unexpected end-group in map entry.")
    }
    companion.fromValue(value).isUnrecognized
  }
}
