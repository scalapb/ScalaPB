import com.typesafe.tools.mima.core.*
import BuildHelper.*
import Dependencies.*
import sbtassembly.AssemblyPlugin.defaultUniversalScript

val protobufCompilerVersion = versions.protobuf

val MimaPreviousVersion = "0.11.0"

scalaVersion := Scala212
ThisBuild / dependencyOverrides ++= buildSecurityOverrides
// Keep Java bytecode and JDK API usage compatible with Java 8 on newer build JDKs.
javacOptions ++= List("--release", "8")
resolvers += "Sonatype OSS Snapshots" at "https://oss.sonatype.org/content/repositories/snapshots"
LocalRootProject / onLoadMessage := ConsoleHelper.header
  .mkString("\n")
  .replace("VERSION", version.value)

addCommandAlias("fmt", "all scalafmtSbt scalafmtAll")

PB.protocVersion := versions.protobuf

lazy val sharedNativeSettings = List(
)

lazy val root: Project =
  project
    .in(file("."))
    .settings(
      publishArtifact := false,
      publish         := {},
      publishLocal    := {}
    )
    .aggregate(protocGenScala.agg)
    .aggregate(
      lenses.projectRefs ++
        runtime.projectRefs ++
        grpcRuntime.projectRefs ++
        compilerPlugin.projectRefs ++
        proptest.projectRefs ++
        scalapbc.projectRefs*
    )

lazy val runtime = (projectMatrix in file("scalapb-runtime"))
  .defaultAxes()
  .dependsOn(lenses)
  .enablePlugins(LocalCodeGenPlugin)
  .settings(commonSettings)
  .settings(
    name := "scalapb-runtime",
    // Generate cross-platform parser fixtures with this checkout's compiler.
    codeGenClasspath := (compilerPluginJVM2_13 / Compile / fullClasspath).value,
    Test / PB.includePaths ++= Seq(
      (LocalRootProject / baseDirectory).value / "protobuf",
      (LocalRootProject / baseDirectory).value / "third_party"
    ),
    Test / PB.targets := Seq(
      genModule("scalapb.ScalaPbCodeGenerator$") -> (Test / sourceManaged).value
    ),
    Test / PB.recompile := true,
    libraryDependencies ++= Seq(
      protobufJava          % "protobuf",
      munit.value           % "test",
      munitScalaCheck.value % "test",
      commonsCodec          % "test",
      protobufJavaUtil      % "test",
      guava                 % "test"
    ),
    testFrameworks += new TestFramework("munit.Framework"),
    Compile / unmanagedResourceDirectories := (
      (Compile / unmanagedResourceDirectories).value :+
        (LocalRootProject / baseDirectory).value / "protobuf"
    ).distinct,
    mimaPreviousArtifacts := Set("com.thesamet.scalapb" %% "scalapb-runtime" % MimaPreviousVersion),
    mimaBinaryIssueFilters ++= Seq(
      ProblemFilters.exclude[ReversedMissingMethodProblem]("scalapb.GeneratedEnum.asRecognized"),
      ProblemFilters.exclude[InheritedNewAbstractMethodProblem]("*Extension*"),
      ProblemFilters.exclude[Problem]("scalapb.options.*"),
      ProblemFilters.exclude[FinalMethodProblem]("*.parseFrom")
    ),
    scalacOptions ++= {
      CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((2, _)) =>
          Seq(
            "-Wconf:msg=[Uu]nused&origin=scala[.]collection[.]compat._:s",
            "-Wconf:cat=deprecation&msg=.*[dD]eprecatedLegacyJsonFieldConflicts:s",
            "-Wconf:cat=deprecation&msg=.*[eE]dition.*deprecated.*:s",
            "-Wconf:cat=deprecation&msg=.*[wW]eak.*:s",
            "-Wconf:cat=deprecation&msg=.*[sS]yntax.*:s"
          )
        case _ => Seq.empty // Scala 2.12 or other (e.g. pre-2.13)
      }
    }
  )
  .jvmPlatform(
    scalaVersions = Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      libraryDependencies ++= Seq(
        protobufJava
      ),
      Compile / PB.targets ++= Seq[protocbridge.Target](
        PB.gens.java(versions.protobuf) -> (Compile / sourceManaged).value
      ),
      Compile / unmanagedSourceDirectories += (Compile / scalaSource).value.getParentFile / "jvm-native",
      Compile / packageBin / mappings ++= {
        val protoRoot = (LocalRootProject / baseDirectory).value / "third_party"
        val converter = fileConverter.value
        Seq("google/protobuf/json_options.proto", "google/protobuf/json_enumvalue_options.proto")
          .map(name => converter.toVirtualFile((protoRoot / name).toPath) -> name)
      },
      Compile / PB.protoSources := Seq(
        (LocalRootProject / baseDirectory).value / "protobuf"
      )
    )
  )
  .jsPlatform(
    scalaVersions = Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      libraryDependencies += protobufRuntimeScala.value,
      scalajsSourceMaps,
      Compile / unmanagedResourceDirectories += (LocalRootProject / baseDirectory).value / "third_party",
      Compile / unmanagedSourceDirectories += (Compile / scalaSource).value.getParentFile / "js-native",
      scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.CommonJSModule))
    )
  )
  .nativePlatform(
    scalaVersions = Seq(Scala212, Scala213, Scala3),
    settings = sharedNativeSettings ++ Seq(
      libraryDependencies += protobufRuntimeScala.value,
      Compile / unmanagedResourceDirectories += (LocalRootProject / baseDirectory).value / "third_party",
      Compile / unmanagedSourceDirectories += (Compile / scalaSource).value.getParentFile / "js-native",
      Compile / unmanagedSourceDirectories += (Compile / scalaSource).value.getParentFile / "jvm-native",
      Test / sources ~= { files =>
        // TODO
        val exclude = Set(
          "TokenizerSpec.scala",
          "ParserSpec.scala",
          "FileDescriptorSpec.scala"
        )
        files.filterNot(f => exclude(f.getName))
      }
    )
  )

lazy val runtimeJVM2_12 = runtime.jvm(Scala212)

lazy val grpcRuntime = (projectMatrix in file("scalapb-runtime-grpc"))
  .defaultAxes()
  .dependsOn(runtime)
  .settings(commonSettings)
  .jvmPlatform(scalaVersions = Seq(Scala212, Scala213, Scala3))
  .settings(
    name := "scalapb-runtime-grpc",
    testFrameworks += new TestFramework("munit.Framework"),
    libraryDependencies ++= Seq(
      grpcStub,
      grpcProtobuf,
      munit.value % "test",
      mockitoCore % "test"
    ),
    scalacOptions ++= {
      CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((2, _)) =>
          Seq("-Wconf:msg=could not find MODULE in enum ElementType:s")
        case _ => Seq.empty
      }
    },
    mimaPreviousArtifacts := Set(
      "com.thesamet.scalapb" %% "scalapb-runtime-grpc" % MimaPreviousVersion
    )
  )

lazy val grpcRuntimeJVM2_12 = grpcRuntime.jvm(Scala212)

lazy val compilerPlugin = (projectMatrix in file("compiler-plugin"))
  .defaultAxes()
  .settings(commonSettings)
  .settings(
    libraryDependencies ++= Seq(
      protocGen,
      "com.google.protobuf" % "protobuf-java" % protobufCompilerVersion % "protobuf",
      protocCacheCoursier   % "test",
      scalaTest.value       % "test"
    ),
    mimaPreviousArtifacts  := Set("com.thesamet.scalapb" %% "compilerplugin" % MimaPreviousVersion),
    mimaBinaryIssueFilters := Seq(
      ProblemFilters.exclude[ReversedMissingMethodProblem]("scalapb.options.*"),
      ProblemFilters.exclude[DirectMissingMethodProblem]("scalapb.compiler.GeneratorParams.*"),
      ProblemFilters.exclude[DirectMissingMethodProblem]("scalapb.gen.*"),
      ProblemFilters.exclude[DirectMissingMethodProblem](
        "scalapb.compiler.ProtobufGenerator.generateMessageCompanionMatcher"
      ),
      ProblemFilters.exclude[DirectMissingMethodProblem](
        "scalapb.compiler.ProtobufGenerator.generateTypeMappers"
      )
    ),
    PB.protocVersion     := protobufCompilerVersion,
    Compile / PB.targets := Seq(
      PB.gens.java(protobufCompilerVersion) -> (Compile / sourceManaged).value / "java_out"
    ),
    Compile / PB.protoSources := Seq((LocalRootProject / baseDirectory).value / "protobuf"),
    Compiler.generateVersionFile,
    Compiler.generateEncodingFile
  )
  .jvmPlatform(Seq(Scala212, Scala213, Scala3))

lazy val compilerPluginJVM2_12 = compilerPlugin.jvm(Scala212)

lazy val compilerPluginJVM2_13 = compilerPlugin.jvm(Scala213)

lazy val scalapbc = (projectMatrix in file("scalapbc"))
  .defaultAxes()
  .dependsOn(compilerPlugin)
  .enablePlugins(JavaAppPackaging)
  .jvmPlatform(scalaVersions = Seq(Scala212, Scala213))
  .settings(commonSettings)
  .settings(
    libraryDependencies ++= coursierSecurityDependencies,
    libraryDependencies ++= Seq(
      coursier,
      protocCacheCoursier
    ),
    /** Originally, we had scalapb.ScalaPBC as the only main class. Now when we added scalapb-gen,
      * we start to take advantage over sbt-native-package ability to create multiple scripts. As a
      * result the name of the executable it generates became scala-pbc. To avoid breakage we create
      * under the scalapb.scripts the scripts with the names we would like to feed into
      * scala-native-packager. We keep the original scalapb.ScalaPBC to not break integrations that
      * use it (maven, pants), but we still want to exclude it below so a script named scala-pbc is
      * not generated for it.
      */
    Compile / discoveredMainClasses := (Compile / discoveredMainClasses).value
      .filter(_.startsWith("scalapb.scripts.")),
    Compile / mainClass := Some("scalapb.scripts.scalapbc"),
    maintainer          := "thesamet@gmail.com"
  )

lazy val protocGenScala =
  protocGenProject("protoc-gen-scala", compilerPluginJVM2_12)
    .settings(
      commonSettings,
      Compile / mainClass := Some("scalapb.ScalaPbCodeGenerator")
    )

lazy val protocGenScalaNativeImage =
  (project in file("protoc-gen-scala-native-image"))
    .enablePlugins(NativeImagePlugin)
    .dependsOn(compilerPluginJVM2_13)
    .settings(
      name              := "protoc-gen-scala-native-image",
      scalaVersion      := Scala213,
      nativeImageOutput := {
        given xsbti.FileConverter = fileConverter.value
        sbtcompat.PluginCompat.toArtifactPath(file("target") / "protoc-gen-scala")
      },
      nativeImageOptions ++= Seq(
        "-H:ReflectionConfigurationFiles=" + baseDirectory.value + "/native-image-config/reflect-config.json",
        "-H:Name=protoc-gen-scala"
      ) ++ (
        if System.getProperty("os.name").toLowerCase.contains("linux") then
          Seq("--static", "--no-fallback")
        else Seq.empty
      ),
      publish / skip      := true,
      Compile / mainClass := Some("scalapb.ScalaPbCodeGenerator")
    )

lazy val ScalaSources  = GeneratorAxis("", "scalagen")
lazy val Scala3Sources = GeneratorAxis("Scala3Sources", "scala3sources")

lazy val proptest = (projectMatrix in file("proptest"))
  .dependsOn(compilerPlugin % "compile->compile;test->test", runtime, grpcRuntime)
  .defaultAxes()
  .customRow(
    scalaVersions = Seq(Scala212, Scala213, Scala3),
    axisValues = Seq(ScalaSources, VirtualAxis.jvm),
    settings = Seq()
  )
  .customRow(
    scalaVersions = Seq(Scala3),
    axisValues = Seq(Scala3Sources, VirtualAxis.jvm),
    settings = Seq(
      Test / javaOptions += "-Dscala3_sources"
    )
  )
  .settings(commonSettings)
  .settings(dependencyOverrides ++= grpcNettyOverrides)
  .settings(
    publishArtifact := false,
    publishTo := Some(Resolver.file("Unused transient repository", file("target/unusedrepo"))),
    libraryDependencies ++= Seq(
      protobufJava,
      grpcNetty                     % "test",
      grpcProtobuf                  % "test",
      protocCacheCoursier           % "test",
      scalaTest.value               % "test",
      scalaTestPlusScalaCheck.value % "test"
    ),
    libraryDependencies ++= (if !isScala3.value then
                               Seq("org.scala-lang" % "scala-compiler" % scalaVersion.value)
                             else
                               Seq(
                                 "org.scala-lang" %% "scala3-compiler" % scalaVersion.value,
                                 "org.scala-lang" %% "scala3-library"  % scalaVersion.value
                               )),
    publish / skip       := true,
    Test / fork          := true,
    Test / baseDirectory := (LocalRootProject / baseDirectory).value,
    Test / javaOptions ++= Seq("-Xmx2G", "-XX:MetaspaceSize=256M"),
    scalacOptions ++= {
      CrossVersion.partialVersion(scalaVersion.value) match {
        case Some((2, _)) =>
          Seq(
            "-Wconf:msg=[Uu]nused&origin=scala[.]collection[.]compat._:s",
            "-Wconf:cat=deprecation&msg=.*[dD]eprecatedLegacyJsonFieldConflicts:s",
            "-Wconf:msg=could not find MODULE in enum ElementType:s"
          )
        case _ => Seq.empty // Scala 2.12 or other (e.g. pre-2.13)
      }
    }
  )

lazy val lenses = (projectMatrix in file("lenses"))
  .defaultAxes()
  .settings(commonSettings)
  .settings(
    name := "lenses",
    testFrameworks += new TestFramework("munit.Framework"),
    libraryDependencies ++= Seq(
      munit.value % "test"
    ),
    mimaPreviousArtifacts := Set("com.thesamet.scalapb" %% "lenses" % MimaPreviousVersion),
    // Intentional 1.0.0 API change: generated lenses share an abstract base (#1581).
    mimaBinaryIssueFilters += ProblemFilters.exclude[AbstractClassProblem](
      "scalapb.lenses.ObjectLens"
    )
  )
  .jvmPlatform(
    scalaVersions = Seq(Scala212, Scala213, Scala3)
  )
  .jsPlatform(
    scalaVersions = Seq(Scala212, Scala213, Scala3),
    settings = scalajsSourceMaps ++ Seq(
      scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.CommonJSModule))
    )
  )
  .nativePlatform(
    scalaVersions = Seq(Scala212, Scala213, Scala3),
    settings = sharedNativeSettings
  )

lazy val lensesJVM2_12 = lenses.jvm(Scala212)

val e2eCommonSettings = commonSettings ++ Seq(
  dependencyOverrides ++= grpcNettyOverrides,
  publish / skip := true,
  javacOptions ++= Seq("-Xlint:deprecation"),
  libraryDependencies ++= Seq(
    grpcInprocess,
    grpcNetty,
    grpcProtobuf,
    grpcServices,
    grpcServices % "protobuf",
    protobufJava % "protobuf", // Match descriptor.proto feature values to the compiler/runtime.
    annotationApi,
    cats,
    (scalaTest.value               % "test"),
    (scalaTestPlusScalaCheck.value % "test")
  ),
  Compile / PB.recompile := true, // always regenerate protos, not cache
  scalacOptions ++= {
    CrossVersion.partialVersion(scalaVersion.value) match {
      case Some((2, _)) =>
        Seq(
          "-Wconf:msg=[uU]nused&origin=com.thesamet.pb.MisplacedMapper.weatherMapper:s",
          "-Wconf:cat=deprecation&src=.*custom_options.*:s",
          "-Wconf:cat=deprecation&src=.*CustomAnnotationProto.scala.*:s",
          "-Wconf:cat=deprecation&origin=.*ServerReflectionProto.*:s",
          "-Wconf:msg=Unused import:s,origin=com.thesamet.proto.e2e.custom_options_use.FooMessage:s",
          "-Wconf:msg=could not find MODULE in enum ElementType:s"
        )
      case _ => Seq.empty
    }
  },
  // In-process protoc generators share sbt 2's Scala 2.13 standard library.
  codeGenClasspath := (compilerPluginJVM2_13 / Compile / fullClasspath).value
)

lazy val e2eGrpc = (projectMatrix in file("e2e-grpc"))
  .defaultAxes()
  .dependsOn(runtime, grpcRuntime)
  .enablePlugins(LocalCodeGenPlugin)
  .jvmPlatform(Seq(Scala212, Scala213, Scala3))
  .settings(e2eCommonSettings)
  .settings(
    libraryDependencies += grpcProtocGen.asProtocPlugin(),
    Compile / PB.protoSources += (Compile / PB.externalIncludePath).value / "grpc" / "reflection",
    Compile / PB.targets := Seq(
      PB.gens.java(versions.protobuf) -> (Compile / sourceManaged).value,
      PB.gens.plugin("grpc-java")     -> (Compile / sourceManaged).value,
      (
        genModule("scalapb.ScalaPbCodeGenerator$"),
        Seq("grpc", "java_conversions")
      ) -> (Compile / sourceManaged).value
    ),
    codeGenClasspath := (compilerPluginJVM2_13 / Compile / fullClasspath).value
  )

lazy val e2eWithJava = (projectMatrix in file("e2e-withjava"))
  .defaultAxes()
  .dependsOn(runtime)
  .enablePlugins(LocalCodeGenPlugin)
  .settings(e2eCommonSettings)
  .jvmPlatform(
    Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      Compile / PB.targets := Seq(
        PB.gens.java(versions.protobuf) -> (Compile / sourceManaged).value,
        (
          genModule("scalapb.ScalaPbCodeGenerator$"),
          Seq("java_conversions")
        ) -> (Compile / sourceManaged).value
      )
    )
  )
  .jsPlatform(
    Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      Compile / PB.includePaths += (LocalRootProject / baseDirectory).value / "protobuf",
      Compile / PB.targets := Seq(
        (genModule("scalapb.ScalaPbCodeGenerator$")) -> (Compile / sourceManaged).value
      ),
      // Java interop only: enables java_conversions in the proto file itself.
      Compile / PB.generate / excludeFilter := (Compile / PB.generate / excludeFilter).value ||
        "lazy_utf8_string_fields_java.proto",
      Test / unmanagedSources / excludeFilter := (Test / unmanagedSources / excludeFilter).value ||
        "LazyUtf8StringFieldsJavaSpec.scala"
    )
  )

lazy val e2e = (projectMatrix in file("e2e"))
  .defaultAxes()
  .dependsOn(runtime, e2eWithJava)
  .enablePlugins(LocalCodeGenPlugin)
  .jvmPlatform(
    Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      Test / unmanagedSourceDirectories += (Test / scalaSource).value.getParentFile / (if isScala3.value
                                                                                       then
                                                                                         "scalajvm-3"
                                                                                       else
                                                                                         "scalajvm-2"),
      Compile / PB.targets := Seq(
        genModule("scalapb.ScalaPbCodeGenerator$") -> (Compile / sourceManaged).value
      )
    )
  )
  .customRow(
    scalaVersions = Seq(Scala3),
    axisValues = Seq(Scala3Sources, VirtualAxis.jvm),
    settings = Seq(
      Test / unmanagedSourceDirectories += (Test / scalaSource).value.getParentFile / "scalajvm-3",
      Test / unmanagedSourceDirectories += (Test / scalaSource).value.getParentFile / "scalajvm-3-source",
      scalacOptions ++= Seq("-source", "future"),
      Test / scalacOptions --= Seq("-source", "future"),
      Compile / PB.targets := Seq(
        (
          genModule("scalapb.ScalaPbCodeGenerator$"),
          Seq("scala3_sources")
        ) -> (Compile / sourceManaged).value
      )
    )
  )
  .jsPlatform(
    Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      Compile / PB.includePaths += (LocalRootProject / baseDirectory).value / "protobuf",
      Compile / PB.targets := Seq(
        genModule("scalapb.ScalaPbCodeGenerator$") -> (Compile / sourceManaged).value
      )
    )
  )
  .settings(e2eCommonSettings)
  .settings(
    Compile / PB.protoSources ++= (if isScala3.value then
                                     Seq(sourceDirectory.value / "main" / "protobuf-scala3")
                                   else Nil),
    Compile / PB.protocOptions += "--experimental_allow_proto3_optional"
  )

lazy val e2eJson = (projectMatrix in file("e2e-json"))
  .defaultAxes()
  .dependsOn(runtime)
  .enablePlugins(LocalCodeGenPlugin)
  .jvmPlatform(
    Seq(Scala212, Scala213, Scala3),
    settings = Seq(
      Compile / PB.targets := Seq(
        genModule("scalapb.ScalaPbCodeGenerator$") -> (Compile / sourceManaged).value
      )
    )
  )
  .settings(commonSettings)
  .settings(
    publish / skip         := true,
    Compile / PB.recompile := true,
    // In-process protoc generators share sbt 2's Scala 2.13 standard library.
    codeGenClasspath := (compilerPluginJVM2_13 / Compile / fullClasspath).value,
    libraryDependencies ++= Seq(
      protobufJava % "protobuf", // Match descriptor.proto feature values to the compiler/runtime.
      scalaTest.value % Test
    ),
    libraryDependencies += ("com.thesamet.scalapb" %% "scalapb-json4s" % versions.scalapbJson4s % Test)
      .exclude("com.thesamet.scalapb", "scalapb-runtime_" + scalaBinaryVersion.value)
  )

lazy val conformance = (projectMatrix in file("conformance"))
  .defaultAxes()
  .dependsOn(runtime)
  .enablePlugins(LocalCodeGenPlugin)
  .jvmPlatform(
    Seq(Scala213)
  )
  .settings(
    Compile / PB.protoSources += (LocalRootProject / baseDirectory).value / "conformance" / "upstream" / "editions",
    Compile / PB.includePaths += (LocalRootProject / baseDirectory).value / "third_party",
    Compile / PB.targets := Seq(
      genModule("scalapb.ScalaPbCodeGenerator$") -> (Compile / sourceManaged).value,
      PB.gens.java(versions.protobuf)            -> (Compile / sourceManaged).value
    ),
    codeGenClasspath := (compilerPluginJVM2_13 / Compile / fullClasspath).value,
    libraryDependencies ++= Seq(
      munit.value % Test,
      protobufJavaUtil,
      ("com.thesamet.scalapb" %% "scalapb-json4s" % versions.scalapbJson4s).exclude(
        "com.thesamet.scalapb",
        "scalapb-runtime_2.13"
      )
    ),
    testFrameworks += new TestFramework("munit.Framework"),
    maintainer                            := "thesamet@gmail.com",
    Compile / mainClass                   := Some("scalapb.ConformanceScala"),
    assemblyJarName                       := "conformance",
    assembly / assemblyPrependShellScript := Some(defaultUniversalScript(shebang = true)),
    assembly / assemblyMergeStrategy      := {
      case x if x.endsWith("module-info.class") => MergeStrategy.discard
      case x                                    =>
        val oldStrategy = (assembly / assemblyMergeStrategy).value
        oldStrategy(x)
    }
  )

lazy val docs = project
  .enablePlugins(MdocPlugin, DocusaurusPlugin, ScalaUnidocPlugin, LocalCodeGenPlugin)
  .dependsOn(runtimeJVM2_12)
  .settings(commonSettings)
  .settings(
    publish / skip     := true,
    scalaVersion       := Scala212,
    crossScalaVersions := Seq(Scala212),
    libraryDependencies ++= Seq(
      "com.thesamet.scalapb" %% "scalapb-json4s"         % "0.11.0",
      "com.thesamet.scalapb" %% "sparksql35-scalapb0_11" % "1.0.4",
      "org.apache.spark"     %% "spark-sql"              % "3.5.9",
      "com.lihaoyi"          %% "ujson"                  % "0.9.0",
      "com.lihaoyi"          %% "os-lib"                 % "0.5.0"
    ),
    libraryDependencies ++= docsSecurityDependencies,
    excludeDependencies += ExclusionRule("org.lz4", "lz4-java"),
    // Compile the schemas shown in the guides with this checkout's generator.
    codeGenClasspath          := (compilerPluginJVM2_13 / Compile / fullClasspath).value,
    Compile / PB.protoSources := Seq((Compile / sourceDirectory).value / "guide-protobuf"),
    Compile / PB.targets      := Seq(
      genModule("scalapb.ScalaPbCodeGenerator$") -> (Compile / sourceManaged).value
    ),
    mdocIn := baseDirectory.value / "src" / "main" / "markdown",
    // Keep the output path stable for Docusaurus across sbt versions.
    mdocOut := baseDirectory.value / "target" / "mdoc",
    cleanFiles += mdocOut.value,
    // mdoc runs Spark directly, bypassing spark-submit's Java 17 module options.
    Compile / run / fork := true,
    Compile / javaOptions ++= Seq(
      "java.lang",
      "java.lang.invoke",
      "java.lang.reflect",
      "java.io",
      "java.net",
      "java.nio",
      "java.util",
      "java.util.concurrent",
      "java.util.concurrent.atomic",
      "jdk.internal.ref",
      "sun.nio.ch",
      "sun.nio.cs",
      "sun.security.action",
      "sun.util.calendar"
    ).map(module => s"--add-opens=java.base/$module=ALL-UNNAMED") ++ Seq(
      "--add-opens=java.security.jgss/sun.security.krb5=ALL-UNNAMED",
      "-Djdk.reflect.useDirectMethodHandle=false"
    ),
    ScalaUnidoc / unidoc / unidocProjectFilter := inProjects(
      lensesJVM2_12,
      runtimeJVM2_12,
      grpcRuntimeJVM2_12
    ),
    ScalaUnidoc / unidoc / target := (LocalRootProject / baseDirectory).value / "website" / "static" / "api",
    cleanFiles += (ScalaUnidoc / unidoc / target).value,
    docusaurusCreateSite     := docusaurusCreateSite.dependsOn(Compile / unidoc).value,
    docusaurusPublishGhpages := docusaurusPublishGhpages.dependsOn(Compile / unidoc).value,
    mdocVariables            := Map(
      "scalapb"              -> "1.0.0",
      "scalapb_latest"       -> "1.0.0",
      "scala3"               -> Dependencies.Scala3,
      "sbt_protoc"           -> "1.1.0",
      "protoc"               -> versions.protobuf,
      "sparksql_scalapb"     -> "1.0.4",
      "sparksql_scalapb_1_0" -> "1.1.0",
      "scalapb_validate"     -> "0.4.0"
    ),
    // scalameta tree's uses ScalaPB 0.10.x, which is "sufficiently binary compatible".
    libraryDependencySchemes += "com.thesamet.scalapb" %% "scalapb-runtime" % "always"

    /*
    ghpagesCleanSite / includeFilter := GlobFilter(
      (ghpagesRepository.value / "README.md").getCanonicalPath
    )
     */
  )

// Override with -Dscalapb.benchmark.baseline=<released version> when starting sbt.
val benchmarkBaselineVersion = sys.props.getOrElse("scalapb.benchmark.baseline", "0.11.21")

lazy val benchmarkCompiler = (project in file("benchmarks/compiler"))
  .settings(
    publish / skip                                := true,
    scalaVersion                                  := Scala213,
    libraryDependencies += "com.thesamet.scalapb" %% "compilerplugin" % benchmarkBaselineVersion
  )

// protoc 37 Java output requires descriptor helpers absent from the released ScalaPB runtime.
val benchmarkProtocVersion = "4.36.2"

lazy val benchmarkSettings = Seq(
  publish / skip   := true,
  PB.protocVersion := benchmarkProtocVersion,
  // Use the same schema for both generators. Older generators ignore unknown ScalaPB options.
  Compile / PB.includePaths += (LocalRootProject / baseDirectory).value / "protobuf",
  Compile / PB.targets := Seq(
    PB.gens.java(benchmarkProtocVersion)       -> (Compile / sourceManaged).value,
    genModule("scalapb.ScalaPbCodeGenerator$") -> (Compile / sourceManaged).value
  ),
  libraryDependencies ++= Seq(protobufJava, protobufJava % "protobuf"),
  Jmh / parallelExecution := false,
  // sbt-jmh 0.4.9 moved generated classes out of Compile's class directory.
  // Compile them locally so a pre-upgrade cache entry cannot restore them to the old location.
  Jmh / compile / cacheStores := Nil
)

lazy val benchmarkLocal = (projectMatrix in file("benchmarks"))
  .defaultAxes()
  .dependsOn(runtime)
  .enablePlugins(JmhPlugin, LocalCodeGenPlugin)
  .jvmPlatform(Seq(Scala212, Scala213, Scala3))
  .settings(benchmarkSettings)
  .settings(
    Compile / unmanagedSourceDirectories += (Compile / sourceDirectory).value / "scala-local",
    codeGenClasspath := (compilerPluginJVM2_13 / Compile / fullClasspath).value
  )

lazy val benchmarkBaseline = (projectMatrix in file("benchmarks"))
  .defaultAxes()
  .enablePlugins(JmhPlugin, LocalCodeGenPlugin)
  .jvmPlatform(Seq(Scala212, Scala213, Scala3))
  .settings(benchmarkSettings)
  .settings(
    codeGenClasspath := (benchmarkCompiler / Compile / fullClasspath).value,
    libraryDependencies += "com.thesamet.scalapb" %% "scalapb-runtime" % benchmarkBaselineVersion
  )
