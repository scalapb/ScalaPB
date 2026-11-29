package scalapb.perf

import com.google.protobuf.ByteString
import scala.util.Random

object TestCases {
  def makeMessageContainerScala =
    protos.MessageContainer(
      opt = Some(
        protos.SimpleMessage(
          i = 14,
          j = 9,
          k = ByteString.copyFromUtf8("foobar"),
          color = protos.Color.RED
        )
      ),
      rep = (for {
        i <- 1 to 20
        j <- 1 to 20
      } yield protos.SimpleMessage(
        i = i * 31 + j,
        j = j * 17 + i,
        k = ByteString.copyFromUtf8(s"foo_${i}_${j}"),
        color = protos.Color.fromValue((i + j) % 4)
      )).toList
    )

  def makeSimpleMessageScala = protos.SimpleMessage(
    i = 14,
    j = 9,
    k = ByteString.copyFromUtf8("foobar"),
    color = protos.Color.RED
  )

  def makeEnumScala = protos.Enum(protos.Color.RED)

  def makeEnumVectorScala(size: Int) =
    protos.EnumVector(colors = (0 until size).map(i => protos.Color.fromValue(i % 4)).toVector)

  def makeIntVectorScala(size: Int) = protos.IntVector(ints = (0 until size).toVector)

  def makeStringMessageScala = protos.StringMessage(
    "foobar",
    "foobaz"
  )

  def makeLargeStringMessageScala: protos.LargeStringMessage = {
    val random                         = new Random(2L)
    def randomString(len: Int): String = random.alphanumeric.take(len).mkString

    def makeStrings10(): protos.Strings10 = {
      protos.Strings10(
        s1 = randomString(10 + random.nextInt(91)),
        s2 = randomString(10 + random.nextInt(91)),
        s3 = randomString(10 + random.nextInt(91)),
        s4 = randomString(10 + random.nextInt(91)),
        s5 = randomString(10 + random.nextInt(91)),
        s6 = randomString(10 + random.nextInt(91)),
        s7 = randomString(10 + random.nextInt(91)),
        s8 = randomString(10 + random.nextInt(91)),
        s9 = randomString(10 + random.nextInt(91)),
        s10 = randomString(10 + random.nextInt(91))
      )
    }

    protos.LargeStringMessage(
      level1 = Some(makeStrings10()),
      nested1 = Some(
        protos.LargeStringMessageNested1(
          level2 = Some(makeStrings10()),
          nested2 = Some(
            protos.LargeStringMessageNested2(
              level31 = Some(makeStrings10()),
              level32 = Some(makeStrings10()),
              level33 = Some(makeStrings10()),
              level34 = Some(makeStrings10()),
              level35 = Some(makeStrings10()),
              level36 = Some(makeStrings10()),
              level37 = Some(makeStrings10()),
              level38 = Some(makeStrings10())
            )
          )
        )
      )
    )
  }

  private def buildAsciiMessage: protos.LargeNestedStringMessage = {
    val random                         = new Random(0L)
    def randomString(len: Int): String = random.alphanumeric.take(len).mkString

    def makeStrings10(level: Int): protos.LargeNestedStringMessage = {
      val nested = if (level < 10) Some(makeStrings10(level + 1)) else None
      protos.LargeNestedStringMessage(
        s1 = randomString(10 + random.nextInt(91)),
        s2 = randomString(10 + random.nextInt(91)),
        s3 = randomString(10 + random.nextInt(91)),
        s4 = randomString(10 + random.nextInt(91)),
        s5 = randomString(10 + random.nextInt(91)),
        s6 = randomString(10 + random.nextInt(91)),
        s7 = randomString(10 + random.nextInt(91)),
        s8 = randomString(10 + random.nextInt(91)),
        s9 = randomString(10 + random.nextInt(91)),
        s10 = randomString(10 + random.nextInt(91)),
        nested = nested
      )
    }
    makeStrings10(1)
  }

  // All structurally equivalent variants parse exactly the same deterministic wire payload.
  // These are initialized outside the timed benchmark methods, once per fork.
  private lazy val asciiPayload    = buildAsciiMessage.toByteArray
  private lazy val nonAsciiPayload = buildNonAsciiMessage.toByteArray

  def makeLargeNestedStringMessageScala: protos.LargeNestedStringMessage =
    protos.LargeNestedStringMessage.parseFrom(asciiPayload)

  def makeLazyFieldsStringMessageScala: protos.LazyFieldsStringMessage =
    protos.LazyFieldsStringMessage.parseFrom(asciiPayload)

  def makeLazyFieldsNoValidationScala: protos.LazyFieldsNoValidation =
    protos.LazyFieldsNoValidation.parseFrom(asciiPayload)

  def makeLazyFieldsNonAsciiScala: protos.LazyFieldsNonAscii =
    protos.LazyFieldsNonAscii.parseFrom(nonAsciiPayload)

  def makeLargeNestedStringMessageNonAsciiScala: protos.LargeNestedStringMessageNonAscii =
    protos.LargeNestedStringMessageNonAscii.parseFrom(nonAsciiPayload)

  // Code points, not chars: astral symbols (emoji) are surrogate pairs in
  // UTF-16, and picking a lone half-surrogate from an Array[Char] would corrupt
  // the payload into ASCII '?' bytes during UTF-8 encoding.
  private val nonAsciiCodePoints: Array[Int] =
    ("абвгдеёжзийклмнопрстуфхцчшщъыьэюя" +
      "一二三四五六七八九十日本語中文" +
      "한국어" +
      "🙂🙃😉😊🥳🚀🌟").codePoints.toArray

  private def nonAsciiString(random: Random, len: Int): String = {
    val sb = new java.lang.StringBuilder(len)
    var i  = 0
    while (i < len) {
      sb.appendCodePoint(nonAsciiCodePoints(random.nextInt(nonAsciiCodePoints.length)))
      i += 1
    }
    sb.toString
  }

  private def buildNonAsciiMessage: protos.LargeNestedStringMessageNonAscii = {
    val random                                                             = new Random(1L)
    def makeStrings10(level: Int): protos.LargeNestedStringMessageNonAscii = {
      val nested = if (level < 10) Some(makeStrings10(level + 1)) else None
      protos.LargeNestedStringMessageNonAscii(
        s1 = nonAsciiString(random, 10 + random.nextInt(91)),
        s2 = nonAsciiString(random, 10 + random.nextInt(91)),
        s3 = nonAsciiString(random, 10 + random.nextInt(91)),
        s4 = nonAsciiString(random, 10 + random.nextInt(91)),
        s5 = nonAsciiString(random, 10 + random.nextInt(91)),
        s6 = nonAsciiString(random, 10 + random.nextInt(91)),
        s7 = nonAsciiString(random, 10 + random.nextInt(91)),
        s8 = nonAsciiString(random, 10 + random.nextInt(91)),
        s9 = nonAsciiString(random, 10 + random.nextInt(91)),
        s10 = nonAsciiString(random, 10 + random.nextInt(91)),
        nested = nested
      )
    }
    makeStrings10(1)
  }

  def makeLargeByteMessageScala: protos.LargeByteMessage = {
    val random                            = new Random(3L)
    def randomBytes(len: Int): ByteString = {
      val arr = new Array[Byte](len)
      random.nextBytes(arr)
      ByteString.copyFrom(arr)
    }

    def makeBytes10(): protos.Bytes10 = {
      protos.Bytes10(
        s1 = randomBytes(10 + random.nextInt(91)),
        s2 = randomBytes(10 + random.nextInt(91)),
        s3 = randomBytes(10 + random.nextInt(91)),
        s4 = randomBytes(10 + random.nextInt(91)),
        s5 = randomBytes(10 + random.nextInt(91)),
        s6 = randomBytes(10 + random.nextInt(91)),
        s7 = randomBytes(10 + random.nextInt(91)),
        s8 = randomBytes(10 + random.nextInt(91)),
        s9 = randomBytes(10 + random.nextInt(91)),
        s10 = randomBytes(10 + random.nextInt(91))
      )
    }

    protos.LargeByteMessage(
      level1 = Some(makeBytes10()),
      nested1 = Some(
        protos.LargeByteMessageNested1(
          level2 = Some(makeBytes10()),
          nested2 = Some(
            protos.LargeByteMessageNested2(
              level31 = Some(makeBytes10()),
              level32 = Some(makeBytes10()),
              level33 = Some(makeBytes10()),
              level34 = Some(makeBytes10()),
              level35 = Some(makeBytes10()),
              level36 = Some(makeBytes10()),
              level37 = Some(makeBytes10()),
              level38 = Some(makeBytes10())
            )
          )
        )
      )
    )
  }
}
