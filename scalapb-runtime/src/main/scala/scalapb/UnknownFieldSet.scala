package scalapb

import com.google.protobuf.{
  ByteString,
  CodedInputStream,
  CodedOutputStream,
  InvalidProtocolBufferException
}
import scalapb.lenses.Lens

import scala.collection.mutable
import scala.collection.compat._

final case class UnknownFieldSet(
    private[scalapb] val fields: Map[Int, UnknownFieldSet.Field] = Map.empty
) {

  /** Whether the set contains no fields. */
  def isEmpty: Boolean = fields.isEmpty

  def getField(fieldNumber: Int): Option[UnknownFieldSet.Field] = fields.get(fieldNumber)

  def withField(fieldNumber: Int, value: UnknownFieldSet.Field) =
    new UnknownFieldSet(fields = fields + (fieldNumber -> value))

  def writeTo(output: CodedOutputStream): Unit = {
    fields.foreach { case (fieldNumber, field) =>
      field.writeTo(fieldNumber, output)
    }
  }

  /** MessageSet stores message extensions as item groups; other wire types are omitted, as in Java.
    */
  def writeAsMessageSetTo(output: CodedOutputStream): Unit = {
    fields.foreach { case (number, field) =>
      field.lengthDelimited.foreach { bytes =>
        output.writeTag(1, WireType.WIRETYPE_START_GROUP)
        output.writeUInt32(2, number)
        output.writeBytes(3, bytes)
        output.writeTag(1, WireType.WIRETYPE_END_GROUP)
      }
    }
  }

  def serializedSizeAsMessageSet: Int =
    fields.iterator.map { case (number, field) =>
      field.lengthDelimited.map { bytes =>
        2 * CodedOutputStream.computeTagSize(1) +
          CodedOutputStream.computeUInt32Size(2, number) +
          CodedOutputStream.computeBytesSize(3, bytes)
      }.sum
    }.sum

  def serializedSize: Int = {
    var size: Int = 0
    fields.foreach { case (fieldNumber, field) =>
      size += field.serializedSize(fieldNumber)
    }
    size
  }

  def toByteString: ByteString = {
    val bytes  = new Array[Byte](serializedSize)
    val output = CodedOutputStream.newInstance(bytes)
    writeTo(output)
    output.checkNoSpaceLeft()
    ByteString.copyFrom(bytes)
  }

  def asMap: Map[Int, UnknownFieldSet.Field] = fields
}

object UnknownFieldSet {
  val empty = UnknownFieldSet()

  private[scalapb] def readGroup(input: CodedInputStream, expectedEndTag: Int): UnknownFieldSet =
    LiteParser.withRecursionLimit(input)(readGroupContents(input, expectedEndTag))

  private def readGroupContents(input: CodedInputStream, expectedEndTag: Int): UnknownFieldSet = {
    val builder = new Builder
    var tag     = input.readTag()
    while (tag != 0 && !WireType.isEndGroup(tag)) {
      builder.parseField(tag, input)
      tag = input.readTag()
    }
    input.checkLastTagWas(expectedEndTag)
    builder.result()
  }

  private def fromByteString(bytes: ByteString): UnknownFieldSet =
    readGroupContents(bytes.newCodedInput(), 0)

  implicit class UnknownFieldSetLens[UpperPB](
      lens: _root_.scalapb.lenses.Lens[UpperPB, UnknownFieldSet]
  ) {
    def apply(fieldNumber: Int): Lens[UpperPB, UnknownFieldSet.Field] =
      lens.compose(Lens[UnknownFieldSet, UnknownFieldSet.Field]({ t =>
        t.fields.getOrElse(fieldNumber, UnknownFieldSet.Field())
      })({ (c, t) => c.withField(fieldNumber, t) }))
  }

  final case class Field(
      varint: Seq[Long] = Vector.empty,
      fixed64: Seq[Long] = Vector.empty,
      fixed32: Seq[Int] = Vector.empty,
      lengthDelimited: Seq[ByteString] = Vector.empty,
      group: Seq[UnknownFieldSet] = Vector.empty
  ) {
    // Serialization metadata, deliberately outside the case-class parameters: constructors,
    // extractors, Product and equality retain their existing contracts. Assigned only to a
    // newly constructed Field, before it escapes the builder/copy operation; never mutated later.
    // Records wire types in encounter order only for fields with mixed wire types.
    // Empty for directly constructed fields and fields parsed with only one wire type.
    @volatile private var wireOrder: Vector[Int] = Vector.empty

    // Indexed by protobuf wire type. END_GROUP (4) has no value of its own.
    private def counts: Array[Int] =
      Array(varint.size, fixed64.size, lengthDelimited.size, group.size, 0, fixed32.size)

    // Interpret the original occurrence slots against the current sequences only when
    // traversing a field. Copies share the immutable metadata without scanning values.
    // A copy may shorten or extend the sequences: skip missing occurrences and emit
    // any additional values afterward. No particular order is required for those additions.
    private def foreachWireType(f: Int => Unit): Unit = {
      val remaining = counts
      wireOrder.foreach { wireType =>
        if (remaining(wireType) > 0) {
          f(wireType)
          remaining(wireType) -= 1
        }
      }
      // Values without recorded positions are grouped by wire type. The zero count
      // for END_GROUP naturally skips it; no separate wire-type ordering is needed.
      remaining.indices.foreach { wireType =>
        var count = remaining(wireType)
        while (count > 0) { f(wireType); count -= 1 }
      }
    }

    private def preserveOrder(next: Field): Field = {
      next.wireOrder = wireOrder
      next
    }

    // Retain the four-argument constructor for existing binaries.
    def this(
        varint: Seq[Long],
        fixed64: Seq[Long],
        fixed32: Seq[Int],
        lengthDelimited: Seq[ByteString]
    ) =
      this(varint, fixed64, fixed32, lengthDelimited, Vector.empty)

    def copy(
        varint: Seq[Long] = this.varint,
        fixed64: Seq[Long] = this.fixed64,
        fixed32: Seq[Int] = this.fixed32,
        lengthDelimited: Seq[ByteString] = this.lengthDelimited,
        group: Seq[UnknownFieldSet] = this.group
    ): Field = preserveOrder(new Field(varint, fixed64, fixed32, lengthDelimited, group))

    def copy(
        varint: Seq[Long],
        fixed64: Seq[Long],
        fixed32: Seq[Int],
        lengthDelimited: Seq[ByteString]
    ): Field =
      preserveOrder(new Field(varint, fixed64, fixed32, lengthDelimited, group))

    def writeTo(fieldNumber: Int, output: CodedOutputStream): Unit = {
      def writeGroup(value: UnknownFieldSet): Unit = {
        output.writeTag(fieldNumber, WireType.WIRETYPE_START_GROUP)
        value.writeTo(output)
        output.writeTag(fieldNumber, WireType.WIRETYPE_END_GROUP)
      }
      val varints  = varint.iterator
      val fixed32s = fixed32.iterator
      val fixed64s = fixed64.iterator
      val bytes    = lengthDelimited.iterator
      val groups   = group.iterator
      foreachWireType {
        case WireType.WIRETYPE_VARINT           => output.writeUInt64(fieldNumber, varints.next())
        case WireType.WIRETYPE_FIXED32          => output.writeFixed32(fieldNumber, fixed32s.next())
        case WireType.WIRETYPE_FIXED64          => output.writeFixed64(fieldNumber, fixed64s.next())
        case WireType.WIRETYPE_LENGTH_DELIMITED => output.writeBytes(fieldNumber, bytes.next())
        case WireType.WIRETYPE_START_GROUP      => writeGroup(groups.next())
        case wireType => throw new IllegalStateException(s"Invalid stored wire type: $wireType")
      }
    }

    def serializedSize(fieldNumber: Int): Int = {
      var size = 0
      varint.foreach(value => size += CodedOutputStream.computeUInt64Size(fieldNumber, value))
      fixed32.foreach(value => size += CodedOutputStream.computeFixed32Size(fieldNumber, value))
      fixed64.foreach(value => size += CodedOutputStream.computeFixed64Size(fieldNumber, value))
      lengthDelimited.foreach(value =>
        size += CodedOutputStream.computeBytesSize(fieldNumber, value)
      )
      group.foreach(value =>
        size += value.serializedSize + 2 * CodedOutputStream.computeTagSize(fieldNumber)
      )
      size
    }
  }

  object Field {
    def apply(
        varint: Seq[Long],
        fixed64: Seq[Long],
        fixed32: Seq[Int],
        lengthDelimited: Seq[ByteString]
    ): Field =
      new Field(varint, fixed64, fixed32, lengthDelimited)

    val groupLens = Lens[Field, Seq[UnknownFieldSet]](_.group)((c, v) => c.copy(group = v))

    // Message extension lenses merge occurrences by concatenating their encoded bodies.
    val groupBytesLens = Lens[Field, Seq[ByteString]](_.group.map(_.toByteString))((c, v) =>
      c.copy(group = v.map(fromByteString))
    )

    val varintLens          = Lens[Field, Seq[Long]](_.varint)((c, v) => c.copy(varint = v))
    val fixed64Lens         = Lens[Field, Seq[Long]](_.fixed64)((c, v) => c.copy(fixed64 = v))
    val fixed32Lens         = Lens[Field, Seq[Int]](_.fixed32)((c, v) => c.copy(fixed32 = v))
    val lengthDelimitedLens =
      Lens[Field, Seq[ByteString]](_.lengthDelimited)((c, v) => c.copy(lengthDelimited = v))

    class Builder {
      private val varint          = Vector.newBuilder[Long]
      private val fixed64         = Vector.newBuilder[Long]
      private val fixed32         = Vector.newBuilder[Int]
      private val lengthDelimited = Vector.newBuilder[ByteString]
      private val group           = Vector.newBuilder[UnknownFieldSet]

      // A single wire type needs no ordering metadata: its value sequence already
      // preserves encounter order. Allocate metadata only when a second type appears.
      private var firstWireType                                                 = -1
      private var firstRunLength                                                = 0
      private var wireOrder: scala.collection.mutable.Builder[Int, Vector[Int]] = null

      private def record(wireType: Int): Unit = {
        if (wireOrder != null) wireOrder += wireType
        else if (firstWireType == -1 || firstWireType == wireType) {
          firstWireType = wireType
          firstRunLength += 1
        } else {
          wireOrder = Vector.newBuilder[Int]
          var count = firstRunLength
          while (count > 0) { wireOrder += firstWireType; count -= 1 }
          wireOrder += wireType
        }
        ()
      }

      private[UnknownFieldSet] def addVarint(value: Long): Unit = {
        varint += value
        record(WireType.WIRETYPE_VARINT)
      }

      private[UnknownFieldSet] def addLengthDelimited(value: ByteString): Unit = {
        lengthDelimited += value
        record(WireType.WIRETYPE_LENGTH_DELIMITED)
      }

      private[scalapb] def addAll(field: Field): Unit = {
        varint ++= field.varint
        fixed32 ++= field.fixed32
        fixed64 ++= field.fixed64
        lengthDelimited ++= field.lengthDelimited
        group ++= field.group
        field.foreachWireType(record)
      }

      def result() = {
        val field = Field(
          varint = varint.result(),
          fixed64 = fixed64.result(),
          fixed32 = fixed32.result(),
          lengthDelimited = lengthDelimited.result(),
          group = group.result()
        )
        if (wireOrder != null) field.wireOrder = wireOrder.result()
        field
      }

      def parseField(tag: Int, input: CodedInputStream) = {
        val wireType = WireType.getTagWireType(tag)

        val result = wireType match {
          case WireType.WIRETYPE_VARINT =>
            varint += input.readInt64()
          case WireType.WIRETYPE_FIXED64 =>
            fixed64 += input.readFixed64()
          case WireType.WIRETYPE_LENGTH_DELIMITED =>
            lengthDelimited += input.readBytes()
          case WireType.WIRETYPE_FIXED32 =>
            fixed32 += input.readFixed32()
          case WireType.WIRETYPE_START_GROUP =>
            group += readGroup(
              input,
              (WireType.getTagFieldNumber(tag) << 3) | WireType.WIRETYPE_END_GROUP
            )
          case _ =>
            throw new InvalidProtocolBufferException(
              s"Protocol message tag had invalid wire type: ${wireType}"
            )
        }
        record(wireType)
        result
      }
    }

    object Builder {
      def fromField(f: Field): Field.Builder = {
        val b = new Field.Builder
        b.addAll(f)
        b
      }
    }
  }

  class Builder {
    private val fieldBuilders = new mutable.HashMap[Int, Field.Builder]

    def this(base: UnknownFieldSet) = {
      this()
      if (base.fields.nonEmpty) {
        fieldBuilders ++= base.fields.view.mapValues(Field.Builder.fromField)
      }
    }

    def result() =
      if (fieldBuilders.isEmpty) UnknownFieldSet.empty
      else new UnknownFieldSet(fieldBuilders.view.mapValues(_.result()).toMap)

    /** Retains an enum number rejected by a closed enum parser. */
    def addVarint(fieldNumber: Int, value: Long): Unit = {
      fieldBuilders.getOrElseUpdate(fieldNumber, new Field.Builder()).addVarint(value)
    }

    /** Retains a complete map entry rejected by a closed enum parser. */
    def addLengthDelimited(fieldNumber: Int, value: ByteString): Unit = {
      fieldBuilders.getOrElseUpdate(fieldNumber, new Field.Builder()).addLengthDelimited(value)
    }

    /** Normalize item groups and ordinary extension fields into the same ordered payload list. */
    def parseMessageSetItem(input: CodedInputStream): Unit =
      LiteParser.withRecursionLimit(input) {
        var typeId              = 0
        var payload: ByteString = null
        var done                = false
        while (!done) {
          input.readTag() match {
            case 16     => typeId = input.readUInt32()
            case 26     => payload = input.readBytes()
            case 0 | 12 => done = true
            case tag    => if (!input.skipField(tag)) done = true
          }
        }
        input.checkLastTagWas(12)
        if (typeId != 0 && payload != null) addLengthDelimited(typeId, payload)
      }

    def parseField(tag: Int, input: CodedInputStream) = {
      val fieldNumber = WireType.getTagFieldNumber(tag)
      fieldBuilders.getOrElseUpdate(fieldNumber, new Field.Builder()).parseField(tag, input)
    }
  }
}

object WireType {
  def isEndGroup(tag: Int): Boolean = getTagWireType(tag) == WIRETYPE_END_GROUP

  def getTagWireType(tag: Int) = tag & 7

  def getTagFieldNumber(tag: Int) = tag >>> 3

  val WIRETYPE_VARINT           = 0
  val WIRETYPE_FIXED64          = 1
  val WIRETYPE_LENGTH_DELIMITED = 2
  val WIRETYPE_START_GROUP      = 3
  val WIRETYPE_END_GROUP        = 4
  val WIRETYPE_FIXED32          = 5

  sealed trait WireValue

  case class Fixed64(value: Seq[Long])               extends WireValue
  case class Fixed32(value: Seq[Long])               extends WireValue
  case class Varint(value: Seq[Long])                extends WireValue
  case class LengthDelimited(value: Seq[ByteString]) extends WireValue
}
