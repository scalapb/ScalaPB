import com.thesamet.proto.e2e.explicit_style.sealed_oneof_style._
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class SealedOneofStyleSpec extends AnyFlatSpec with Matchers {
  "explicit sealed oneofs" should "preserve ordinary field and wrapper names" in {
    val expr: ExplicitExpr = ExplicitLit(42)
    expr.asMessage.kind must be(ExplicitExprMessage.Kind.Lit(ExplicitLit(42)))
    expr.asMessage.toExplicitExpr must be(expr)
    ExplicitExprMessage.parseFrom(expr.asMessage.toByteArray).toExplicitExpr must be(expr)
    ExplicitExprMessage.defaultInstance.kind must be(ExplicitExprMessage.Kind.Empty)
    ExplicitExprMessage.defaultInstance.toExplicitExpr must be(ExplicitExpr.Empty)
    ExplicitExpr.Empty.asMessage must be(ExplicitExprMessage.defaultInstance)
  }

  it should "preserve optional payload names and absence" in {
    val expr: OptionalExpr = OptionalLit(42)
    expr.asMessage.payload must be(OptionalExprMessage.Payload.Lit(OptionalLit(42)))
    expr.asMessage.toOptionalExpr must be(Some(expr))
    OptionalExprMessage.parseFrom(expr.asMessage.toByteArray).toOptionalExpr must be(Some(expr))
    OptionalExprMessage.defaultInstance.toOptionalExpr must be(None)
    OptionalAdd().left must be(None)
  }

  it should "roundtrip recursive, repeated, map and absent values" in {
    val expr = ExplicitAdd(ExplicitLit(1), ExplicitAdd(ExplicitLit(2), ExplicitExpr.Empty))
    val optional = OptionalAdd(Some(OptionalLit(1)), None)
    val value = Expressions(
      expr = expr,
      optionalExpr = Some(optional),
      exprs = Seq(expr, ExplicitLit(3)),
      optionalExprs = Seq(Some(optional), Some(OptionalLit(4)), None),
      exprMap = Map("a" -> expr),
      optionalExprMap = Map("b" -> Some(optional), "empty" -> None)
    )
    Expressions.parseFrom(value.toByteArray) must be(value)
    Expressions.parseFrom(Expressions().toByteArray) must be(Expressions())
    Expressions().expr must be(ExplicitExpr.Empty)
    Expressions().optionalExpr must be(None)
  }

  it should "override legacy names in both directions" in {
    EmptyOverrideMessage.defaultInstance.toEmptyOverride must be(EmptyOverride.Empty)
    val withEmpty: EmptyOverride = EmptyCase()
    withEmpty.asMessage.toEmptyOverride must be(withEmpty)
    OptionalOverrideMessage.defaultInstance.toOptionalOverride must be(None)
    val optional: OptionalOverride = OptionalCase()
    optional.asMessage.toOptionalOverride must be(Some(optional))
  }

  it should "support nested messages" in {
    val value: Nested.Choice = Nested.Case("hello")
    value.asMessage.result must be(Nested.ChoiceMessage.Result.Value(Nested.Case("hello")))
    Nested.ChoiceMessage.parseFrom(value.asMessage.toByteArray).toChoice must be(value)
  }
}
