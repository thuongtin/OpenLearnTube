#!/usr/bin/env bash
# Dedicated API 36 AVD only. Does not change host networking, system trust, or repository build files.
set -euo pipefail
umask 077
: "${OLT_DISPOSABLE_AVD:?Pass the name of a new, private AVD to be discarded after the run}"
s=${1:?Pass an explicit emulator serial}
mode=${2:-partial}
case "$mode" in
  partial|hard-space|player-errors|caption-states|process-loss|chunked|chunked-webm|chunked-webm-stream|split-streams) ;;
  *) printf 'Unsupported lab mode: %s\n' "$mode" >&2; exit 64 ;;
esac
[[ "$s" =~ ^emulator-[0-9]+$ ]]
a(){ adb -s "$s" "$@"; }
guard(){
  [[ "$(a emu avd name | tr -d '\r' | head -1)" == "$OLT_DISPOSABLE_AVD" &&
     "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 &&
     "$(a shell getprop ro.build.version.sdk | tr -d '\r')" == 36 ]]
}
guard
pkg=org.openlearntube.android
[[ -z "$(a shell pm list packages --user 0 "$pkg")" ]] || { echo "Use a fresh dedicated AVD"; exit 2; }
[[ "$(a shell settings get global airplane_mode_on | tr -d '\r')" == 0 ]]
repo=$(git rev-parse --show-toplevel)
tmp=$(mktemp -d)
run=$(basename "$tmp")
installed=0; airplane=0; mounted=0
saved_ime=
packdir="/data/user/0/$pkg/no_backup/packs"
trace_readiness=0
if [[ "$mode" == process-loss && "${OLT_G4_READINESS_TRACE:-0}" == 1 ]]; then trace_readiness=1; fi
cleanup(){
  local code=$?
  trap - EXIT
  if guard; then
    if [[ -n "$saved_ime" ]]; then
      if [[ "$saved_ime" == null ]]; then a shell settings delete secure show_ime_with_hard_keyboard
      else a shell settings put secure show_ime_with_hard_keyboard "$saved_ime"; fi
    fi
    if [[ "$trace_readiness" == 1 ]]; then
      printf 'G4 readiness trace (lab APK, process-loss runner exit %s):\n' "$code"
      a logcat -d -s 'OLT-PackReady:I' '*:S' | tail -n 180 || true
    fi
    if [[ $mounted == 1 ]]; then
      a shell am force-stop --user 0 "$pkg"
      a shell nsenter -t 1 -m -- umount "$packdir"
    fi
    if [[ $installed == 1 ]]; then a shell run-as "$pkg" rm -f cache/g4-tls-key.der; fi
    if [[ $airplane == 1 ]]; then a shell cmd connectivity airplane-mode disable; fi
  fi
  # Only our mktemp directory. Never install this lab APK or its key on a personal device.
  python3 -c 'import shutil,sys; shutil.rmtree(sys.argv[1])' "$tmp"
  exit "$code"
}
trap cleanup EXIT
mkdir "$tmp/src"
git -C "$repo" archive HEAD | tar -xf - -C "$tmp/src"
if [[ "$trace_readiness" == 1 ]]; then
  # Patch only the disposable lab archive. Normal app builds never see these probes.
  # Context must anchor the diagnostics to the intended functions after source edits.
  (cd "$tmp/src"; git apply --check tools/g4-readiness-probe/trace.patch; git apply tools/g4-readiness-probe/trace.patch)
fi
debug="$tmp/src/app/src/debug"
mkdir -p "$debug/res/raw" "$debug/res/xml"
openssl req -new -x509 -newkey rsa:2048 -nodes -days 2 -subj /CN=localhost \
  -addext subjectAltName=DNS:localhost -addext basicConstraints=critical,CA:TRUE \
  -keyout "$tmp/key.pem" -out "$debug/res/raw/g4_origin.pem" 2>"$tmp/openssl.log"
openssl pkcs8 -topk8 -nocrypt -inform PEM -outform DER -in "$tmp/key.pem" -out "$tmp/key.der"
cat >"$debug/AndroidManifest.xml" <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:networkSecurityConfig="@xml/g4_lab_trust"/>
</manifest>
XML
cat >"$debug/res/xml/g4_lab_trust.xml" <<'XML'
<network-security-config>
    <domain-config cleartextTrafficPermitted="false">
        <domain includeSubdomains="false">localhost</domain>
        <trust-anchors><certificates src="@raw/g4_origin"/></trust-anchors>
    </domain-config>
</network-security-config>
XML
if [[ "$mode" == caption-states ]]; then
  # Replace only the online resolver boundary, and only inside the disposable archive.
  mkdir -p "$debug/java/org/openlearntube"
  cp "$tmp/src/tools/f2-fixture/CaptionCatalog.kt" "$debug/java/org/openlearntube/"
  python3 - "$tmp/src/app/src/main/java/org/openlearntube/Desk.kt" <<'PYF'
from pathlib import Path
import sys
p=Path(sys.argv[1]); s=p.read_text(); key='else YoutubeSource.resolve(id)'
assert s.count(key)==1
p.write_text(s.replace(key,'else CaptionCatalog.resolve(app,id)'))
PYF
fi
if [[ "$mode" == split-streams ]]; then
  # Generate a video-only track from the app-owned sample; no extra binary is shipped.
  command -v ffmpeg >/dev/null || { echo "split-streams requires ffmpeg" >&2; exit 69; }
  mkdir -p "$debug/assets/sample"
  ffmpeg -nostdin -v error -i "$tmp/src/app/src/main/assets/sample/video.mp4" \
    -map 0:v:0 -an -c:v copy -movflags +faststart "$debug/assets/sample/split-video.mp4"
fi
(cd "$tmp/src"; ./gradlew -Polt.crispasr=off :app:assembleDebug :app:assembleDebugAndroidTest)
guard
a install --user 0 "$tmp/src/app/build/outputs/apk/debug/app-debug.apk"; installed=1
a install --user 0 "$tmp/src/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
a shell run-as "$pkg" mkdir -p cache
# adb shell v2 with no PTY preserves binary stdin.
a shell -T "run-as $pkg sh -c 'cat > cache/g4-tls-key.der'" < "$tmp/key.der"
phase(){
  local file="$tmp/$2.txt"
  guard
  a shell am instrument -w -e class "org.openlearntube.PartialTransferUiTest#$1" -e g4Partial "$2" -e g4Run "$run" \
    "$pkg.test/androidx.test.runner.AndroidJUnitRunner" >"$file"
  cat "$file"
  grep -Eq '^OK \(1 test\)' "$file"
}
if [[ "$mode" == split-streams ]]; then
  split_phase(){
    guard
    a shell am instrument -w -e class "org.openlearntube.SplitStreamJourneyTest#$1" \
      -e splitPhase "$2" -e splitRun "$run" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/$2.junit"
    grep -Fxq "OK (1 test)" "$tmp/$2.junit"
  }
  split_phase downloadBothStreams download
  guard
  a shell am force-stop --user 0 "$pkg"
  [[ -z "$(a shell pidof "$pkg" 2>/dev/null || true)" ]]
  airplane=1; a shell cmd connectivity airplane-mode enable
  split_phase studyOfflineAndRejectMissingHalf offline
  a logcat -d -s 'OLT-Split:I' '*:S' | grep -F "run=$run " | tee "$tmp/split-streams.txt"
  grep -Fq 'downloadVideoGets=1 downloadAudioGets=2 exactFileBytes=true' "$tmp/split-streams.txt"
  grep -Fq 'coldOffline=true bothPacksPlayable=true splitBothSelected=true' "$tmp/split-streams.txt"
  grep -Fq 'missingSplitAudioRejected=true separateAudioRemainsReady=true cardAndScheduleUnchanged=true' "$tmp/split-streams.txt"
  exit 0
fi
if [[ "$mode" == caption-states ]]; then
  caption_phase(){
    guard
    [[ "$(a shell settings get global airplane_mode_on | tr -d '\r')" == 1 ]]
    a shell am instrument -w -e f2Case "$1" -e class "org.openlearntube.CaptionUiTest#$1" \
      "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/caption-$1.txt"
    grep -Eq '^OK \(1 test\)' "$tmp/caption-$1.txt"
  }
  airplane=1; a shell cmd connectivity airplane-mode enable
  if [[ "${OLT_F2_CONCURRENT_ONLY:-0}" == 1 ]]; then
    caption_phase concurrent
    a logcat -d -s 'OLT-F2Parallel:I' '*:S'
    exit 0
  fi
  saved_ime=$(a shell settings get secure show_ime_with_hard_keyboard | tr -d '\r')
  [[ "$saved_ime" == 0 || "$saved_ime" == 1 || "$saved_ime" == null ]]
  a shell settings put secure show_ime_with_hard_keyboard 1
  caption_phase failed
  caption_phase bookmark
  guard
  a shell am force-stop --user 0 "$pkg"
  [[ -z "$(a shell pidof "$pkg" 2>/dev/null || true)" ]]
  caption_phase cold
  guard
  a shell am force-stop --user 0 "$pkg"
  caption_phase limited
  a logcat -d -s 'OLT-F2:I' '*:S' | tee "$tmp/caption-evidence.txt"
  grep -F 'fixtureHttp=404 missingLabel=false errorLabel=true' "$tmp/caption-evidence.txt"
  grep -F 'searchIme=true:hiddenWhileResolving' "$tmp/caption-evidence.txt"
  for kind in auto vi none; do
    grep -F "$kind bookmarked=true" "$tmp/caption-evidence.txt"
    grep -F "$kind openedFromPersistedBookmark=true" "$tmp/caption-evidence.txt"
  done
  [[ "$(grep -Fc 'recognitionActivityStarts=0' "$tmp/caption-evidence.txt")" == 4 ]]
  grep -F 'fixtureHttp=429 requests=1 watchLabel=true studyLabel=true downloadReady=false' "$tmp/caption-evidence.txt"
  guard
  a shell am force-stop --user 0 "$pkg"
  caption_phase concurrent
  a logcat -d -s 'OLT-F2Parallel:I' '*:S' | grep -F 'started=2 gets=1 bothLimited=true'
  guard
  a shell am force-stop --user 0 "$pkg"
  a shell am instrument -w -e savedCaptions 1 -e class org.openlearntube.SavedCaptionUiTest \
    "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/saved-captions.txt"
  grep -Eq '^OK \(1 test\)' "$tmp/saved-captions.txt"
  a logcat -d -s 'OLT-SavedCaption:I' '*:S' | tee "$tmp/saved-caption-evidence.txt"
  grep -F 'sameSourceSaved=true optionalReads=1 sameMedia=true position=3300 paused=true' "$tmp/saved-caption-evidence.txt"
  grep -F 'uiSaved=true cardCue=3000 mismatchedOriginRejected=true wrongIdRejected=true ordinaryMissingNoCache=true reads429=1/job offline=true' "$tmp/saved-caption-evidence.txt"
  exit 0
fi
if [[ "$mode" == player-errors ]]; then
  player_phase(){
    local fixture=PlayerFailureUiTest
    case "$1" in
      refreshExpiredStudyOnceKeepsCue|refreshExpiredStudyLoopKeepsCue) fixture=PlayerStudyRefreshUiTest ;;
    esac
    guard
    a shell am instrument -w -e f1Player yes -e class "org.openlearntube.$fixture#$1" \
      "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/player-$1.txt"
    grep -Eq '^OK \(1 test\)' "$tmp/player-$1.txt"
  }
  if [[ "${OLT_F1_REFRESH_ONLY:-0}" == 3 ]]; then
    player_phase rejectedRefreshDoesNotOfferTheSameRequestAgain
    a logcat -d -s 'OLT-F1:I' '*:S'
    exit 0
  fi
  if [[ "${OLT_F1_REFRESH_ONLY:-0}" == 1 ]]; then
    player_phase refreshExpiredLink
    a logcat -d -s 'OLT-F1:I' '*:S'
    exit 0
  fi
  if [[ "${OLT_F1_REFRESH_ONLY:-0}" == 4 ]]; then
    player_phase deniedLinkRefreshesOnItsOwn
    a shell am force-stop --user 0 "$pkg"
    player_phase deniedLinkStopsAfterItsAttemptsAndOffersRetry
    a shell am force-stop --user 0 "$pkg"
    player_phase deniedLinkRefreshFollowsCaptionsPublishedMeanwhile
    a shell am force-stop --user 0 "$pkg"
    player_phase leavingDuringDeniedLinkBackoffStopsTheRefresh
    a shell am force-stop --user 0 "$pkg"
    player_phase sharingDuringDeniedLinkBackoffStopsTheRefresh
    a logcat -d -s 'OLT-F1:I' '*:S'
    exit 0
  fi
  if [[ "${OLT_F1_REFRESH_ONLY:-0}" == 2 ]]; then
    player_phase refreshExpiredStudyOnceKeepsCue
    a shell am force-stop --user 0 "$pkg"
    player_phase refreshExpiredStudyLoopKeepsCue
    a logcat -d -s 'OLT-F1:I' '*:S'
    exit 0
  fi
  player_phase bufferingStatusFollowsPlaybackWithoutMaskingTheSourceError
  a shell am force-stop --user 0 "$pkg"
  player_phase bufferingStatusStaysVisibleWhenTranscriptIsScrolled
  a shell am force-stop --user 0 "$pkg"
  player_phase refreshExpiredLink
  a shell am force-stop --user 0 "$pkg"
  player_phase rejectedRefreshDoesNotOfferTheSameRequestAgain
  a shell am force-stop --user 0 "$pkg"
  player_phase deniedLinkRefreshesOnItsOwn
  a shell am force-stop --user 0 "$pkg"
  player_phase deniedLinkStopsAfterItsAttemptsAndOffersRetry
  a logcat -d -s 'OLT-F1:I' '*:S' |
    grep -E 'deniedSpent http=403 resolves=3 deniedGets=3 retryResolves=4 firstPlayingMs=[0-9]+'
  a shell am force-stop --user 0 "$pkg"
  player_phase deniedLinkRefreshFollowsCaptionsPublishedMeanwhile
  a shell am force-stop --user 0 "$pkg"
  player_phase leavingDuringDeniedLinkBackoffStopsTheRefresh
  a logcat -d -s 'OLT-F1:I' '*:S' |
    grep -E 'deniedLeft page=[a-z]+ resolves=1 miniPlayResolves=2 firstPlayingMs=[0-9]+'
  a shell am force-stop --user 0 "$pkg"
  player_phase sharingDuringDeniedLinkBackoffStopsTheRefresh
  a shell am force-stop --user 0 "$pkg"
  player_phase refreshExpiredQuizSampleKeepsTheSavedEnd
  a logcat -d -s 'OLT-F1:I' '*:S' |
    grep -E 'quizFreshLink HTTP410 oldGets=1 resolves=2 stoppedMs=[0-9]+ expectedEndMs=6000'
  a shell am force-stop --user 0 "$pkg"
  player_phase refreshExpiredStudyOnceKeepsCue
  a shell am force-stop --user 0 "$pkg"
  player_phase refreshExpiredStudyLoopKeepsCue
  a logcat -d -s 'OLT-F1:I' '*:S' |
    grep -E 'studyFreshLink repeat=(true|false) passes=true oldGets=1 resolves=2 loops=[0-9]+'
  a shell am force-stop --user 0 "$pkg"
  player_phase originFailures
  airplane=1; a shell cmd connectivity airplane-mode enable
  a shell am force-stop --user 0 "$pkg"
  player_phase offline
  guard
  a shell am force-stop --user 0 "$pkg"
  a shell am instrument -w -e cardActiveResume 1 -e class org.openlearntube.CardActiveResumeTest     "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$tmp/card-active.junit"
  grep -Eq '^OK \(1 test\)' "$tmp/card-active.junit"
  a logcat -d -s OLT-CardResume:I > "$tmp/card-active.log"
  grep -F 'extractCalls=0 ' "$tmp/card-active.log"
  grep -F 'quizConsent=true sameSource=true stoppedAtCue=true' "$tmp/card-active.log"
  grep -F 'endedBeforeSeek=true rejected=true historyUntouched=true' "$tmp/card-active.log"
  grep -F 'unusable=true explicitResolve=1 ' "$tmp/card-active.log"
  exit 0
fi
if [[ "$mode" == chunked || "$mode" == chunked-webm || "$mode" == chunked-webm-stream ]]; then
  if [[ "$mode" == chunked ]]; then phase chunkedContainerCompleteness chunked
  else
    airplane=1; a shell cmd connectivity airplane-mode enable
    if [[ "$mode" == chunked-webm ]]; then
      phase chunkedWebmSegmentCompleteness chunked-webm
    else
      phase chunkedWebmUnknownSegmentCompleteness chunked-webm-stream
    fi
  fi
  a logcat -d -s OLT-G4:I | grep -F "run=$run "
  exit 0
fi
if [[ "$mode" == hard-space ]]; then
  # Official userdebug image only. Mount an empty pack root before starting the app.
  # Keep SELinux enforcing, keep Room and the rest of /data on their original FS.
  guard
  [[ "$(a shell getprop ro.debuggable | tr -d '\r')" == 1 ]]
  a root; a wait-for-device; guard
  [[ "$(a shell id -u | tr -d '\r')" == 0 && "$(a shell getenforce | tr -d '\r')" == Enforcing ]]
  a shell run-as "$pkg" mkdir -p no_backup/packs
  [[ -z "$(a shell run-as "$pkg" ls -A no_backup/packs)" ]]
  read -r owner group label < <(a shell stat -c "'%u %g %C'" "$packdir" | tr -d '\r')
  [[ "$owner" =~ ^[0-9]+$ && "$group" =~ ^[0-9]+$ && "$label" == u:object_r:app_data_file:* ]]
  a shell nsenter -t 1 -m -- mount -t tmpfs -o "size=4m,mode=0700,uid=$owner,gid=$group" tmpfs "$packdir"
  mounted=1
  a shell nsenter -t 1 -m -- chcon "$label" "$packdir"
  a shell run-as "$pkg" df -k no_backup/packs
  phase hardSpaceFailures hardSpace
  a shell am force-stop --user 0 "$pkg"
  phase hardSpaceRetry hardSpaceRetry
  a logcat -d -s OLT-G4:I | grep -F "run=$run "
  exit 0
fi
if [[ "$mode" == process-loss ]]; then
  guard
  stage_bytes(){
    a shell -T "run-as $pkg sh -c 'for f in no_backup/packs/*.part/audio; do if [ -f \"\$f\" ]; then wc -c < \"\$f\"; fi; done'" |
      tr -d '[:blank:]\r'
  }
  a shell am instrument -w -e class 'org.openlearntube.PartialTransferUiTest#holdForProcessLoss' \
    -e g4Partial holdProcessLoss -e g4Run "$run" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" \
    >"$tmp/abrupt.txt" 2>&1 &
  inst=$!
  logged=
  # The held process prints JUnit to a private file. Preserve fixture diagnostics
  # before cleanup, even when the handshake fails before force-stop.
  abort_pre_stop(){
    local reason=$1 running=false marker=false
    if kill -0 "$inst" 2>/dev/null; then running=true; fi
    if [[ "$logged" =~ ^[0-9]+$ ]]; then marker=true; fi
    printf 'Host pre-stop failed: %s (instrumentRunning=%s readyMarker=%s)\n' \
      "$reason" "$running" "$marker" >&2
    if [[ -s "$tmp/abrupt.txt" ]]; then
      tr -d '\r' <"$tmp/abrupt.txt" | sed -n \
        -e '/^org\.openlearntube\.PartialTransferUiTest:/p' \
        -e '/^Error in /p' -e '/^java\.lang\.AssertionError:/p' \
        -e '/^androidx\.compose\.ui\.test\.ComposeTimeoutException:/p' \
        -e '/^java\.lang\.IllegalStateException:/p' \
        -e '/^[[:space:]]*at org\.openlearntube\./p' \
        -e '/^INSTRUMENTATION_\(ABORTED\|FAILED\|RESULT\)/p' \
        -e '/^FAILURES!!!/p' -e '/^Tests run:/p' >&2 || true
    fi
    if guard; then
      a logcat -d -s 'OLT-G4:I' '*:S' | grep -F "run=$run " >&2 || true
    fi
    exit 1
  }
  for _ in {1..180}; do
    kill -0 "$inst" 2>/dev/null || break
    if ! logged=$(a logcat -d -s 'OLT-G4:I' '*:S' | sed -n "s/^.*run=$run hostKillReady=true pid=\([0-9][0-9]*\) stagedBytes=8192 requests=1.*$/\1/p"); then
      abort_pre_stop fixture-log-unreadable
    fi
    if [[ "$logged" =~ ^[0-9]+$ ]]; then break; fi
    sleep 0.5
  done
  guard || abort_pre_stop guest-identity
  [[ "$logged" =~ ^[0-9]+$ ]] || abort_pre_stop missing-ready-marker
  [[ "$(a shell pidof "$pkg" | tr -d '\r')" == "$logged" ]] || abort_pre_stop pid-mismatch
  [[ "$(stage_bytes)" == 8192 ]] || abort_pre_stop staging-size-mismatch
  printf 'Host pre-stop pid=%s stagingBytes=8192\n' "$logged"
  a shell am force-stop --user 0 "$pkg"
  if wait "$inst"; then inst_exit=0; else inst_exit=$?; fi
  cat "$tmp/abrupt.txt"
  grep -q 'Process crashed' "$tmp/abrupt.txt"
  [[ -z "$(a shell pidof "$pkg" 2>/dev/null || true)" ]]
  [[ "$(stage_bytes)" == 8192 ]]
  printf 'Host post-stop oldPid=%s noProcess=true stagingBytes=8192 interruptedInstrumentExit=%s\n' "$logged" "$inst_exit"
  phase recoverAfterProcessLoss recoverProcessLoss
  [[ -z "$(stage_bytes)" ]]
  airplane=1; a shell cmd connectivity airplane-mode enable
  offline_passes=1
  if [[ "$trace_readiness" == 1 ]]; then offline_passes=3; fi
  for ((attempt=1;attempt<=offline_passes;attempt++)); do
    a shell am force-stop --user 0 "$pkg"
    printf 'G4 cold offline attempt %s/%s (readiness trace %s)\n' "$attempt" "$offline_passes" "$trace_readiness"
    phase recoveredAudioOffline offline
  done
  a logcat -d -s OLT-G4:I | grep -F "run=$run "
  exit 0
fi
phase cutAtOrigin cut
a shell am force-stop --user 0 "$pkg"
phase cancelThenManualRetry cancelRetry
airplane=1; a shell cmd connectivity airplane-mode enable
a shell am force-stop --user 0 "$pkg"
phase recoveredAudioOffline offline
a logcat -d -s OLT-G4:I | grep -F "run=$run "
