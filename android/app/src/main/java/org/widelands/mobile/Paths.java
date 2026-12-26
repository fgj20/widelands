package org.widelands.mobile;

import java.io.File;

import android.content.Context;

final class Paths {
    private Paths() {}

    /** The unpacked game data (read-only for the game). */
    static File dataDir(Context c) {
        return new File(c.getFilesDir(), "data");
    }

    /** Savegames, configuration and logs. */
    static File homeDir(Context c) {
        File dir = new File(c.getFilesDir(), "home");
        dir.mkdirs();
        return dir;
    }

    /** Exists while the game runs; left behind if it crashes. */
    static File runningMarker(Context c) {
        return new File(homeDir(c), ".running");
    }
}
