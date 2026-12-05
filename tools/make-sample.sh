#!/usr/bin/env bash
# Original speech practice fixture. FLITE points to the Flite 2.2 binary.
set -eu
cd "$(dirname "$0")/.."
dst=app/src/main/assets/sample
temp=$(mktemp -d); trap 'rm -rf "$temp"' EXIT
i=0
for s in "I learn a new word." "Can you pick up my ticket?" "The train is on time."; do
  "${FLITE:-flite}" -voice kal -t "$s" -o "$temp/$i.wav"
  i=$((i+1))
done
ffmpeg -loglevel error -y -i "$temp/0.wav" -i "$temp/1.wav" -i "$temp/2.wav" -filter_complex '[0:a]apad,atrim=duration=3[a];[1:a]apad,atrim=duration=3[b];[2:a]apad,atrim=duration=3[c];[a][b][c]concat=n=3:v=0:a=1[out]' -map '[out]' -ar 44100 -c:a aac "$dst/audio.m4a"
ffmpeg -loglevel error -y -f lavfi -i 'testsrc2=size=320x180:rate=15:duration=9' -i "$dst/audio.m4a" -c:v libx264 -pix_fmt yuv420p -c:a copy -movflags +faststart -shortest "$dst/video.mp4"
