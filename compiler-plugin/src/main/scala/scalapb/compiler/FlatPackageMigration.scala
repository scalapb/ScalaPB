package scalapb.compiler

private[scalapb] object FlatPackageMigration {
  val message: String =
    "The global flat_package generator option is deprecated and will be removed in ScalaPB 1.0. Use flat_package: true in package-scoped options instead: https://scalapb.github.io/docs/customizations/#package-scoped-options"

  def check(enabled: Boolean): Unit =
    if (enabled) Console.err.println("ScalaPB warning: " + message)
}
