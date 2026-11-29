package scalapb.perf

import org.openjdk.jmh.annotations.{Param, Scope, State}

@State(Scope.Thread)
class ScalarMapTest
    extends ProtobufBenchmark[maps.ScalarMap, Maps.ScalarMap](
      maps.ScalarMap,
      Maps.ScalarMap.parser()
    ) {
  @Param(Array("1", "1000"))
  var size: Int              = _
  def sample: maps.ScalarMap =
    maps.ScalarMap(entries = (0 until size).map(i => s"key-$i" -> (i + 1)).toMap)
}

@State(Scope.Thread)
class MessageMapTest
    extends ProtobufBenchmark[maps.MessageMap, Maps.MessageMap](
      maps.MessageMap,
      Maps.MessageMap.parser()
    ) {
  @Param(Array("1", "1000"))
  var size: Int               = _
  def sample: maps.MessageMap =
    maps.MessageMap(entries = (0 until size).map(i => s"key-$i" -> maps.MapValue(value = i)).toMap)
}
