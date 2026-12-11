package scalapb

import java.io.InputStream

import com.google.protobuf.{
  ByteString,
  CodedOutputStream,
  CodedInputStream,
  InvalidProtocolBufferException
}

object LiteParser {

  def readGroup[A <: GeneratedMessage](input: CodedInputStream, fieldNumber: Int)(implicit
      cmp: GeneratedMessageCompanion[A]
  ): A = readEmbeddedGroup(input, fieldNumber)(cmp.parseFrom(input))

  def readGroup[A <: GeneratedMessage](input: CodedInputStream, fieldNumber: Int, message: A)(
      implicit cmp: GeneratedMessageCompanion[A]
  ): A = readEmbeddedGroup(input, fieldNumber)(cmp.merge(message, input))

  private def readEmbeddedGroup[A](input: CodedInputStream, fieldNumber: Int)(parse: => A): A =
    withRecursionLimit(input) {
      val result = parse
      input.checkLastTagWas((fieldNumber << 3) | WireType.WIRETYPE_END_GROUP)
      result
    }

  private[scalapb] def recursionLimit(input: CodedInputStream): Int = {
    val limit = input.setRecursionLimit(0)
    val _     = input.setRecursionLimit(limit)
    limit
  }

  private[scalapb] def withRecursionLimit[A](input: CodedInputStream)(parse: => A): A = {
    input.checkRecursionLimit()
    val previousLimit = input.setRecursionLimit(0)
    try {
      // Reserve a level for ScalaPB while retaining any nesting tracked by the input itself.
      val _ = input.setRecursionLimit(previousLimit - 1)
      parse
    } finally {
      val _ = input.setRecursionLimit(previousLimit)
    }
  }

  /** Builds required-field diagnostics only after parsing has failed. Mask bits follow declaration
    * order among required fields, exactly as in the generated parser.
    */
  def missingRequiredFields(
      descriptor: scalapb.descriptors.Descriptor,
      missingBits: Array[Long]
  ): InvalidProtocolBufferException = {
    val missing = Vector.newBuilder[String]
    var index   = 0
    descriptor.fields.foreach { field =>
      val options = field.getOptions
        .extension(scalapb.options.ScalapbProto.field)
        .getOrElse(scalapb.options.FieldOptions.defaultInstance)
      if (field.isRequired || options.getRequired) {
        if ((missingBits(index / 64) & (1L << (index % 64))) != 0L)
          missing += (if (options.getScalaName.nonEmpty) options.getScalaName else field.name)
        index += 1
      }
    }
    new InvalidProtocolBufferException(
      "Message missing required fields: " + missing.result().mkString(", ")
    )
  }

  def readMessage[A <: GeneratedMessage](input: CodedInputStream, message: A)(implicit
      cmp: GeneratedMessageCompanion[A]
  ): A = readEmbeddedMessage(input)(cmp.merge(message, input))

  def readMessage[A <: GeneratedMessage](input: CodedInputStream)(implicit
      cmp: GeneratedMessageCompanion[A]
  ): A = readEmbeddedMessage(input)(cmp.parseFrom(input))

  private def readEmbeddedMessage[A](input: CodedInputStream)(parse: => A): A =
    withRecursionLimit(input) {
      val length = input.readRawVarint32()
      readDelimitedMessage(input, length)(parse)
    }

  private def checkFrameSize(size: Int, maxFrameSize: Int): Unit = {
    if (size < 0)
      throw new InvalidProtocolBufferException("Encountered a negative frame size.")
    if (size > maxFrameSize)
      throw new InvalidProtocolBufferException("Frame size exceeds the configured maximum.")
  }

  private def readDelimitedMessage[A](input: CodedInputStream, size: Int)(parse: => A): A = {
    checkFrameSize(size, Int.MaxValue)
    val oldLimit = input.pushLimit(size)
    try {
      val result = parse
      input.checkLastTagWas(0)
      if (input.getBytesUntilLimit != 0)
        throw new InvalidProtocolBufferException(
          "Delimited message did not consume its entire frame."
        )
      result
    } finally input.popLimit(oldLimit)
  }

  def parseDelimitedFrom[A <: GeneratedMessage](
      input: InputStream
  )(implicit cmp: GeneratedMessageCompanion[A]): Option[A] =
    parseDelimitedFrom(input, Int.MaxValue)

  /** Parses one frame, rejecting lengths greater than maxFrameSize before reading its body. A clean
    * EOF before the length prefix returns None; incomplete frames throw.
    */
  def parseDelimitedFrom[A <: GeneratedMessage](
      input: InputStream,
      maxFrameSize: Int
  )(implicit cmp: GeneratedMessageCompanion[A]): Option[A] = {
    require(maxFrameSize >= 0, "maxFrameSize must be non-negative")
    val b = input.read()
    if (b < 0) None
    else {
      val size = CodedInputStream.readRawVarint32(b, input)
      checkFrameSize(size, maxFrameSize)
      val codedInput = CodedInputStream.newInstance(new LimitedInputStream(input, size))
      Some(readDelimitedMessage(codedInput, size)(cmp.parseFrom(codedInput)))
    }
  }

  def parseDelimitedFrom[A <: GeneratedMessage](
      input: CodedInputStream
  )(implicit cmp: GeneratedMessageCompanion[A]): Option[A] =
    parseDelimitedFrom(input, Int.MaxValue)

  /** Parses one frame with a per-frame byte limit, independent of the stream's size limit. On
    * failure the previous pushed limit is restored, but the input position is not rolled back.
    */
  def parseDelimitedFrom[A <: GeneratedMessage](
      input: CodedInputStream,
      maxFrameSize: Int
  )(implicit cmp: GeneratedMessageCompanion[A]): Option[A] = {
    require(maxFrameSize >= 0, "maxFrameSize must be non-negative")
    if (input.isAtEnd) None
    else {
      val size = input.readRawVarint32()
      checkFrameSize(size, maxFrameSize)
      Some(readDelimitedMessage(input, size)(cmp.parseFrom(input)))
    }
  }

  /** Reads a length-delimited string field as raw bytes, rejecting malformed UTF-8. Used by
    * generated parsers for lazy string fields.
    */
  def readUtf8Bytes(input: CodedInputStream): ByteString = {
    val bytes = input.readBytes()
    if (!bytes.isValidUtf8())
      throw new InvalidProtocolBufferException("Protocol message had invalid UTF-8.")
    bytes
  }

  @inline
  def preferredCodedOutputStreamBufferSize(dataLength: Int) =
    (dataLength max 1) min CodedOutputStream.DEFAULT_BUFFER_SIZE
}
