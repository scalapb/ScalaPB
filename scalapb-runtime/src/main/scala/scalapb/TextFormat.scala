package scalapb

import scalapb.textformat.Printer
import scalapb.textformat.ProtoAsciiParsing

case class TextFormatError(msg: String)

class TextFormatException(msg: String) extends RuntimeException(msg)

object TextFormat extends ProtoAsciiParsing {
  def printToString(m: GeneratedMessage): String = {
    Printer.printToString(m, singleLineMode = false, escapeNonAscii = true)
  }

  /** Optionally includes preserved unknown wire fields using their numeric tags.
    */
  def printToString(m: GeneratedMessage, printUnknownFields: Boolean): String =
    Printer.printToString(
      m,
      singleLineMode = false,
      escapeNonAscii = true,
      printUnknownFields = printUnknownFields
    )

  /** Expands Any values whose payload types are registered. Prints scalar extensions from known
    * declaration files and message-valued extensions whose payload types are explicitly registered.
    * Any values with unregistered types or invalid payloads retain their ordinary field
    * representation.
    */
  def printToString(
      m: GeneratedMessage,
      typeRegistry: scalapb.textformat.TypeRegistry,
      printUnknownFields: Boolean
  ): String =
    Printer.printToString(m, false, true, printUnknownFields, typeRegistry)

  def printToUnicodeString(m: GeneratedMessage) = {
    Printer.printToString(m, singleLineMode = false, escapeNonAscii = false)
  }

  def printToSingleLineUnicodeString(m: GeneratedMessage) = {
    Printer.printToString(m, singleLineMode = true, escapeNonAscii = false)
  }
}
