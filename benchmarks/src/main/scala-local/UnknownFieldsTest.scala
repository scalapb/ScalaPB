package scalapb.perf

import com.google.protobuf.{CodedInputStream, CodedOutputStream}
import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations._
import scalapb.UnknownFieldSet

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
class UnknownFieldsTest {
  @Param(Array("1", "1000"))
  var size: Int = _

  @Param(Array("varint", "mixed"))
  var layout: String = _

  private var fields: UnknownFieldSet  = _
  private var bytes: Array[Byte]       = _
  private var destination: Array[Byte] = _

  private def parse(data: Array[Byte]): UnknownFieldSet = {
    val input   = CodedInputStream.newInstance(data)
    val builder = new UnknownFieldSet.Builder
    var tag     = input.readTag()
    while (tag != 0) {
      builder.parseField(tag, input)
      tag = input.readTag()
    }
    builder.result()
  }

  @Setup(Level.Trial)
  def setup(): Unit = {
    val buffer = new java.io.ByteArrayOutputStream
    val output = CodedOutputStream.newInstance(buffer)
    (0 until size).foreach { i =>
      output.writeUInt64(100, i.toLong * 12345)
      if (layout == "mixed") output.writeFixed32(100, i)
    }
    output.flush()
    bytes = buffer.toByteArray
    destination = new Array[Byte](bytes.length)
    fields = parse(bytes)
    require(fields.serializedSize == bytes.length)
    require(java.util.Arrays.equals(fields.toByteString.toByteArray, bytes))
  }

  @Benchmark
  def serializedSizeScala(): Int = fields.serializedSize

  @Benchmark
  def writeScala(): Array[Byte] = {
    val output = CodedOutputStream.newInstance(destination)
    fields.writeTo(output)
    output.checkNoSpaceLeft()
    destination
  }

  @Benchmark
  def roundTripScala(): Array[Byte] = parse(bytes).toByteString.toByteArray
}
