#!/usr/bin/env bash
# Build the CrispASR command line runner for Android from a pinned source tree.
#
# The app runs speech recognition in a separate process: the CrispASR CLI is
# packaged as lib/<abi>/libcrispasr_cli.so (so the installer extracts it into
# nativeLibraryDir, the only app location that may be executed under W^X) next
# to the shared ggml/CrispASR libraries and one libggml-cpu-<variant>.so per CPU
# feature level. ggml scores the variants at start-up with getauxval/cpuid and
# loads the best one the device supports, so no device ever executes an
# instruction it lacks (no SIGILL on CPUs without i8mm, dotprod or fp16).
#
# Usage: tools/build-crispasr.sh --ndk DIR --out DIR [--abi arm64-v8a] [--abi x86_64]
# Output: DIR/<abi>/*.so, plus DIR/STAMP describing exactly what was built.
# Source and build trees live under $OLT_CRISPASR_CACHE (default ~/.cache/olt-crispasr)
# and are reused, so a second run with the same pins only re-copies the outputs.
set -euo pipefail

CRISPASR_REPO=https://github.com/CrispStrobe/CrispASR.git
CRISPASR_COMMIT=e6724282395ae8e7eda8739bb8b7761bc11aa8b9
# Submodule commits recorded by CRISPASR_COMMIT. Checked, not trusted: the
# script fails if the superproject ever points elsewhere.
GGML_COMMIT=b2c04a757044b418009c9ec7b36485429f0b714e
C2PA_AUDIO_COMMIT=e40329b83f16f67bb5ddc7bb13ae18de0a9376fc
ANDROID_PLATFORM=android-24
# The CPU variant every device of an ABI can run; the build fails if it is missing.
baseline() { case "$1" in arm64-v8a) echo android_armv8.0_1 ;; x86_64) echo x64 ;; *) echo unknown ;; esac; }
# Bump when the flags below change so cached outputs are rebuilt.
RECIPE=3
# Commit time of CRISPASR_COMMIT: the CLI embeds a build date, and CMake's
# string(TIMESTAMP) honours SOURCE_DATE_EPOCH, so rebuilds stay byte-identical.
export SOURCE_DATE_EPOCH=1796854581

NDK=""
OUT=""
ABIS=()
while [[ $# -gt 0 ]]; do
    case "$1" in
        --ndk) NDK="$2"; shift 2 ;;
        --out) OUT="$2"; shift 2 ;;
        --abi) ABIS+=("$2"); shift 2 ;;
        *) echo "unknown argument: $1" >&2; exit 2 ;;
    esac
done
[[ ${#ABIS[@]} -gt 0 ]] || ABIS=(arm64-v8a)
[[ -n "$NDK" && -f "$NDK/build/cmake/android.toolchain.cmake" ]] || { echo "--ndk must point at an Android NDK" >&2; exit 2; }
[[ -n "$OUT" ]] || { echo "--out is required" >&2; exit 2; }

CACHE="${OLT_CRISPASR_CACHE:-$HOME/.cache/olt-crispasr}"
SRC="$CACHE/src"
NDK_REVISION=$(sed -n 's/^Pkg.Revision *= *//p' "$NDK/source.properties")
STAMP="crispasr=$CRISPASR_COMMIT ggml=$GGML_COMMIT recipe=$RECIPE ndk=$NDK_REVISION platform=$ANDROID_PLATFORM abis=${ABIS[*]}"

if [[ -f "$OUT/STAMP" && "$(cat "$OUT/STAMP")" == "$STAMP" ]]; then
    echo "crispasr: $OUT is current ($STAMP)"
    exit 0
fi

fetch() {
    mkdir -p "$CACHE"
    if [[ ! -d "$SRC/.git" ]]; then
        git init -q "$SRC"
        git -C "$SRC" remote add origin "$CRISPASR_REPO"
    fi
    if [[ "$(git -C "$SRC" rev-parse -q --verify HEAD 2>/dev/null || true)" != "$CRISPASR_COMMIT" ]]; then
        git -C "$SRC" fetch -q --depth 1 origin "$CRISPASR_COMMIT"
        git -C "$SRC" checkout -q --force FETCH_HEAD
    fi
    local ggml c2pa
    ggml=$(git -C "$SRC" ls-tree HEAD ggml | awk '{print $3}')
    c2pa=$(git -C "$SRC" ls-tree HEAD third_party/c2pa-audio | awk '{print $3}')
    [[ "$ggml" == "$GGML_COMMIT" && "$c2pa" == "$C2PA_AUDIO_COMMIT" ]] || {
        echo "crispasr: unexpected submodule pins ggml=$ggml c2pa-audio=$c2pa" >&2; exit 1; }
    git -C "$SRC" submodule update -q --init --depth 1 ggml third_party/c2pa-audio
    [[ "$(git -C "$SRC/ggml" rev-parse HEAD)" == "$GGML_COMMIT" ]] || { echo "crispasr: ggml checkout mismatch" >&2; exit 1; }
}

# Stripped, checked outputs per ABI. CI caches $CACHE/dist between runs.
dist() { echo "$CACHE/dist/${CRISPASR_COMMIT:0:12}-r$RECIPE-ndk$NDK_REVISION/$1"; }

build_abi() {
    local abi="$1" dir="$CACHE/build-$RECIPE-$NDK_REVISION-$1"
    # Keep host pkg-config (Homebrew, apt) out of the cross build: it would
    # otherwise hand macOS or glibc libraries to the Android link.
    local generator=Ninja
    command -v ninja >/dev/null || generator="Unix Makefiles"
    # ggml and CrispASR pass __FILE__ to their abort and log handlers, so the
    # source, build and NDK paths end up as live strings that strip cannot
    # remove. Map them to fixed names: the libraries then no longer depend on
    # where (or under which user name) they were built. CMake pastes the flags
    # into a shell command line, so each mapping is quoted for paths with spaces.
    local prefix_map="\"-ffile-prefix-map=$SRC=/crispasr\" \"-ffile-prefix-map=$dir=/build\" \"-ffile-prefix-map=$NDK=/ndk\""
    # No CrispASR source uses C++ modules. CMake 4.5 otherwise scans the C++20
    # targets and, on Ubuntu, builds an `import std` module from the host's
    # libstdc++ (cmake-cxxmodules(7), Ubuntu issue 2141579), which the NDK
    # sysroot cannot compile.
    PKG_CONFIG_LIBDIR=/nonexistent PKG_CONFIG_PATH="" cmake -S "$SRC" -B "$dir" -G "$generator" \
        -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
        -DCMAKE_C_FLAGS="$prefix_map" -DCMAKE_CXX_FLAGS="$prefix_map" \
        -DANDROID_ABI="$abi" -DANDROID_PLATFORM="$ANDROID_PLATFORM" \
        -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON \
        -DCMAKE_BUILD_TYPE=Release \
        -DCMAKE_CXX_SCAN_FOR_MODULES=OFF \
        -DBUILD_SHARED_LIBS=ON \
        -DGGML_BACKEND_DL=ON -DGGML_CPU_ALL_VARIANTS=ON -DGGML_NATIVE=OFF \
        -DGGML_OPENMP=OFF -DCMAKE_DISABLE_FIND_PACKAGE_OpenMP=ON \
        -DGGML_VULKAN=OFF -DGGML_OPENCL=OFF \
        -DCRISPASR_BUILD_TESTS=OFF -DCRISPASR_BUILD_SERVER=OFF \
        -DCRISPASR_OPUS=OFF -DCRISPASR_AMR=OFF -DCRISPASR_MEDIA_NDK=OFF \
        -DCRISPASR_WITH_ESPEAK_NG=OFF -DCRISPASR_CURL=OFF -DCRISPASR_SDL2=OFF \
        -DCRISPASR_NO_C2PA_NATIVE=ON \
        -DCMAKE_DISABLE_FIND_PACKAGE_PkgConfig=ON >"$dir.configure.log" 2>&1 || {
            tail -40 "$dir.configure.log" >&2; exit 1; }
    cmake --build "$dir" --target crispasr-cli -j "$(getconf _NPROCESSORS_ONLN)" >"$dir.build.log" 2>&1 || {
        tail -60 "$dir.build.log" >&2; exit 1; }

    local dest strip
    dest=$(dist "$abi")
    strip=$(ls "$NDK"/toolchains/llvm/prebuilt/*/bin/llvm-strip | head -1)
    rm -rf "$dest"
    mkdir -p "$dest"
    cp "$dir/bin/crispasr" "$dest/libcrispasr_cli.so"
    find "$dir" -name 'lib*.so' -type f ! -path '*/CMakeFiles/*' -exec cp {} "$dest/" \;
    if [[ "$abi" == x86_64 ]]; then
        # x86_64 only serves emulators and the odd Chromebook: keep the baseline and the common
        # AVX levels instead of every Intel and AMD generation (ggml picks the best one left).
        find "$dest" -name 'libggml-cpu-*.so' ! -name 'libggml-cpu-x64.so' ! -name 'libggml-cpu-sse42.so' \
            ! -name 'libggml-cpu-sandybridge.so' ! -name 'libggml-cpu-haswell.so' -delete
    fi
    [[ -f "$dest/libggml-cpu-$(baseline "$abi").so" ]] || { echo "crispasr: baseline CPU variant missing for $abi" >&2; exit 1; }
    "$strip" --strip-unneeded "$dest"/*.so
    # Fail rather than ship a library that still names a build machine path.
    if grep -a -l -F -e "$SRC" -e "$dir" -e "$NDK" "$dest"/*.so; then
        echo "crispasr: build path left in $abi libraries" >&2; exit 1
    fi
    # The packaged runner must never depend on fdk-aac, espeak-ng, libomp or
    # opus: none of them are shipped.
    local readelf
    readelf=$(ls "$NDK"/toolchains/llvm/prebuilt/*/bin/llvm-readelf | head -1)
    if "$readelf" -d "$dest"/*.so | grep -E 'NEEDED.*\[lib(fdk|espeak|g?omp|opus|ogg)'; then
        echo "crispasr: unexpected dependency in $abi" >&2; exit 1
    fi
    if find "$dest" -name 'lib*fdk*' -o -name 'libespeak*' -o -name 'lib*omp.so' | grep -q .; then
        echo "crispasr: forbidden library packaged for $abi" >&2; exit 1
    fi
    touch "$dest/.complete"
}

rm -f "$OUT/STAMP"
mkdir -p "$OUT"
for abi in "${ABIS[@]}"; do
    if [[ ! -f "$(dist "$abi")/.complete" ]]; then
        [[ -n "${FETCHED:-}" ]] || { fetch; FETCHED=1; }
        build_abi "$abi"
    fi
    rm -rf "${OUT:?}/$abi"
    mkdir -p "$OUT/$abi"
    cp "$(dist "$abi")"/*.so "$OUT/$abi/"
done
echo "$STAMP" >"$OUT/STAMP"
du -sh "$OUT"/*/
