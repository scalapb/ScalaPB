package scalapb

import java.io.InputStream
import com.google.protobuf.conformance.conformance._
import scala.annotation.tailrec
import com.google.protobuf_test_messages.proto2.test_messages_proto2
import com.google.protobuf_test_messages.proto3.test_messages_proto3
import com.google.protobuf_test_messages.editions.proto2.test_messages_proto2_editions
import com.google.protobuf_test_messages.editions.proto3.test_messages_proto3_editions
import com.google.protobuf_test_messages.edition2023.test_messages_edition2023
import com.google.protobuf_test_messages.editions.test_messages_edition2026
import scala.util.Try
import scala.util.control.NonFatal
import scalapb._
import scalapb.json4s.JsonFormat

sealed trait ExitStatus

object ExitStatus {
  case object Finished               extends ExitStatus
  case class Error(error: Throwable) extends ExitStatus
}

object ConformanceScala {
  def main(args: Array[String]): Unit = {
    runTests()
  }

  private def readFromStdin(len: Int): Option[Array[Byte]] = {
    val buf       = new Array[Byte](len)
    var offset    = 0
    var remaining = len
    while (offset < len) {
      val read: Int = System.in.read(buf, offset, remaining)
      if (read == -1) {
        return None
      }
      offset += read
      remaining -= read
    }
    Some(buf)
  }

  def readLittleEndianIntFromStdin: Option[Int] = {
    readFromStdin(4).map { buf =>
      ((buf(0) & 0xff)
        | ((buf(1) & 0xff) << 8)
        | ((buf(2) & 0xff) << 16)
        | ((buf(3) & 0xff) << 24))
    }
  }

  def writeToStdout(b: Array[Byte]) = {
    System.out.write(b)
  }

  def writeLittleEndianIntToStdout(value: Int): Unit = {
    val buf = new Array[Byte](4)
    buf(0) = value.toByte
    buf(1) = (value >> 8).toByte
    buf(2) = (value >> 16).toByte
    buf(3) = (value >> 24).toByte
    writeToStdout(buf)
  }

  val typeRegistry = scalapb.json4s.TypeRegistry.default
    .addMessage[test_messages_proto2.TestAllTypesProto2]
    .addMessage[test_messages_proto3.TestAllTypesProto3]
    .addMessage[test_messages_proto2_editions.TestAllTypesProto2]
    .addMessage[test_messages_proto3_editions.TestAllTypesProto3]
    .addMessage[test_messages_edition2023.TestAllTypesEdition2023]
    .addMessage[test_messages_edition2026.TestAllTypesEdition2026]

  val JsonParser = JsonFormat.parser.withTypeRegistry(typeRegistry)

  val IgnoringJsonParser = JsonParser.ignoringUnknownFields

  val JsonPrinter = JsonFormat.printer.withTypeRegistry(typeRegistry)

  val textTypeRegistry = textformat.TypeRegistry.empty
    .addMessage(test_messages_proto2.GroupField)
    .addMessage(test_messages_proto2_editions.GroupField)
    .addMessage(test_messages_edition2023.GroupLikeType)
    .addMessage(test_messages_proto2.TestAllTypesProto2)
    .addMessage(test_messages_proto3.TestAllTypesProto3)
    .addMessage(test_messages_proto2_editions.TestAllTypesProto2)
    .addMessage(test_messages_proto3_editions.TestAllTypesProto3)
    .addMessage(test_messages_edition2023.TestAllTypesEdition2023)
    .addMessage(test_messages_edition2026.TestAllTypesEdition2026)

  def jsonParser(request: ConformanceRequest): scalapb.json4s.Parser = {
    if (request.testCategory.isJsonIgnoreUnknownParsingTest) IgnoringJsonParser
    else JsonParser
  }

  // ScalaPB stores extensions in UnknownFieldSet until interpreted. Register the
  // fixture declarations explicitly, as the upstream Java testee does, and validate
  // every occurrence of known string extensions before returning a binary response.
  private val registeredExtensionFiles = Seq(
    test_messages_proto2.TestAllTypesProto2.scalaDescriptor.file,
    test_messages_proto2_editions.TestAllTypesProto2.scalaDescriptor.file,
    test_messages_edition2023.TestAllTypesEdition2023.scalaDescriptor.file
  )

  private def validateRegisteredStringExtensions(message: GeneratedMessage): Unit = {
    message match {
      case extensible: ExtendableMessage[?] =>
        registeredExtensionFiles.foreach { file =>
          file.asProto.extension
            .filter { field =>
              field.getExtendee.stripPrefix(".") == message.companion.scalaDescriptor.fullName &&
              field.getType.isTypeString &&
              field.getOptions.getFeatures.utf8Validation
                .getOrElse(file.resolvedFeatures.getUtf8Validation)
                .isVerify
            }
            .foreach { field =>
              extensible.unknownFields.getField(field.getNumber).foreach { values =>
                values.lengthDelimited.foreach(GeneratedExtension.readStringRequireUtf8)
              }
            }
        }
      case _ => ()
    }
  }

  def readInputMessage[T <: GeneratedMessage](
      request: ConformanceRequest
  )(implicit cmp: GeneratedMessageCompanion[T]): Either[Throwable, T] = {
    request.payload match {
      case ConformanceRequest.Payload.ProtobufPayload(bytes) =>
        Try {
          val message = cmp.parseFrom(bytes.toByteArray)
          validateRegisteredStringExtensions(message)
          message
        }.toEither
      case ConformanceRequest.Payload.JsonPayload(json) =>
        Try(
          jsonParser(request).fromJsonString(json)
        ).toEither
      case ConformanceRequest.Payload.TextPayload(text) =>
        TextFormat
          .fromAscii(cmp, text, textTypeRegistry)
          .left
          .map(e => new TextFormatException(e.msg))
      case _ => Left(new RuntimeException("Unsupported input format"))
    }
  }

  def handleTestTyped[T <: GeneratedMessage: GeneratedMessageCompanion](
      request: ConformanceRequest
  ): ConformanceResponse = {
    if (request.payload.isJspbPayload || request.requestedOutputFormat.isJspb)
      return ConformanceResponse().withSkipped("JSPB is not supported")
    if (request.requestedOutputFormat.isUnspecified || request.payload.isEmpty)
      return ConformanceResponse().withRuntimeError("Missing payload or output format")
    readInputMessage(request) match {
      case Right(input) =>
        try {
          request.requestedOutputFormat match {
            case WireFormat.PROTOBUF =>
              ConformanceResponse().withProtobufPayload(input.toByteString)
            case WireFormat.JSON =>
              ConformanceResponse().withJsonPayload(JsonPrinter.print(input))
            case WireFormat.TEXT_FORMAT =>
              ConformanceResponse().withTextPayload(
                TextFormat.printToString(input, textTypeRegistry, request.printUnknownFields)
              )
            case _ => ConformanceResponse().withSkipped("Unsupported output format")
          }
        } catch {
          case NonFatal(err) =>
            ConformanceResponse().withSerializeError(Option(err.getMessage).getOrElse(err.toString))
        }
      case Left(err) =>
        ConformanceResponse().withParseError(err.getMessage)
    }
  }

  def handleTest(request: ConformanceRequest): ConformanceResponse = {
    request.messageType match {
      case "protobuf_test_messages.proto3.TestAllTypesProto3" =>
        handleTestTyped[test_messages_proto3.TestAllTypesProto3](request)
      case "protobuf_test_messages.proto2.TestAllTypesProto2" =>
        handleTestTyped[test_messages_proto2.TestAllTypesProto2](request)
      case "conformance.FailureSet" =>
        ConformanceResponse().withProtobufPayload(FailureSet().toByteString)
      case "protobuf_test_messages.editions.proto2.TestAllTypesProto2" =>
        handleTestTyped[test_messages_proto2_editions.TestAllTypesProto2](request)
      case "protobuf_test_messages.editions.proto3.TestAllTypesProto3" =>
        handleTestTyped[test_messages_proto3_editions.TestAllTypesProto3](request)
      case "protobuf_test_messages.editions.TestAllTypesEdition2023" =>
        handleTestTyped[test_messages_edition2023.TestAllTypesEdition2023](request)
      case "protobuf_test_messages.editions.TestAllTypesEdition2026" =>
        handleTestTyped[test_messages_edition2026.TestAllTypesEdition2026](request)
      case "protobuf_test_messages.edition_unstable.TestAllTypesEditionUnstable" =>
        ConformanceResponse().withSkipped("Unstable editions are not supported")
      case name =>
        ConformanceResponse().withRuntimeError(s"Unknown message type: $name")
    }
  }

  def doTestIO(): Either[ExitStatus, Unit] = {
    for {
      bytes <- readLittleEndianIntFromStdin.toRight(ExitStatus.Finished)
      input <- readFromStdin(bytes).toRight(
        ExitStatus.Error(new RuntimeException("Unexpected EOF while reading request."))
      )
      request  = ConformanceRequest.parseFrom(input)
      response = handleTest(request).toByteArray
      _        = writeLittleEndianIntToStdout(response.length)
      _        = writeToStdout(response)
    } yield ()
  }

  @tailrec
  def runTests(): Unit = {
    import ExitStatus._
    doTestIO() match {
      case Right(())              => runTests
      case Left(Error(throwable)) =>
        throwable.printStackTrace()
        sys.exit(1)
      case Left(Finished) =>
        sys.exit(0)
    }
  }
}
