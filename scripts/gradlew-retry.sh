#!/usr/bin/env bash
# Retries transient Gradle dependency-download failures (such as Maven Central HTTP 429) while
# still failing fast on compile, lint, or test failures that never resolve by retrying.
set -euo pipefail

for attempt in 1 2 3; do
  set +e
  ./gradlew "$@"
  rc=$?
  set -e
  if [ "$rc" -eq 0 ]; then
    exit 0
  fi
  if [ "$attempt" -eq 3 ]; then
    exit "$rc"
  fi
  sleep $((attempt * 20))
done
