#!/usr/bin/env bash
set -e

# Use the build's Scala 3 baseline unless CI selects a newer compiler.
if [[ -z ${SCALA_FUTURE_VERSION:-} ]]; then
    sbt proptestScala3SourcesJVM3/test
else
    sbt "project proptestScala3SourcesJVM3; \
         set scalaVersion := \"${SCALA_FUTURE_VERSION}\"; \
         set scalacOptions := scalacOptions.value.filterNot(_.startsWith(\"-release:\")) :+ \"-release:17\"; \
         test"
fi
