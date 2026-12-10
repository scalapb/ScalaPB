package scalapb.perf

import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations._
import com.google.protobuf.CodedOutputStream

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
class ClosedEnumMapTest {
  @Param(Array("1", "1000"))
  var size: Int = _

  @Param(Array("0", "10", "100"))
  var unknownPercent: Int = _

  private var bytes: Array[Byte] = _

  @Setup(Level.Trial)
  def setup(): Unit = {
    val buffer = new java.io.ByteArrayOutputStream
    val output = CodedOutputStream.newInstance(buffer)
    (0 until size).foreach { i =>
      val key       = s"key-$i-\u03bb"
      val value     = if (i % 100 < unknownPercent) 99 else i % 2
      val entrySize = CodedOutputStream.computeStringSize(1, key) +
        CodedOutputStream.computeEnumSize(2, value)
      output.writeTag(1, 2)
      output.writeUInt32NoTag(entrySize)
      output.writeString(1, key)
      output.writeEnum(2, value)
    }
    output.flush()
    bytes = buffer.toByteArray
    val parsed        = protos.ClosedEnumMap.parseFrom(bytes)
    val expectedKnown = (0 until size).count(_ % 100 >= unknownPercent)
    require(parsed.entries.size == expectedKnown)
    require(protos.ClosedEnumMap.parseFrom(parsed.toByteArray) == parsed)
  }

  @Benchmark
  def parseScala(): protos.ClosedEnumMap = protos.ClosedEnumMap.parseFrom(bytes)
}
