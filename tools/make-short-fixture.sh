#!/bin/sh
# Decode the original 9-second sample first; never concatenate compressed AAC packets.
set -eu
src=$1; dest=$2
test ! -e "$dest"
ffmpeg -nostdin -v error -i "$src" -af 'atrim=end_sample=396900,aloop=loop=-1:size=396900,asettb=1/44100,asetpts=N' -t 99 -c:a aac -ar 44100 "$dest"
