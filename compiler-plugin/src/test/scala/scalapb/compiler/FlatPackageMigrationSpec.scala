package scalapb.compiler

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

class FlatPackageMigrationSpec extends AnyFlatSpec with Matchers {
  "Global flat package" should "reject all entry points with migration guidance" in {
    GeneratorParams.fromString("flat_package") must be(Left(FlatPackageMigration.message))
    GeneratorParams.fromStringCollectUnrecognized("custom,flat_package,grpc") must be(
      Left(FlatPackageMigration.message)
    )
    intercept[IllegalArgumentException](scalapb.gen(flatPackage = true)).getMessage must include(
      FlatPackageMigration.message
    )
    intercept[IllegalArgumentException](scalapb.gen(true, false, false)).getMessage must include(
      FlatPackageMigration.message
    )
    intercept[IllegalArgumentException](
      GeneratorParams(flatPackage = true)
    ).getMessage must include(
      FlatPackageMigration.message
    )
    intercept[IllegalArgumentException](GeneratorParams().copy(flatPackage = true))
    scalapb.gen(false, true, false)._2 must be(Seq("java_conversions"))
    GeneratorParams.fromString("grpc") must be(Right(GeneratorParams(grpc = true)))
  }
}
