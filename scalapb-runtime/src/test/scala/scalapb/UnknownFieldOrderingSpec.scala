package scalapb

import com.google.protobuf.{ByteString, CodedOutputStream}
import munit.FunSuite

class UnknownFieldOrderingSpec extends FunSuite {
  private def bytes(write: CodedOutputStream => Unit): ByteString = {
    val stream = new java.io.ByteArrayOutputStream()
    val output = CodedOutputStream.newInstance(stream)
    write(output)
    output.flush()
    ByteString.copyFrom(stream.toByteArray)
  }
  private def parse(
      data: ByteString,
      builder: UnknownFieldSet.Builder = new UnknownFieldSet.Builder
  ): UnknownFieldSet = {
    val input = data.newCodedInput()
    var tag   = input.readTag()
    while (tag != 0) {
      builder.parseField(tag, input)
      tag = input.readTag()
    }
    builder.result()
  }
  private val occurrences: Vector[CodedOutputStream => Unit] = Vector(
    _.writeBytes(100, ByteString.copyFromUtf8("a")),
    _.writeUInt64(100, 1L),
    _.writeFixed32(100, 2),
    _.writeFixed64(100, 3L),
    out => {
      out.writeTag(100, WireType.WIRETYPE_START_GROUP)
      out.writeInt32(1, 4)
      out.writeTag(100, WireType.WIRETYPE_END_GROUP)
    },
    _.writeBytes(100, ByteString.copyFromUtf8("b")),
    _.writeUInt64(100, 5L)
  )
  private def encode(order: Seq[Int]): ByteString =
    bytes(out => order.foreach(i => occurrences(i)(out)))
  private val mixed = encode(Vector(0, 1, 2, 3, 4, 5, 6))

  test("every wire-type permutation preserves within-field ordering and serialized size") {
    for (order <- Vector(0, 1, 2, 3, 4).permutations) {
      val data   = encode(order ++ Vector(5, 6))
      val parsed = parse(data)
      assertEquals(parsed.toByteString, data)
      assertEquals(parsed.serializedSize, data.size)
      assertEquals(parsed.withField(100, parsed.getField(100).get.copy()).toByteString, data)
      assertEquals(new UnknownFieldSet.Builder(parsed).result().toByteString, data)
    }
  }

  test("builder snapshots are immutable and merging appends new occurrences") {
    val builder = new UnknownFieldSet.Builder
    val first   = parse(mixed, builder)
    val suffix  = encode(Vector(1, 0, 4))
    val second  = parse(suffix, builder)
    assertEquals(first.toByteString, mixed)
    assertEquals(second.toByteString, mixed.concat(suffix))
    assertEquals(
      parse(suffix, new UnknownFieldSet.Builder(first)).toByteString,
      mixed.concat(suffix)
    )
    val appended = new UnknownFieldSet.Builder(first)
    appended.addLengthDelimited(100, ByteString.copyFromUtf8("c"))
    appended.addVarint(100, 7)
    assertEquals(
      appended.result().toByteString,
      mixed.concat(bytes { out =>
        out.writeBytes(100, ByteString.copyFromUtf8("c")); out.writeUInt64(100, 7)
      })
    )
  }

  test("copy and lenses preserve occurrence slots, remove trailing slots and append extra values") {
    val parsed   = parse(mixed)
    val original = parsed.getField(100).get
    val replaced = original.copy(
      varint = Vector(10, 20, 30),
      lengthDelimited = Vector(ByteString.copyFromUtf8("x"))
    )
    val expected = bytes { out =>
      out.writeBytes(100, ByteString.copyFromUtf8("x")); out.writeUInt64(100, 10)
      occurrences(2)(out); occurrences(3)(out); occurrences(4)(out)
      out.writeUInt64(100, 20); out.writeUInt64(100, 30)
    }
    assertEquals(parsed.withField(100, replaced).toByteString, expected)
    val cleared = UnknownFieldSet.Field.varintLens.set(Vector.empty)(original)
    assertEquals(parsed.withField(100, cleared).toByteString, encode(Vector(0, 2, 3, 4, 5)))
    assertEquals(parsed.toByteString, mixed)
  }

  test("repeated copy and lens appends never traverse field sequences") {
    var traversals = 0
    class ObservedSeq[A](values: Vector[A]) extends scala.collection.immutable.Seq[A] {
      override def length: Int           = { traversals += 1; values.length }
      override def apply(index: Int): A  = { traversals += 1; values(index) }
      override def iterator: Iterator[A] = {
        traversals += 1
        values.iterator
      }
    }
    var field  = parse(mixed).getField(100).get
    var values = Vector(1L, 5L)
    for (i <- 0 until 20000) {
      values = values :+ i.toLong
      field = UnknownFieldSet.Field.varintLens.set(new ObservedSeq(values))(field)
      field = field.copy()
    }
    // Counts operations rather than elapsed time: any copy-time scan (even length) fails.
    assertEquals(traversals, 0)
    val expected = mixed.concat(bytes { out =>
      (0 until 20000).foreach(i => out.writeUInt64(100, i.toLong))
    })
    assertEquals(UnknownFieldSet().withField(100, field).toByteString, expected)
    assertEquals(
      new UnknownFieldSet.Builder(UnknownFieldSet().withField(100, field))
        .result()
        .toByteString,
      expected
    )
  }

  test("successive edits use original slots; serialization and builder copies agree") {
    val field = parse(mixed)
      .getField(100)
      .get
      .copy(varint = Vector.empty)
      .copy(varint = Vector(10L, 20L, 30L))
    val expected = bytes { out =>
      occurrences(0)(out); out.writeUInt64(100, 10)
      occurrences(2)(out); occurrences(3)(out); occurrences(4)(out)
      occurrences(5)(out); out.writeUInt64(100, 20); out.writeUInt64(100, 30)
    }
    val message = UnknownFieldSet().withField(100, field)
    assertEquals(message.toByteString, expected)
    assertEquals(new UnknownFieldSet.Builder(message).result().toByteString, expected)
  }

  test("constructors, extractor, equality and hash codes retain the public value contract") {
    val field     = parse(mixed).getField(100).get
    val canonical = UnknownFieldSet.Field(
      field.varint,
      field.fixed64,
      field.fixed32,
      field.lengthDelimited,
      field.group
    )
    val constructed = UnknownFieldSet().withField(100, canonical)
    assertEquals(parse(constructed.toByteString), constructed)
    assertEquals(
      new UnknownFieldSet.Builder(constructed).result().toByteString,
      constructed.toByteString
    )
    assertEquals(field, canonical)
    assertEquals(field.hashCode, canonical.hashCode)
    assertEquals(field.productArity, 5)
    val UnknownFieldSet.Field(v, f64, f32, ld, groups) = field
    assertEquals(
      (v, f64, f32, ld, groups),
      (
        canonical.varint,
        canonical.fixed64,
        canonical.fixed32,
        canonical.lengthDelimited,
        canonical.group
      )
    )
    val legacy = new UnknownFieldSet.Field(v, f64, f32, ld)
    assertEquals(legacy, UnknownFieldSet.Field(v, f64, f32, ld))
    val copied = field.copy(v, f64, f32, ld)
    assertEquals(
      UnknownFieldSet().withField(100, copied).toByteString,
      mixed
    )
    assertEquals(copied.group, field.group)
    assertEquals(parse(encode(Vector(1, 6))).toByteString, encode(Vector(1, 6)))
  }

  test("unordered fields use wire-type order and retain every value") {
    val field = UnknownFieldSet.Field(
      varint = List(1L, 2L),
      fixed64 = List(3L),
      fixed32 = List(4),
      lengthDelimited = List(ByteString.copyFromUtf8("x")),
      group = List(UnknownFieldSet.empty)
    )
    val expected = bytes { out =>
      out.writeUInt64(100, 1L)
      out.writeUInt64(100, 2L)
      out.writeFixed64(100, 3L)
      out.writeBytes(100, ByteString.copyFromUtf8("x"))
      out.writeTag(100, WireType.WIRETYPE_START_GROUP)
      out.writeTag(100, WireType.WIRETYPE_END_GROUP)
      out.writeFixed32(100, 4)
    }
    val fields = UnknownFieldSet().withField(100, field)
    assertEquals(fields.serializedSize, expected.size)
    assertEquals(fields.toByteString, expected)
  }

  test("forwarding unknown packed and unpacked values preserves the eventual repeated values") {
    val input = bytes { out =>
      out.writeBytes(100, ByteString.copyFrom(Array[Byte](1, 2)))
      out.writeInt32(100, 3)
      out.writeBytes(100, ByteString.copyFrom(Array[Byte](4, 5)))
      out.writeInt32(100, 6)
    }
    val forwarded = parse(input).toByteString.newCodedInput()
    val values    = Vector.newBuilder[Int]
    var tag       = forwarded.readTag()
    while (tag != 0) {
      if ((tag & 7) == 2) {
        val packed = forwarded.readBytes().newCodedInput()
        while (!packed.isAtEnd) values += packed.readInt32()
      } else values += forwarded.readInt32()
      tag = forwarded.readTag()
    }
    assertEquals(values.result(), Vector(1, 2, 3, 4, 5, 6))
  }
}
