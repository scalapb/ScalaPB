package scalapb.perf

import com.google.protobuf.CodedOutputStream
import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations._

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
class MergeFragmentsTest {
  @Param(Array("1", "10", "100", "1000"))
  var fragments: Int = _

  private var bytes: Array[Byte] = _

  @Setup(Level.Trial)
  def setup(): Unit = {
    val buffer = new java.io.ByteArrayOutputStream
    val output = CodedOutputStream.newInstance(buffer)
    (0 until fragments).foreach { i =>
      val payload = merge_fragments.MergePayload(values = Vector(i)).toByteArray
      output.writeByteArray(1, payload)
    }
    output.flush()
    bytes = buffer.toByteArray
    require(merge_fragments.MergeEnvelope.parseFrom(bytes).getPayload.values == (0 until fragments))
    require(MergeFragments.MergeEnvelope.parseFrom(bytes).getPayload.getValuesCount == fragments)
  }

  @Benchmark
  def parseScala(): merge_fragments.MergeEnvelope = merge_fragments.MergeEnvelope.parseFrom(bytes)

  @Benchmark
  def parseJava(): MergeFragments.MergeEnvelope = MergeFragments.MergeEnvelope.parseFrom(bytes)
}
