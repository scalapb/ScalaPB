package scalapb

import java.io.InputStream

import com.google.protobuf.{CodedInputStream, CodedOutputStream, InvalidProtocolBufferException}

object LiteParser {
  def readMessage[A <: GeneratedMessage](input: CodedInputStream, message: A)(implicit
      cmp: GeneratedMessageCompanion[A]
  ): A = readMessage(input, parse = cmp.merge(message, input))

  def readMessage[A <: GeneratedMessage](input: CodedInputStream)(implicit
      cmp: GeneratedMessageCompanion[A]
  ): A = readMessage(input, parse = cmp.parseFrom(input))

  private def readMessage[A](input: CodedInputStream, parse: => A): A = {
    val length = input.readRawVarint32()
    // Lower the input's recursion limit for the duration of this embedded message.
    val previousLimit = LiteParserPlatform.takeRecursionLimit(input)
    try {
      if (previousLimit == 0)
        throw new InvalidProtocolBufferException("Protocol message had too many levels of nesting.")
      input.setRecursionLimit(previousLimit - 1)
      readFramedMessage(input, length)(parse)
    } finally {
      val _ = input.setRecursionLimit(previousLimit)
    }
  }

  private def readFramedMessage[A](input: CodedInputStream, length: Int)(parse: => A): A = {
    val oldLimit = input.pushLimit(length)
    try {
      val result = parse
      input.checkLastTagWas(0)
      result
    } finally input.popLimit(oldLimit)
  }

  def parseDelimitedFrom[A <: GeneratedMessage](
      input: InputStream
  )(implicit cmp: GeneratedMessageCompanion[A]): Option[A] = {
    val b = input.read()
    if (b < 0) None
    else {
      val size = CodedInputStream.readRawVarint32(b, input)
      Some(cmp.parseFrom(CodedInputStream.newInstance(new LimitedInputStream(input, size))))
    }
  }

  def parseDelimitedFrom[A <: GeneratedMessage](
      input: CodedInputStream
  )(implicit cmp: GeneratedMessageCompanion[A]): Option[A] = {
    if (input.isAtEnd) None
    else {
      val length = input.readRawVarint32()
      Some(readFramedMessage(input, length)(cmp.parseFrom(input)))
    }
  }

  @inline
  def preferredCodedOutputStreamBufferSize(dataLength: Int) =
    dataLength min CodedOutputStream.DEFAULT_BUFFER_SIZE
}
