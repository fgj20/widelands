# Third-party libraries for the Android build, compiled from source.
# Included from the top-level CMakeLists.txt when ANDROID is set.
# Run android/fetch-deps.sh first.

set(WL_ANDROID_DEPS "${CMAKE_SOURCE_DIR}/android/deps" CACHE PATH "Checked out dependency sources")
if(NOT EXISTS "${WL_ANDROID_DEPS}/SDL/CMakeLists.txt")
  message(FATAL_ERROR "Android dependencies not found in ${WL_ANDROID_DEPS}. Run android/fetch-deps.sh.")
endif()

set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(_wl_deps_bin "${CMAKE_BINARY_DIR}/android-deps")

macro(_wl_dep_set NAME VALUE)
  set(${NAME} ${VALUE} CACHE BOOL "" FORCE)
endmacro()

# --- SDL2 (shared: the Java side loads libSDL2.so itself)
_wl_dep_set(SDL_SHARED ON)
_wl_dep_set(SDL_STATIC OFF)
_wl_dep_set(SDL_TEST OFF)
_wl_dep_set(SDL2_DISABLE_INSTALL ON)
add_subdirectory("${WL_ANDROID_DEPS}/SDL" "${_wl_deps_bin}/SDL" EXCLUDE_FROM_ALL)

# The SDL add-on libraries are built statically and look for this target name.
if(NOT TARGET SDL2::SDL2-static)
  add_library(SDL2::SDL2-static ALIAS SDL2)
endif()

_wl_dep_set(BUILD_SHARED_LIBS OFF)

# --- SDL2_image (stb_image backend: PNG and JPG, no external libraries)
_wl_dep_set(SDL2IMAGE_SAMPLES OFF)
_wl_dep_set(SDL2IMAGE_INSTALL OFF)
_wl_dep_set(SDL2IMAGE_VENDORED OFF)
_wl_dep_set(SDL2IMAGE_DEPS_SHARED OFF)
_wl_dep_set(SDL2IMAGE_BACKEND_STB ON)
_wl_dep_set(SDL2IMAGE_AVIF OFF)
_wl_dep_set(SDL2IMAGE_JXL OFF)
_wl_dep_set(SDL2IMAGE_TIF OFF)
_wl_dep_set(SDL2IMAGE_WEBP OFF)
add_subdirectory("${WL_ANDROID_DEPS}/SDL_image" "${_wl_deps_bin}/SDL_image" EXCLUDE_FROM_ALL)

# --- SDL2_mixer (Ogg Vorbis via stb_vorbis, plus WAV)
_wl_dep_set(SDL2MIXER_SAMPLES OFF)
_wl_dep_set(SDL2MIXER_INSTALL OFF)
_wl_dep_set(SDL2MIXER_VENDORED OFF)
_wl_dep_set(SDL2MIXER_DEPS_SHARED OFF)
_wl_dep_set(SDL2MIXER_CMD OFF)
_wl_dep_set(SDL2MIXER_FLAC OFF)
_wl_dep_set(SDL2MIXER_GME OFF)
_wl_dep_set(SDL2MIXER_MOD OFF)
_wl_dep_set(SDL2MIXER_MP3 OFF)
_wl_dep_set(SDL2MIXER_MIDI OFF)
_wl_dep_set(SDL2MIXER_OPUS OFF)
_wl_dep_set(SDL2MIXER_WAVPACK OFF)
set(SDL2MIXER_VORBIS "STB" CACHE STRING "" FORCE)
add_subdirectory("${WL_ANDROID_DEPS}/SDL_mixer" "${_wl_deps_bin}/SDL_mixer" EXCLUDE_FROM_ALL)

# --- SDL2_ttf (with its bundled FreeType)
_wl_dep_set(SDL2TTF_SAMPLES OFF)
_wl_dep_set(SDL2TTF_INSTALL OFF)
_wl_dep_set(SDL2TTF_VENDORED ON)
_wl_dep_set(SDL2TTF_HARFBUZZ OFF)
add_subdirectory("${WL_ANDROID_DEPS}/SDL_ttf" "${_wl_deps_bin}/SDL_ttf" EXCLUDE_FROM_ALL)

# --- libpng
_wl_dep_set(PNG_SHARED OFF)
_wl_dep_set(PNG_STATIC ON)
_wl_dep_set(PNG_TESTS OFF)
_wl_dep_set(PNG_TOOLS OFF)
_wl_dep_set(PNG_FRAMEWORK OFF)
_wl_dep_set(SKIP_INSTALL_ALL ON)
add_subdirectory("${WL_ANDROID_DEPS}/libpng" "${_wl_deps_bin}/libpng" EXCLUDE_FROM_ALL)
if(NOT TARGET PNG::PNG)
  add_library(PNG::PNG ALIAS png_static)
endif()

# --- ICU: only the "common" library. Widelands needs UnicodeString and the
# built-in character properties, neither of which needs the ICU data file.
file(GLOB _wl_icu_sources "${WL_ANDROID_DEPS}/icu/icu4c/source/common/*.cpp")
add_library(wl_icuuc STATIC ${_wl_icu_sources} "${WL_ANDROID_DEPS}/icu/icu4c/source/stubdata/stubdata.cpp")
target_include_directories(wl_icuuc SYSTEM PUBLIC "${WL_ANDROID_DEPS}/icu/icu4c/source/common")
target_compile_definitions(wl_icuuc
  PUBLIC U_STATIC_IMPLEMENTATION U_USING_ICU_NAMESPACE=0
  PRIVATE U_COMMON_IMPLEMENTATION)
target_compile_options(wl_icuuc PRIVATE -w)
target_compile_features(wl_icuuc PUBLIC cxx_std_17)
add_library(ICU::uc ALIAS wl_icuuc)
add_library(ICU::dt INTERFACE IMPORTED GLOBAL)

# --- Target names the rest of the build expects (see cmake/WlFunctions.cmake)
add_library(SDL2::Main INTERFACE IMPORTED GLOBAL)
target_link_libraries(SDL2::Main INTERFACE SDL2::SDL2)
add_library(SDL2::Image INTERFACE IMPORTED GLOBAL)
target_link_libraries(SDL2::Image INTERFACE SDL2_image)
add_library(SDL2::Mixer INTERFACE IMPORTED GLOBAL)
target_link_libraries(SDL2::Mixer INTERFACE SDL2_mixer)
add_library(SDL2::TTF INTERFACE IMPORTED GLOBAL)
target_link_libraries(SDL2::TTF INTERFACE SDL2_ttf)

# --- Asio (header only)
set(asio_location "${WL_ANDROID_DEPS}/asio/asio/include" CACHE PATH "" FORCE)
include_directories(SYSTEM "${asio_location}")
