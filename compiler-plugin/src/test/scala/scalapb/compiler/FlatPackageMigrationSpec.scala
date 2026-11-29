package scalapb.compiler

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.must.Matchers

@scala.annotation.nowarn("cat=deprecation")
class FlatPackageMigrationSpec extends AnyFlatSpec with Matchers {
  "Global flat package" should "warn and preserve behavior through Scala and CLI entry points" in {
    val entryPoints: Seq[() => Unit] = Seq(
      () => { scalapb.gen(flatPackage = true)._2 must contain("flat_package"); () },
      () => {
        scalapb.gen(scalapb.GeneratorOption.FlatPackage)._2 must be(Seq("flat_package")); ()
      },
      () => {
        GeneratorParams.fromString("flat_package,grpc").toOption.get.flatPackage must be(true); ()
      },
      () => { GeneratorParams(flatPackage = true).flatPackage must be(true); () }
    )
    entryPoints.foreach { run =>
      val warnings = new java.io.ByteArrayOutputStream
      val output   = new java.io.ByteArrayOutputStream
      Console.withOut(output) {
        Console.withErr(warnings)(run())
      }
      warnings.toString("UTF-8") must include(FlatPackageMigration.message)
      output.size must be(0)
    }
  }

  it should "leave default usage quiet" in {
    val warnings = new java.io.ByteArrayOutputStream
    Console.withErr(warnings) {
      scalapb.gen()._2 must be(Seq("grpc"))
      GeneratorParams.fromString("grpc") must be(Right(GeneratorParams(grpc = true)))
    }
    warnings.size must be(0)
  }
}
