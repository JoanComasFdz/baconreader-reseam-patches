#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 JoanComasFdz
# SPDX-License-Identifier: GPL-3.0-only
#
# Runs a command, and runs it again, up to 3 times 30 s apart, when it failed downloading: package and file servers
# refuse a download now and then, which fails a build that would pass (2026-12-06: Maven Central answered "429 Too Many
# Requests" for reseam-patch-sdk, and no release came out until 2026-12-13; the same week GitHub refused the Morphe
# repo's downloads). A failure that isn't a download, such as a compile error, fails at once.
#
#   .github/scripts/retry-download.sh ./gradlew bundle --no-daemon

set -uo pipefail

# What a failed download prints: Gradle's, and curl's or the server's HTTP status.
download_failed='Could not resolve|was not found in any of the following sources|Could not GET|Could not HEAD|Received status code|HTTP [45][0-9][0-9]|returned error: [45][0-9][0-9]|curl: \((6|7|18|28|35|52|56)\)|connection reset|timed out'
attempts=3
log="$(mktemp)"
trap 'rm -f "$log"' EXIT

for attempt in $(seq 1 "$attempts"); do
  "$@" 2>&1 | tee "$log"
  status=${PIPESTATUS[0]}
  if [ "$status" -eq 0 ]; then
    exit 0
  fi
  if [ "$attempt" -eq "$attempts" ] || ! grep -qE "$download_failed" "$log"; then
    exit "$status"
  fi
  echo "::warning::A download failed (attempt $attempt of $attempts, exit $status); trying again in 30 s: $*"
  sleep 30
done
