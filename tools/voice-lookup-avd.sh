#!/bin/bash
# Three Android TTS catalogs; fixture module lives only in this disposable checkout.
set -euo pipefail
umask 077
: "${OLT_DISPOSABLE_AVD:?Specify the name of a fresh disposable API 36 AVD}"
s=${1:?Pass an explicit emulator serial}
[[ "$s" =~ ^emulator-[0-9]+$ ]]
a(){ adb -s "$s" "$@"; }
guard(){ [[ "$(a emu avd name | head -1 | tr -d '\r')" == "$OLT_DISPOSABLE_AVD" &&
            "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 &&
            "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == 36 ]]; }
guard
pkg=org.openlearntube.android; engine=lab.openlearn.voice
[[ -z "$(a shell pm list packages --user 0 "$pkg")" && -z "$(a shell pm list packages --user 0 "$engine")" ]]
[[ "$(a shell settings get global airplane_mode_on | tr -d '\r')" == 0 ]]
old=$(a shell settings --user 0 get secure tts_default_synth | tr -d '\r')
tmp=$(mktemp -d); changed=0; airplane=0; stage=setup
cleanup(){
  local rc=$?
  trap - EXIT
  if guard; then
    if ((rc != 0)); then
      printf 'Voice fixture failed: stage=%s exit=%s\n' "$stage" "$rc" >&2
      # Owned AVD and controlled tags only: never emit utterances or learner content.
      a logcat -d -v threadtime -s 'OLT-F3-Voice:I' 'OLT-F3:I' '*:S' >&2 || true
    fi
    if [[ $changed == 1 ]]; then
      if [[ "$old" == null ]]; then a shell settings --user 0 delete secure tts_default_synth
      else a shell settings --user 0 put secure tts_default_synth "$old"; fi
    fi
    if [[ $airplane == 1 ]]; then a shell cmd connectivity airplane-mode disable; fi
  fi
  python3 -c 'import shutil,sys;shutil.rmtree(sys.argv[1])' "$tmp"
  exit "$rc"
}
trap cleanup EXIT
git archive HEAD | tar -xf - -C "$tmp"
cp -R "$tmp/tools/voice-fixture" "$tmp/voice-fixture"
printf '\ninclude(":voice-fixture")\n' >>"$tmp/settings.gradle.kts"
(cd "$tmp"; ./gradlew -Polt.crispasr=off :app:assembleDebug :app:assembleDebugAndroidTest :voice-fixture:assembleDebug)
guard
a install --user 0 "$tmp/app/build/outputs/apk/debug/app-debug.apk"
a install --user 0 "$tmp/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
a install --user 0 "$tmp/voice-fixture/build/outputs/apk/debug/voice-fixture-debug.apk"
a shell run-as "$engine" mkdir -p files
changed=1; a shell settings --user 0 put secure tts_default_synth "$engine"
airplane=1; a shell cmd connectivity airplane-mode enable
for mode in none network local dismiss; do
  stage=$mode
  guard
  printf 'Voice fixture stage: %s\n' "$stage"
  catalog=$mode; if [[ "$mode" == dismiss ]]; then catalog=local; fi
  printf '%s\n' "$catalog" | a shell -T "run-as $engine sh -c 'cat > files/mode'"
  if [[ "$catalog" == local ]]; then a shell run-as "$engine" touch files/initializing; fi
  a shell am force-stop --user 0 "$pkg"
  a shell am instrument -w -e f3Voice "$mode" -e class 'org.openlearntube.VoiceLookupUiTest#lookup' \
    "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/$mode.junit"
  grep -Eq '^OK \(1 test\)' "$tmp/$mode.junit"
done
stage=receipt-check
# Only aggregate fixture signals, never utterances. The device and both packages started fresh.
a logcat -d -s OLT-F3-Voice:I OLT-F3:I >"$tmp/receipts"
for mode in none network local; do grep -F "catalog=$mode" "$tmp/receipts" >/dev/null; done
grep -F 'synthesis=local local=true fixtureMatch=true' "$tmp/receipts"
[[ $(grep -c 'synthesis=' "$tmp/receipts") == 1 ]]
grep -E 'wasPlaying=|save=verified|onceEnd' "$tmp/receipts"
for mode in none network local dismiss; do
  grep -F "mode=$mode firstMeaningVisibleBeforeSelection=true" "$tmp/receipts"
  grep -F "mode=$mode body=entered" "$tmp/receipts"
  grep -F "mode=$mode body=passed" "$tmp/receipts"
done
grep -F 'mode=dismiss controlWhileCatalogPending=true' "$tmp/receipts"
stage=outside
# A real touch outside the dialog must not discard a draft before explicit Save.
guard
a shell am instrument -w -e outsideLookup 1 -e class org.openlearntube.LookupOutsideTest \
  "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/outside.junit"
grep -Eq '^OK \(1 test\)' "$tmp/outside.junit"
