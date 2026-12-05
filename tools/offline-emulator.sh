#!/usr/bin/env bash
# Disposable emulator only. Both APKs must already be installed.
set -euo pipefail
: "${OLT_DISPOSABLE_AVD:?Set to the dedicated AVD name}"
serial=${1:?Pass emulator serial}
[[ "$serial" == emulator-* ]]
a() { adb -s "$serial" "$@"; }
[[ "$(a emu avd name | tr -d '\r' | head -1)" == "$OLT_DISPOSABLE_AVD" ]]
initial=$(a shell settings get global airplane_mode_on | tr -d '\r')
[[ "$initial" == 0 ]] || { echo "Start with airplane mode off"; exit 2; }
runner=org.openlearntube.android.test/androidx.test.runner.AndroidJUnitRunner
phase() {
  local out
  out=$(a shell am instrument -w -e class "org.openlearntube.SessionTest#$1" -e oltPhase "$2" "$runner")
  printf '%s\n' "$out"; grep -Eq '^OK \(1 test\)' <<<"$out"
}
phase seedOfflinePacks seed
a shell cmd connectivity airplane-mode enable
trap 'a shell cmd connectivity airplane-mode disable' EXIT
a shell am force-stop org.openlearntube.android
phase reopenOfflinePacks offline
