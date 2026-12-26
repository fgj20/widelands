package org.widelands.mobile;


import org.libsdl.app.SDLActivity;

/** Runs the game. SDL does the heavy lifting; we only say what to load and where the files are. */
public class WidelandsActivity extends SDLActivity {
    @Override
    protected String[] getLibraries() {
        return new String[] {"SDL2", "main"};
    }

    @Override
    protected String[] getArguments() {
        return new String[] {
            "--datadir=" + Paths.dataDir(this).getAbsolutePath(),
            "--homedir=" + Paths.homeDir(this).getAbsolutePath(),
            "--skip_check_datadir_version",
            "--fullscreen",
        };
    }

    @Override
    protected void onDestroy() {
        // Reaching this point means the game was not killed by a crash.
        Paths.runningMarker(this).delete();
        super.onDestroy();
    }
}
