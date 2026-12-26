# Widelands on Android

Work in progress. Builds an arm64 APK (Android 8.0 or later).

    export ANDROID_HOME=/path/to/android-sdk      # platform 35, build-tools
    export ANDROID_NDK_HOME=/path/to/android-ndk  # r27
    android/build.sh

The script fetches SDL2, SDL2_image, SDL2_mixer, SDL2_ttf, libpng, ICU and
Asio into `android/deps`, cross-compiles them together with the game
(`libmain.so`), zips `data/` into the APK and packages it with Gradle. The
result is `android/widelands-android.apk`.

How it fits together:

- The renderer runs on OpenGL ES 2.0 (`-DOPTION_USE_GLES=ON`, forced on
  Android). The same option works on desktop Linux for testing.
- `LauncherActivity` unpacks the game data into app storage on first start,
  then starts `WidelandsActivity` (SDL), which passes `--datadir` and
  `--homedir` to the game.
- Game output goes to `stdout.txt` in the home directory. If a run did not end
  cleanly, the launcher offers to share that log.
