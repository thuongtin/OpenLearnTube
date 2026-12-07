#!/usr/bin/env bash
# New API 36 AVD only. APKs are normal debug artifacts; no lab resolver, CA or DB import.
set -euo pipefail
: "${OLT_DISPOSABLE_AVD:?Specify your new OLT_Library_* AVD by name}"
serial=${1:?Explicit emulator serial required}; apk=${2:?App APK required}; tests=${3:?Test APK required}
[[ "$serial" =~ ^emulator-[0-9]+$ && "$OLT_DISPOSABLE_AVD" == OLT_Library_* ]]
a(){ adb -s "$serial" "$@"; }
guard(){
  [[ "$(a emu avd name | tr -d '\r' | head -1)" == "$OLT_DISPOSABLE_AVD" &&
     "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 &&
     "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == 36 ]]
}
guard
pkg=org.openlearntube.android
[[ -z "$(a shell pm list packages --user 0 "$pkg")" ]] || { echo 'Use a fresh dedicated AVD'; exit 2; }
[[ -f "$apk" && -f "$tests" ]]
a install --user 0 "$apk"; a install --user 0 "$tests"
# Exercise the real offline-pack row on a fresh app before seeding Library data.
# Keep this separate from the six cold-persistence stages and their Room fixtures.
guard
viewport_rc=0
viewport=$(a shell am instrument -w -e g4Viewport 1 -e class org.openlearntube.PackViewportUiTest \
  "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r') || viewport_rc=$?
printf '%s\n' "$viewport"
# Keep the fixture's restricted logs even when ADB or JUnit returns a failure.
viewport_log_rc=0
if guard; then
  a logcat -d -s 'OLT-PackViewport:I' '*:S' || {
    viewport_log_rc=$?
    printf 'Viewport diagnostics unavailable: logcat failed.\n' >&2
  }
else
  viewport_log_rc=1
  printf 'Viewport diagnostics unavailable: AVD identity or transport changed.\n' >&2
fi
if ((viewport_rc != 0)); then exit "$viewport_rc"; fi
grep -Fxq 'OK (1 test)' <<<"$viewport"
if ((viewport_log_rc != 0)); then exit "$viewport_log_rc"; fi
guard
a shell pm clear --user 0 "$pkg" | tr -d '\r' | grep -Fxq 'Success'
# Separate caption-fixture case. Reset this owned AVD app before the cold-persistence suite.
guard
captions=$(a shell am instrument -w -e g4CaptionManifest true -e class org.openlearntube.PackCaptionManifestUiTest   "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')
printf '%s\n' "$captions"
a logcat -d -s 'OLT-PackCaptions:I' '*:S'
grep -Fxq 'OK (3 tests)' <<<"$captions"
guard
a shell pm clear --user 0 "$pkg" | tr -d '\r' | grep -Fxq 'Success'
# The digest probe owns its one sparse MP4 and removes it before returning.
guard
digest=$(a shell am instrument -w -e oltDigest 1 -e class org.openlearntube.PackDigestCancellationTest \
  "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')
printf '%s\n' "$digest"
a logcat -d -s 'OLT-Digest:I' '*:S' | tee digest-evidence.txt
grep -Fxq 'OK (1 test)' <<<"$digest"
grep -Eq 'cancelAtBytes=[1-9][0-9]* fileBytes=268478010 settledMs=[0-9]+ openReturned=false' digest-evidence.txt
grep -Fq 'originalPackStillOpens=true originalBytes=42554' digest-evidence.txt
for stage in seed edit clearHistory deleteOne clearNotebook coldFinal; do
  guard
  a shell am force-stop --user 0 "$pkg"
  if [[ "$stage" == coldFinal ]]; then
    # Keep the heading and the row independent at 320x480 dp and 200% text.
    a shell wm size 640x960
    a shell wm density 320
    a shell settings put system font_scale 2.0
    [[ "$(a shell settings get system font_scale | tr -d '\r')" == 2.0 ]]
  fi
  printf 'Library stage=%s\n' "$stage"
  result=$(a shell am instrument -w -e libraryFixture yes -e class "org.openlearntube.LibraryActionsUiTest#$stage" "$pkg.test/androidx.test.runner.AndroidJUnitRunner")
  printf '%s\n' "$result"
  if ! grep -Eq '^OK \(1 test\)' <<<"$result"; then
    a logcat -d -s 'OLT-Library:I' '*:S' || true
    exit 1
  fi
done
a logcat -d -s OLT-Library:I

# Keep that compact viewport for the separate study test before teardown.
guard
study=$(a shell am instrument -w -e studyPromptViewport true -e class org.openlearntube.StudyPromptViewportTest \
  "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')
printf '%s\n' "$study"
a logcat -d -s 'OLT-PromptViewport:I' '*:S'
grep -Fxq 'OK (3 tests)' <<<"$study"
