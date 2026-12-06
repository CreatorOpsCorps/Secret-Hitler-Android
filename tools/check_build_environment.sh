#!/usr/bin/env bash
# Report the actual Android/JVM build prerequisites. No credentials or installs.
set -uo pipefail
failures=0
fail() { printf 'ERROR: %s\n' "$*" >&2; failures=$((failures+1)); }
ok() { printf 'OK: %s\n' "$*"; }

java_out="$(java -version 2>&1)" || fail "java unavailable"
printf '%s\n' "$java_out"
if grep -Eq 'version "17([.]|")' <<<"$java_out"; then ok "JDK 17"; else fail "JDK 17 required"; fi
if command -v gradle >/dev/null; then
  gradle_out="$(gradle --version 2>&1)" || fail "gradle --version failed"
  printf '%s\n' "$gradle_out"
  if grep -Eq '^Gradle 8[.]9[[:space:]]*$' <<<"$gradle_out"; then ok "Gradle 8.9"; else fail "Gradle 8.9 required"; fi
else
  fail "Gradle missing from PATH"
fi
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$sdk" ]]; then
  fail "ANDROID_HOME or ANDROID_SDK_ROOT not set"
else
  [[ -s "$sdk/platforms/android-35/android.jar" ]] && ok "Android API 35" || fail "Missing platforms;android-35"
  for tool in aapt apksigner; do
    [[ -x "$sdk/build-tools/35.0.0/$tool" ]] && ok "build-tools 35.0.0: $tool" || fail "Missing build-tools;35.0.0: $tool"
  done
fi
if command -v python3 >/dev/null; then ok "Python 3"; else fail "Python 3 missing"; fi
if command -v unzip >/dev/null; then ok "unzip"; else fail "unzip missing"; fi
if (( failures )); then printf 'BUILD_ENVIRONMENT_NOT_READY: %d check(s) failed\n' "$failures" >&2; exit 1; fi
printf 'BUILD_ENVIRONMENT_READY\n'
