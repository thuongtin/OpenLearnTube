#!/usr/bin/env bash
set -euo pipefail

[[ $# == 3 && "$1" =~ ^emulator-[0-9]+$ && -r "$2" && -r "$3" ]]
serial=$1
aosp=${OLT_EXPECT_AOSP_API24:-}
adb_until() {
    local limit=$1
    shift
    if [[ "$aosp" == 1 ]]; then
        # Bound the client even if the transport or Package Manager stops responding.
        timeout --kill-after=5s "$limit" adb -s "$serial" "$@"
    else
        adb -s "$serial" "$@"
    fi
}
a() { adb_until 30s "$@"; }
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

# Stage updates go to a separate file so a timeout cannot be mistaken for JUnit output.
stage() {
    local name=$1 deadline=$2 rc=0
    shift 2
    printf '%s %s started\n' "$(date -u +%FT%TZ)" "$name" >> "$out/stages.txt"
    adb_until "$deadline" "$@" || rc=$?
    printf '%s %s exit=%s\n' "$(date -u +%FT%TZ)" "$name" "$rc" >> "$out/stages.txt"
    if (( rc != 0 )); then printf '%s failed (exit %s)\n' "$name" "$rc" >&2; fi
    return "$rc"
}

runner=org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
if [[ "$aosp" == 1 ]]; then
    [[ "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == 24 ]] || exit 69
    known_packages=$(stage package_manager 30s shell pm list packages --user 0 | tr -d '\r')
    if grep -Eq '^package:com\.google\.android\.(gms|gsf|apps\.messaging)$|^package:com\.android\.vending$' <<<"$known_packages"; then
        echo 'AOSP control contains a Google package; refusing to count this run as the AOSP control.' >&2
        exit 69
    fi
    echo 'AOSP control: API 24, no Google Play Services, Play Store or Google Messages.' | tee "$out/guest-control.txt"
    # Use a distinct transport path on the old AOSP guest: push the APK before asking
    # Package Manager to install it. The Google APIs comparison path is unchanged.
    stage app_install 120s install --no-streaming --user 0 "$2" 2>&1 | tee "$out/app-install.log"
    stage test_install 120s install --no-streaming --user 0 "$3" 2>&1 | tee "$out/test-install.log"
    stage instrumentation 480s shell am instrument -w "$runner" | tr -d '\r' | tee "$out/junit.txt"
else
    # The Google APIs API 24 image ships Google Messages, which can crash (RejectedExecutionException)
    # or stop responding (StickerSyncService timeout) about ten seconds after boot. Its system dialog
    # then owns input and fails unrelated UI tests (windows=[active:1:android]). The app under test
    # never uses Messages, so stop it before the suite and keep any other crash dialog off screen.
    # Each step is best effort and recorded; the suite itself still decides pass or fail.
    quiet() { { echo "\$ $*"; a shell "$@" 2>&1 | tr -d '\r' || echo "rc=$?"; } >> "$out/guest-quiet.txt"; }
    guest_packages=$(a shell pm list packages --user 0 | tr -d '\r' || true)
    if grep -qx 'package:com.google.android.apps.messaging' <<<"$guest_packages"; then
        quiet pm disable-user --user 0 com.google.android.apps.messaging
    fi
    quiet settings put global hide_error_dialogs 1
    quiet am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
    a install --user 0 "$2"
    a install --user 0 "$3"
    a shell am instrument -w "$runner" | tr -d '\r' | tee "$out/junit.txt"
fi
grep -Eq '^OK \([1-9][0-9]* tests?\)$' "$out/junit.txt"
! grep -Eq '^(FAILURES!!!|INSTRUMENTATION_(ABORTED|FAILED):)|shortMsg=Process crashed' "$out/junit.txt"
