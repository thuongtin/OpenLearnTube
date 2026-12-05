#!/usr/bin/env bash
set -euo pipefail
[[ $# == 1 && "$1" == emulator-* ]]
serial=$1
a() { adb -s "$serial" "$@"; }
[[ "$(a emu avd name | head -1 | tr -d '\r')" == OLT_Quiz_Diagnostic ]]
[[ "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
[[ "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == 24 ]]
root=quiz-probe-output
mkdir -p "$root"
a shell wm size > "$root/display.txt"
a shell wm density >> "$root/display.txt"
a install --user 0 app/build/outputs/apk/debug/app-debug.apk
a install --user 0 app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
failures=0
for run in {1..8}; do
  a shell pm clear org.openlearntube.android | grep -Fx Success
  a logcat -c
  # Preserve full-suite ordering from the original failure; do not rerun a failed assertion within the suite.
  a shell am instrument -w org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner | tr -d '\r' | tee "$root/junit-$run.txt"
  a logcat -d -s 'OLT-Quiz:I' 'OLT-QuizProbe:I' 'AndroidRuntime:E' '*:S' > "$root/markers-$run.txt"
  if ! grep -Eq '^OK \(34 tests\)$' "$root/junit-$run.txt"; then failures=$((failures+1)); fi
done
printf 'suites=8 failures=%s\n' "$failures" | tee "$root/summary.txt"
[[ "$failures" == 0 ]]
