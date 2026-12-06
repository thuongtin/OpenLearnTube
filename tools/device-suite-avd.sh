#!/usr/bin/env bash
set -euo pipefail

[[ $# == 3 && "$1" =~ ^emulator-[0-9]+$ && -r "$2" && -r "$3" ]]
serial=$1
a() { adb -s "$serial" "$@"; }
[[ "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 69
out=device-suite-evidence
mkdir -p "$out"
a shell getprop ro.build.fingerprint > "$out/guest-fingerprint.txt"

capture_failure() {
    code=$?
    trap - EXIT
    if (( code != 0 )); then
        a logcat -d -b crash -v threadtime > "$out/guest-crash.log" 2>&1 || true
        a logcat -d -b system -v threadtime -s 'ActivityManager:W' 'WindowManager:W' 'SystemServer:W' '*:S' \
            > "$out/guest-system.log" 2>&1 || true
        a logcat -d -b main -v threadtime -s 'AndroidRuntime:E' 'OLT-Quiz:I' 'OLT-QuizSample:I' 'OLT-OpenRace:I' 'OLT-LookupDraft:I' '*:S' \
            > "$out/app-stages.log" 2>&1 || true
    fi
    exit "$code"
}
trap capture_failure EXIT

if [[ "${OLT_EXPECT_AOSP_API24:-}" == 1 ]]; then
    [[ "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == 24 ]] || exit 69
    known_packages=$(a shell pm list packages --user 0 | tr -d '\r')
    if grep -Eq '^package:com\.google\.android\.(gms|gsf|apps\.messaging)$|^package:com\.android\.vending$' <<<"$known_packages"; then
        echo 'AOSP control contains a Google package; refusing to count this run as the AOSP control.' >&2
        exit 69
    fi
    echo 'AOSP control: API 24, no Google Play Services, Play Store or Google Messages.' | tee "$out/guest-control.txt"
fi

a install --user 0 "$2"
a install --user 0 "$3"
a shell am instrument -w org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner \
    | tr -d '\r' | tee "$out/junit.txt"
grep -Eq '^OK \([1-9][0-9]* tests?\)$' "$out/junit.txt"
! grep -Eq '^(FAILURES!!!|INSTRUMENTATION_(ABORTED|FAILED):)|shortMsg=Process crashed' "$out/junit.txt"
