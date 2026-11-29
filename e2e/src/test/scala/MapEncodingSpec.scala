import com.google.protobuf.CodedOutputStream
import com.thesamet.proto.e2e.maps.MapsTest
import com.thesamet.proto.e2e.maps2.MapsTest2
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers
import scalapb.GeneratedMessage

class MapEncodingSpec extends AnyFlatSpec with Matchers {
  private def encodedEntries(entries: (Int, GeneratedMessage)*): Seq[Byte] = {
    val buffer = new java.io.ByteArrayOutputStream
    val output = CodedOutputStream.newInstance(buffer)
    entries.foreach { case (number, entry) => output.writeByteArray(number, entry.toByteArray) }
    output.flush()
    buffer.toByteArray.toSeq
  }

  "Map encoding" should "match synthetic entries for proto3 defaults and empty messages" in {
    val message = MapsTest(
      strToStr = Map("" -> ""),
      stringToInt32 = Map("" -> 0),
      int32ToString = Map(0 -> ""),
      boolToColor = Map(false -> MapsTest.Color.NOCOLOR),
      stringToMapstest = Map("" -> MapsTest.defaultInstance)
    )
    val expected = encodedEntries(
      1 -> MapsTest.StrToStrEntry("", ""),
      2 -> MapsTest.StringToInt32Entry("", 0),
      3 -> MapsTest.Int32ToStringEntry(0, ""),
      4 -> MapsTest.BoolToColorEntry(false, MapsTest.Color.NOCOLOR),
      5 -> MapsTest.StringToMapstestEntry("", Some(MapsTest.defaultInstance))
    )
    message.toByteArray.toSeq mustBe expected
    message.serializedSize mustBe expected.size
    MapsTest.parseFrom(expected.toArray) mustBe message
  }

  it should "match synthetic entries for proto2 defaults and empty messages" in {
    val message = MapsTest2(
      strToStr = Map("" -> ""),
      boolToColor = Map(false -> MapsTest2.Color.NOCOLOR),
      stringToMapstest = Map("" -> MapsTest2.defaultInstance)
    )
    val expected = encodedEntries(
      1 -> MapsTest2.StrToStrEntry(Some(""), Some("")),
      4 -> MapsTest2.BoolToColorEntry(Some(false), Some(MapsTest2.Color.NOCOLOR)),
      5 -> MapsTest2.StringToMapstestEntry(Some(""), Some(MapsTest2.defaultInstance))
    )
    message.toByteArray.toSeq mustBe expected
    message.serializedSize mustBe expected.size
    MapsTest2.parseFrom(expected.toArray) mustBe message
  }
}
