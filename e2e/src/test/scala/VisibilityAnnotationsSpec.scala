package scalapb.e2e.visibility {
  import org.scalatest.flatspec.AnyFlatSpec
  import org.scalatest.matchers.must.Matchers
  import scalapb.e2e.visibility.models.{Kind, Model, ModelsProto}
  import scalapb.e2e.visibility.single.{SingleKind, SingleModel, SingleProto}

  class VisibilityAnnotationsSpec extends AnyFlatSpec with Matchers {
    "Package-private generated code" should "remain usable inside the enclosing package" in {
      val model = Model(
        kind = Kind.KNOWN,
        nested = Model.Nested.KNOWN,
        choice = Model.Choice.Text("hello")
      )
      Model.parseFrom(model.toByteArray) must be(model)
      Kind.fromValue(1) must be(Kind.KNOWN)
      ModelsProto.messagesCompanions must contain(Model)
      ModelsProto.scalaDescriptor.messages.map(_.name) must contain("Model")

      val single = SingleModel(model = Some(model), kind = SingleKind.SINGLE_UNKNOWN)
      SingleModel.parseFrom(single.toByteArray) must be(single)
      SingleProto.dependencies must contain(ModelsProto)
      SingleProto.messagesCompanions must contain(SingleModel)
    }
  }
}

package scalapb.e2e.outside {
  import org.scalatest.flatspec.AnyFlatSpec
  import org.scalatest.matchers.must.Matchers

  class VisibilityAccessSpec extends AnyFlatSpec with Matchers {
    "Package-private generated code" should "reject access outside the enclosing package" in {
      assertDoesNotCompile("scalapb.e2e.visibility.models.Kind")
      assertDoesNotCompile("scalapb.e2e.visibility.models.Kind.KNOWN")
      assertDoesNotCompile("scalapb.e2e.visibility.models.ModelsProto")
      assertDoesNotCompile("scalapb.e2e.visibility.models.Model()")
      assertDoesNotCompile("scalapb.e2e.visibility.models.Model.Choice.Empty")
      assertDoesNotCompile("scalapb.e2e.visibility.single.SingleKind")
      assertDoesNotCompile("scalapb.e2e.visibility.single.SingleProto")
      assertDoesNotCompile("scalapb.e2e.visibility.single.SingleModel()")
    }
  }
}
