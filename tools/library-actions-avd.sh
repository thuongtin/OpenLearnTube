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
for stage in seed edit clearHistory deleteOne clearNotebook coldFinal; do
  guard
  a shell am force-stop --user 0 "$pkg"
  result=$(a shell am instrument -w -e libraryFixture yes -e class "org.openlearntube.LibraryActionsUiTest#$stage" "$pkg.test/androidx.test.runner.AndroidJUnitRunner")
  printf '%s\n' "$result"
  grep -Eq '^OK \(1 test\)' <<<"$result"
done
a logcat -d -s OLT-Library:I
