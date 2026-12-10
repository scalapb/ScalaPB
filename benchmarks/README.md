# Benchmarks

Run benchmarks from the repository root with standard JMH options. The main sbt
build provides two JVM project matrices, each for Scala 2.12, 2.13, and 3:

- `benchmarkLocalJVM2_13`: this checkout's compiler and runtime.
- `benchmarkBaselineJVM2_13`: the published compiler and runtime, defaulting to
  ScalaPB 0.11.21. Replace `2_13` with `2_12` or `3` for the other Scala versions.

The baseline has no dependency on the local runtime. Both matrices use the same
Scala version, schemas, protoc, and protobuf-java version so comparisons isolate
ScalaPB changes. Both use protoc 4.36.2 for Java code generation so the generated
benchmark classes can initialize the descriptors from the released ScalaPB
runtime. Both use the build's protobuf-java runtime. The baseline ScalaPB
compiler runs on Scala 2.13 regardless of the Scala version of its generated code.

`MergeFragmentsTest` parses repeated wire occurrences of one singular message
field. Each fragment appends one repeated integer; `fragments` controls the
number of occurrences. The setup verifies that both Scala and Java retain all
values. This measures the merge path rather than ordinary repeated messages.

## Compare local sources with a release

```sh
sbt 'benchmarkLocalJVM2_13/Jmh/run -wi 5 -i 5 -f 3 -t 1 .*IntVectorTest.*Scala'
sbt 'benchmarkBaselineJVM2_13/Jmh/run -wi 5 -i 5 -f 3 -t 1 .*IntVectorTest.*Scala'
```

To select a different published compiler/runtime pair, start a fresh sbt server:

```sh
sbt shutdown
sbt -Dscalapb.benchmark.baseline=0.11.20 'benchmarkBaselineJVM2_13/Jmh/run -wi 5 -i 5 -f 3 -t 1 .*IntVectorTest.*Scala'
```

The chosen release must publish a compiler for Scala 2.13 and a runtime for each
Scala version you run. Inspect the resolved artifacts with:

```sh
sbt 'show benchmarkCompiler/Compile/dependencyClasspath; show benchmarkBaselineJVM2_13/Compile/dependencyClasspath'
```

`EnumVectorTest` and `IntVectorTest` cover 0, 1, 100, and 10,000 elements. Use
`-p size=100` to select one size. Use `Jmh/run -l` to list benchmarks, or `-lp`
to list their parameters. Run one benchmark project at a time to avoid competing
for CPU resources.

All existing message workloads are retained, including large messages and lazy
UTF-8 strings. Both generators receive the current `scalapb.proto`: older
releases ignore options they do not recognize. In particular, a release without
lazy UTF-8 support measures eager strings for the `LazyFields*` workloads; it
is not an implementation of the newer lazy/validation behavior. The partial-access
`LazyFieldsAccessTest` additionally calls the new lazy-field API and is available
only in the local matrix.

The eager/lazy ASCII variants share one seeded wire payload, as do the non-ASCII
variants. The proto2 no-validation variant differs in field presence and allocation,
so it does not isolate validation cost alone. Validate fixture equality with:

```sh
sbt 'benchmarkLocalJVM2_13/Test/runMain scalapb.perf.BenchmarkFixturesCheck'
```

`ClosedEnumMapTest` (local matrix) measures accepted and rejected closed-enum map
entries with `size` and `unknownPercent` parameters. It retains raw rejected
entries and checks round-trip equality during setup.

## Measurements and output

Each workload measures parsing, serialization with `toByteArray`, and a
parse-then-serialize round trip, for both Scala and Java. Methods return their
results for JMH to consume. Samples are prepared outside timed methods and
checked for Scala round-trip and Java wire compatibility. Random samples use
fixed seeds, and measurements retain `AverageTime` in nanoseconds.

Use normal JMH options for profiling and output; for example:

```sh
mkdir -p benchmarks/results
sbt 'benchmarkLocalJVM2_13/Jmh/run -wi 5 -i 5 -f 3 -t 1 -p size=100 -prof gc -rf json -rff benchmarks/results/local.json .*IntVectorTest.*Scala'
```

Results are ignored by git. Use distinct filenames per revision/run and record
the commit, baseline version, machine, JDK, and JVM flags when sharing results.
There is no custom runner, profiler requirement, or benchmark-specific GC policy.

For a quick functional check (not performance evidence):

```sh
sbt 'benchmarkLocalJVM2_13/Jmh/run -wi 0 -i 1 -r 10ms -f 1 -t 1 -foe true .*IntVectorTest.parseScala'
sbt 'benchmarkBaselineJVM2_13/Jmh/run -wi 0 -i 1 -r 10ms -f 1 -t 1 -foe true .*IntVectorTest.parseScala'
```

This replaces the former standalone `benchmarks/build.sbt` and Ammonite runner.
The narrower integration and parameterized workloads were inspired by @ak0rz's
[PR #1658](https://github.com/scalapb/ScalaPB/pull/1658).

`ScalarMapTest` and `MessageMapTest` exercise map parsing, repeated serialization
with cached parent sizes, and fresh parse/serialize round trips. Use `-p size=1000`
and `-prof gc` to expose temporary entry-message allocation.

`UnknownFieldsTest` (local matrix) measures uncached unknown-field sizing,
writing into a reusable output array, and parse/serialize round trips. Its
`layout` parameter exercises homogeneous varints and mixed wire types, and
`size` controls the occurrence count. Use `-prof gc` to compare allocation.
