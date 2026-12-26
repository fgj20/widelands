#!/bin/sh
# Fetches the third-party sources the Android build compiles (into android/deps).
set -e
cd "$(dirname "$0")"
mkdir -p deps
cd deps

fetch() {  # name url branch-or-tag
  if [ ! -d "$1" ]; then
    git clone --depth 1 -b "$3" "$2" "$1"
  fi
}

fetch SDL       https://github.com/libsdl-org/SDL        release-2.32.x
fetch SDL_image https://github.com/libsdl-org/SDL_image  SDL2
fetch SDL_mixer https://github.com/libsdl-org/SDL_mixer  SDL2
fetch SDL_ttf   https://github.com/libsdl-org/SDL_ttf    SDL2
fetch libpng    https://github.com/pnggroup/libpng       libpng16
fetch asio      https://github.com/chriskohlhoff/asio    asio-1-36-0
fetch icu       https://github.com/unicode-org/icu       release-77-1

# SDL_ttf bundles FreeType as a submodule.
git -C SDL_ttf submodule update --init --depth 1 external/freetype
