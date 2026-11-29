import scala.io.Source

package object S {
  // finds the number of leading spaces in the given string
  def indentLevel(s: String): Int =
    if (s.isEmpty()) Int.MaxValue
    else if (s.head == ' ') (1 + indentLevel(s.tail))
    else 0

  def example(name: String, marker: String): Unit =
    snippet("examples/basic/src/main/scala/" + name, marker, "scala")

  def protoExample(name: String, marker: String): Unit =
    snippet("docs/src/main/guide-protobuf/" + name, marker, "protobuf")

  private def snippet(path: String, marker: String, language: String): Unit = {
    val source  = Source.fromFile(path)
    val content = try {
      source
        .getLines()
        .dropWhile(!_.contains(s"start: $marker"))
        .drop(1)
        .takeWhile(!_.contains(s"end: $marker"))
        .toVector
    } finally source.close()
    require(content.nonEmpty, s"Missing or empty snippet '$marker' in $path")
    // indent left the block we read.
    val minIndent = content.map(indentLevel).min
    val trimmed   = content.map(_.drop(minIndent)).mkString("\n")
    println(s"```$language\n${trimmed}\n```")
  }
}
