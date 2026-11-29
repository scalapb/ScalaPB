import com.google.protobuf.{CodedInputStream, CodedOutputStream, InvalidProtocolBufferException}
import com.thesamet.proto.e2e.merge_performance.{MergeHolder, MergeRequired}
import com.thesamet.proto.e2e.one_of.OneofTest
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class GeneratedMergeSpec extends AnyFlatSpec with Matchers {
  private def wire(write: CodedOutputStream => Unit): Array[Byte] = {
    val buffer = new java.io.ByteArrayOutputStream
    val out    = CodedOutputStream.newInstance(buffer)
    write(out)
    out.flush()
    buffer.toByteArray
  }

  "Generated merge" should "retain required fields supplied by the existing message" in {
    val base     = MergeRequired(id = 7, label = Some("old"), values = Vector(1, 2))
    val fragment = wire { out =>
      out.writeString(2, "new")
      out.writeInt32(3, 3)
      out.writeInt32(100, 9)
    }
    val result = MergeRequired.merge(base, CodedInputStream.newInstance(fragment))
    result.id mustBe 7
    result.label mustBe Some("new")
    result.values mustBe Vector(1, 2, 3)
    result.unknownFields.getField(100).get.varint mustBe Seq(9L)
    base.values mustBe Vector(1, 2)
    MergeHolder
      .parseFrom(wire { out =>
        out.writeByteArray(1, base.toByteArray)
        out.writeByteArray(1, fragment)
      })
      .value mustBe Some(result)
  }

  it should "merge the same oneof message and replace it with a different alternative" in {
    val base     = OneofTest().withSub(OneofTest.SubMessage(subField = Some(7)))
    val fragment = OneofTest().withSub(OneofTest.SubMessage(name = Some("new")))
    val merged   = OneofTest.merge(base, CodedInputStream.newInstance(fragment.toByteArray))
    merged.getSub mustBe OneofTest.SubMessage(subField = Some(7), name = Some("new"))
    val replacement = OneofTest().withOtherField("other")
    OneofTest.merge(
      merged,
      CodedInputStream.newInstance(replacement.toByteArray)
    ) mustBe replacement
  }

  it should "keep fresh parsing independent of a previous merge" in {
    val base = MergeRequired(id = 7, label = Some("old"), values = Vector(1, 2))
    MergeRequired.merge(base, CodedInputStream.newInstance(Array.emptyByteArray)) mustBe base
    intercept[InvalidProtocolBufferException](MergeRequired.parseFrom(Array.emptyByteArray))
    MergeRequired.parseFrom(wire(_.writeInt32(1, 8))) mustBe MergeRequired(id = 8)
  }

  it should "distinguish boxed value-class seeds from fresh parsing" in {
    import com.thesamet.proto.e2e.sealed_oneof_extends.universal.BasketBallPlayer
    for (value <- Seq(0, 7)) {
      val base = BasketBallPlayer(value)
      BasketBallPlayer.merge(base, CodedInputStream.newInstance(Array.emptyByteArray)) mustBe base
      BasketBallPlayer.merge(base, CodedInputStream.newInstance(wire(_.writeInt32(1, 0)))) mustBe
        BasketBallPlayer(0)
    }
    BasketBallPlayer.parseFrom(Array.emptyByteArray) mustBe BasketBallPlayer(0)
    BasketBallPlayer.parseFrom(wire(_.writeInt32(1, 9))) mustBe BasketBallPlayer(9)
  }

}
