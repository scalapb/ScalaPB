package scalapb.perf

import com.google.protobuf.{Message, Parser}
import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations._
import scalapb.{GeneratedMessage, GeneratedMessageCompanion}

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
abstract class ProtobufBenchmark[S <: GeneratedMessage, J <: Message](
    companion: GeneratedMessageCompanion[S],
    javaParser: Parser[J]
) {
  def sample: S

  private var message: S         = _
  private var javaMessage: J     = _
  private var bytes: Array[Byte] = _

  @Setup(Level.Trial)
  def setup(): Unit = {
    message = sample
    bytes = message.toByteArray
    javaMessage = javaParser.parseFrom(bytes)
    // Compare wire data without forcing lazy string fields through message equality.
    require(
      java.util.Arrays.equals(companion.parseFrom(bytes).toByteArray, bytes),
      "Scala sample must round-trip"
    )
    require(
      java.util.Arrays.equals(javaMessage.toByteArray, bytes),
      "Java and Scala wire data must match"
    )
  }

  @Benchmark
  def parseScala(): S = companion.parseFrom(bytes)

  @Benchmark
  def parseJava(): J = javaParser.parseFrom(bytes)

  @Benchmark
  def serializeScala(): Array[Byte] = message.toByteArray

  @Benchmark
  def serializeJava(): Array[Byte] = javaMessage.toByteArray

  @Benchmark
  def roundTripScala(): Array[Byte] = companion.parseFrom(bytes).toByteArray

  @Benchmark
  def roundTripJava(): Array[Byte] = javaParser.parseFrom(bytes).toByteArray
}
