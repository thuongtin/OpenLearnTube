#!/usr/bin/env bash
# Requires a new disposable API 36 userdebug AVD, an already-root adb shell,
# installed app/test APKs and an empty app DB. Never clears app data.
set -euo pipefail
s=${1:?Pass the explicit emulator serial}
name=${OLT_DISPOSABLE_AVD:?Pass the exact name of the dedicated AVD}
[[ "$s" =~ ^emulator-[0-9]+$ ]]
a(){ adb -s "$s" "$@"; }
[[ "$(a emu avd name | tr -d '\r' | head -1)" == "$name" ]]
[[ "$(a shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
[[ "$(a shell id -u | tr -d '\r')" == 0 ]]
air(){ a shell settings get global airplane_mode_on | tr -d '\r'; }
[[ "$(air)" == 0 ]]
pkg=org.openlearntube.android
uid=$(a shell cmd package list packages --user 0 -U "$pkg" | tr -d '\r' |
    awk -v p="package:$pkg" '$1==p {sub("uid:","",$2);print $2}')
[[ "$uid" =~ ^[1-9][0-9]+$ ]]
# A unique private chain on OUTPUT counts packets before filtering. RETURN only:
# no addresses, payload, other UIDs, blocking, redirection or persisted raw log.
chain="OLT_${$}"
created=(); attached=(); toggled=0
cleanup(){
    local tool
    for tool in ${attached[@]+"${attached[@]}"}; do a shell "$tool" -w -t mangle -D OUTPUT -m owner --uid-owner "$uid" -j "$chain"; done
    for tool in ${created[@]+"${created[@]}"}; do
        a shell "$tool" -w -t mangle -F "$chain"
        a shell "$tool" -w -t mangle -X "$chain"
    done
    if [[ $toggled == 1 ]]; then a shell cmd connectivity airplane-mode disable; fi
}
trap cleanup EXIT
for tool in iptables ip6tables; do
    a shell "$tool" -w -t mangle -N "$chain"; created+=("$tool")
    a shell "$tool" -w -t mangle -A "$chain" -j RETURN
    a shell "$tool" -w -t mangle -I OUTPUT 1 -m owner --uid-owner "$uid" -j "$chain"; attached+=("$tool")
done
count(){
    local tool val total=0
    for tool in iptables ip6tables; do
        val=$(a shell "$tool" -w -t mangle -L "$chain" -n -v -x | awk '$3=="RETURN" {print $1}')
        [[ "$val" =~ ^[0-9]+$ ]]; total=$((total+val))
    done
    echo "$total"
}
phase(){
    local out
    out=$(a shell am instrument -w -e class "org.openlearntube.ReleaseJourneyTest#$1" -e journey "$2" \
        "$pkg.test/androidx.test.runner.AndroidJUnitRunner")
    printf '%s\n' "$out"
    grep -Eq '^OK \(1 test\)' <<<"$out"
}
net_ready(){
    local i
    for ((i=0;i<45;i++)); do
        if a shell dumpsys connectivity | grep -E 'NetworkAgentInfo.*VALIDATED' >/dev/null; then return 0; fi
        sleep 1
    done
    echo "No validated network on the disposable AVD" >&2; return 1
}
net_ready
p0=$(count); phase downloadWithButtons https; p1=$(count)
echo "https control: app UID $uid IPv4+IPv6 outgoing packets=$((p1-p0))"
((p1>p0))
toggled=1; a shell cmd connectivity airplane-mode enable
a shell am force-stop --user 0 "$pkg"
phase studyAfterRestart airplane
a shell cmd connectivity airplane-mode disable; net_ready; toggled=0
a shell am force-stop --user 0 "$pkg"
p2=$(count); phase studyAfterRestart connected; p3=$(count)
echo "connected offline study: app UID $uid IPv4+IPv6 outgoing packets=$((p3-p2))"
((p3==p2))
phase brokenPackIsNotReadyAndDeletionKeepsCard negative
phase visibleDefinitions latency
