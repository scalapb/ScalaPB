#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
scala_version=${SCALA_VERSION:-2_13}
# Compile every workload and exercise every setup without paying for a JVM fork per method.
# Also run repeated-field parsing in a fork to verify normal JMH execution and all sizes.
sbt --server --batch \
  "benchmarkLocalJVM${scala_version}/Test/runMain scalapb.perf.BenchmarkFixturesCheck" \
  "benchmarkBaselineJVM${scala_version}/Test/runMain scalapb.perf.BenchmarkFixturesCheck" \
  "benchmarkLocalJVM${scala_version}/Jmh/run -wi 0 -i 1 -r 10ms -f 0 -t 1 -foe true .*Test.*" \
  "benchmarkBaselineJVM${scala_version}/Jmh/run -wi 0 -i 1 -r 10ms -f 0 -t 1 -foe true .*Test.*" \
  "benchmarkLocalJVM${scala_version}/Jmh/run -wi 0 -i 1 -r 10ms -f 1 -t 1 -foe true .*VectorTest.parseScala" \
  "benchmarkBaselineJVM${scala_version}/Jmh/run -wi 0 -i 1 -r 10ms -f 1 -t 1 -foe true .*VectorTest.parseScala"
