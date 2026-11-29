import com.google.protobuf.{CodedOutputStream, InvalidProtocolBufferException}
import com.thesamet.proto.e2e.edition2023.Edition2023Features
import com.thesamet.proto.e2e.reqs.{OptionalFields, RequiredFields}
import com.thesamet.proto.e2e.required_diagnostics.{MixedRequired, NestedRequiredDiagnostics}
import java.io.ByteArrayOutputStream
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class RequiredFieldsSpec extends AnyFlatSpec with Matchers {
  private def bytes(fields: Seq[(Int, Boolean)]): Array[Byte] = {
    val buffer = new ByteArrayOutputStream()
    val output = CodedOutputStream.newInstance(buffer)
    fields.foreach { case (number, message) =>
      if (number == 50) {
        output.writeTag(number, 3)
        output.writeTag(number, 4)
      } else if (message) output.writeByteArray(number, Array.empty[Byte])
      else output.writeInt32(number, 0)
    }
    output.flush()
    buffer.toByteArray
  }

  private def missing(parse: => Any): String =
    intercept[InvalidProtocolBufferException](parse).getMessage

  private def expected(names: Seq[String]): String =
    "Message missing required fields: " + names.mkString(", ")

  "Required-field diagnostics" should "identify every individual bit across three mask words" in {
    val all = (0 until 129).map(i => (100 + i, false))
    for (i <- 0 until 129) {
      withClue(s"missing bit $i: ") {
        missing(RequiredFields.parseFrom(bytes(all.filterNot(_._1 == 100 + i)))) must
          be(expected(Seq(s"f$i")))
      }
    }
    RequiredFields.parseFrom(bytes(all)).f128 must be(0)
  }

  it should "report combinations across sign bits and word boundaries in declaration order" in {
    val boundaries = Vector(0, 1, 62, 63, 64, 65, 126, 127, 128)
    val subsets = (0 until (1 << boundaries.size)).map { mask =>
      boundaries.indices.filter(i => (mask & (1 << i)) != 0).map(boundaries)
    }
    val random = new scala.util.Random(1765)
    val randomSubsets = Vector.fill(100)((0 until 129).filter(_ => random.nextBoolean()))
    for (absent <- subsets ++ randomSubsets :+ (0 until 129)) {
      val present = (0 until 129).filterNot(absent.contains).reverse.map(i => (100 + i, false))
      if (absent.isEmpty) RequiredFields.parseFrom(bytes(present)).f0 must be(0)
      else missing(RequiredFields.parseFrom(bytes(present))) must
        be(expected(absent.map(i => s"f$i")))
    }
  }

  it should "keep aux, local overrides, groups and nonrequired fields aligned for every subset" in {
    val required = Vector((90, false), (70, true), (50, true), (40, true), (10, false), (2, true))
    val names = Vector("firstValue", "auxRequired", "ignored", "localRequired", "customName", "auxLast")
    val optional = Vector((99, false), (80, false), (60, true), (30, false), (5, true), (1, false))
    for (mask <- 0 until (1 << required.size); includeOptional <- Seq(false, true)) {
      val absent = required.indices.filter(i => (mask & (1 << i)) != 0)
      val present = required.indices.filterNot(absent.contains).map(required) ++
        (if (includeOptional) optional else Vector.empty)
      val input = bytes(present.reverse ++ present) // Duplicates must not disturb presence bits.
      if (absent.isEmpty) MixedRequired.parseFrom(input).firstValue must be(0)
      else missing(MixedRequired.parseFrom(input)) must be(expected(absent.map(names)))
    }
  }

  it should "retain effective aux requiredness and explicit local overrides in descriptors" in {
    val fields = MixedRequired.scalaDescriptor.asProto.field.map { field =>
      field.getName -> field.getOptions.extension(scalapb.options.ScalapbProto.field)
        .getOrElse(scalapb.options.FieldOptions.defaultInstance).getRequired
    }.toMap
    fields("aux_required") must be(true)
    fields("aux_last") must be(true)
    fields("aux_disabled") must be(false)
    fields("local_required") must be(true)
    fields("ordinary_unboxed") must be(false)
  }

  it should "recognize Edition LEGACY_REQUIRED fields without a proto2 required label" in {
    missing(Edition2023Features.parseFrom(Array.empty[Byte])) must
      be(expected(Seq("requiredValue")))
    Edition2023Features.parseFrom(bytes(Seq((2, false)))).requiredValue must be(0)
  }

  it should "report nested parser failures and distinguish absent from present default values" in {
    missing(NestedRequiredDiagnostics.parseFrom(Array.empty[Byte])) must be(expected(Seq("child")))
    missing(NestedRequiredDiagnostics.parseFrom(bytes(Seq((1, true))))) must
      be(expected(Seq("firstValue", "auxRequired", "ignored", "localRequired", "customName", "auxLast")))
    OptionalFields.parseFrom(Array.empty[Byte]).f0 must be(None)
  }
}
