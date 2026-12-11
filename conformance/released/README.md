# Release-pair verification

This standalone build generates and compiles the conformance testee using artifact
coordinates only. It does not depend on the parent ScalaPB runtime/compiler projects.
The default pair is ScalaPB 1.0.0 and scalapb-json4s 1.0.0.

From this directory:

```sh
sbt 'test; assembly'
cd ../..
CONFORMANCE_JAR="$PWD/conformance/released/target/scala-2.13/conformance.jar" \
  CONFORMANCE_OUTPUT_DIR=target/released-conformance conformance/run.sh
```

The v37.0 runner enables recommended tests through Edition 2026. Build it with
`conformance/build_test_runner.sh` before running the verifier. The standalone
build uses the protoc version from its selected ScalaPB compiler, which is
4.37.0 for the default artifact pair. It also runs the Edition 2024/2026
e2e-json and lazy-string JSON tests. The parent build has additional
Java-interoperability suites.

Before publication, use the same candidate version for the two builds. Locally
publish ScalaPB lenses and runtime for Scala 2.12, 2.13 and 3 and the compiler
plugin for 2.12. Point the json4s build at that ScalaPB version, run its tests
and binary compatibility checks, then publish json4s locally. Select the
candidate pair with `-Dscalapb.version` and `-Dscalapb.json4s.version`. The
json4s override also selects the version for the parent integration build.

After publication, run the standalone build in a clean checkout/cache with a
repository configuration containing only Maven Central (no local Ivy or snapshots):

```ini
[repositories]
central: https://repo.maven.apache.org/maven2
```

Pass `-Dsbt.override.build.repos=true -Dsbt.repository.config=/path/to/repositories`
to sbt and run `clean; test; assembly`. Use an empty Coursier cache for this final
verification. This distinguishes the downloaded release from locally built
candidates with the same version. Retain the resolved dependency tree, runner log
and summary.tsv as release evidence.

`./conformance/released/verify.sh` automates the Central-only check, records build
and dependency-tree output, and runs both conformance suites. Its defaults are the
release pair above; override `SCALAPB_RELEASE_VERSION` and `JSON4S_RELEASE_VERSION`
for subsequent releases. Build/cache artifacts are kept under the report directory.
