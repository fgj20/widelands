#!/bin/sh
# Builds the Widelands Android APK (arm64).
#
# Needs: Android SDK (ANDROID_HOME) with platform 35 and build-tools, the NDK
# (ANDROID_NDK_HOME), CMake, Ninja, Python 3, zip and Gradle 8.9+.
set -e
cd "$(dirname "$0")"
HERE="$(pwd)"
SRC="$(cd .. && pwd)"
BUILD="${WL_ANDROID_BUILD_DIR:-$HERE/build}"
ABI=arm64-v8a

: "${ANDROID_HOME:?set ANDROID_HOME to the Android SDK}"
: "${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME to the Android NDK}"

./fetch-deps.sh

# 1. Native code: libSDL2.so and libmain.so (the game).
cmake -G Ninja -S "$SRC" -B "$BUILD" \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=$ABI -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_shared \
  -DCMAKE_BUILD_TYPE=Release \
  -DOPTION_BUILD_TESTS=OFF -DOPTION_BUILD_WEBSITE_TOOLS=OFF -DOPTION_BUILD_CODECHECK=OFF \
  -DOPTION_ASAN=OFF -DUSE_FLTO_IF_AVAILABLE=OFF \
  -DPython3_EXECUTABLE="$(command -v python3)" $WL_ANDROID_CMAKE_ARGS
ninja -C "$BUILD" widelands

LIBS="$HERE/app/src/main/jniLibs/$ABI"
mkdir -p "$LIBS"
STRIP="$(ls "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin/llvm-strip | head -n 1)"
"$STRIP" --strip-unneeded -o "$LIBS/libmain.so" "$BUILD/src/libmain.so"
"$STRIP" --strip-unneeded -o "$LIBS/libSDL2.so" "$(find "$BUILD/android-deps/SDL" -name libSDL2.so | head -n 1)"
cp "$(find "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt" -path '*aarch64-linux-android/libc++_shared.so' | head -n 1)" "$LIBS/"

# 2. Game data, unpacked by the launcher on first start.
ASSETS="$HERE/app/src/main/assets"
mkdir -p "$ASSETS"
rm -f "$ASSETS/data.zip"
# WL_ANDROID_MUSIC_TRACKS=n keeps only the first n in-game music tracks (about
# 3.5 MB each, 30 in total) to make a smaller APK.
MUSIC_EXCLUDES=""
if [ -n "$WL_ANDROID_MUSIC_TRACKS" ]; then
  for f in "$SRC"/data/music/ingame_*.ogg; do
    n=$(basename "$f" .ogg | sed 's/ingame_0*//')
    if [ "${n:-0}" -ge "$WL_ANDROID_MUSIC_TRACKS" ]; then
      MUSIC_EXCLUDES="$MUSIC_EXCLUDES -x music/$(basename "$f")"
    fi
  done
fi
(cd "$SRC/data" && zip -q -r -1 "$ASSETS/data.zip" . -x '*.xcf' -x '*/.gitignore' $MUSIC_EXCLUDES)
echo "$(git -C "$SRC" rev-parse --short HEAD 2>/dev/null)-$(date +%s)" > "$ASSETS/data.version"

# 3. Package.
gradle --no-daemon -p "$HERE" :app:assembleRelease
cp "$HERE/app/build/outputs/apk/release/app-release.apk" "$HERE/widelands-android.apk"
echo "Built $HERE/widelands-android.apk"
