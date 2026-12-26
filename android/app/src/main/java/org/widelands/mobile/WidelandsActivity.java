package org.widelands.mobile;


import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;

import android.util.DisplayMetrics;

import org.libsdl.app.SDLActivity;

/** Runs the game. SDL does the heavy lifting; we only say what to load and where the files are. */
public class WidelandsActivity extends SDLActivity {
    @Override
    protected String[] getLibraries() {
        return new String[] {"SDL2", "main"};
    }

    @Override
    protected String[] getArguments() {
        ArrayList<String> args = new ArrayList<>();
        args.add("--datadir=" + Paths.dataDir(this).getAbsolutePath());
        args.add("--homedir=" + Paths.homeDir(this).getAbsolutePath());
        args.add("--skip_check_datadir_version");
        args.add("--fullscreen");
        if (!configHas("ui_scaling_factor_quarters")) {
            args.add("--ui_scaling_factor_quarters=" + defaultUiScaleQuarters());
        }
        return args.toArray(new String[0]);
    }

    /**
     * The desktop interface is laid out for roughly 540 px of height per unit
     * of scale. Pick the scale (in quarters) that gives a phone screen about
     * that much room, so text and buttons are readable on first start.
     */
    private int defaultUiScaleQuarters() {
        DisplayMetrics metrics = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
        int shortSide = Math.min(metrics.widthPixels, metrics.heightPixels);
        return Math.max(4, Math.min(12, Math.round(shortSide * 4 / 540f)));
    }

    /** Whether the game's config file already holds a value for {@code key}. */
    private boolean configHas(String key) {
        File config = new File(Paths.homeDir(this), "config");
        try (BufferedReader in = new BufferedReader(new FileReader(config))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith(key + "=")) {
                    return true;
                }
            }
        } catch (IOException e) {
            // No config yet: first start.
        }
        return false;
    }

    @Override
    protected void onDestroy() {
        // Reaching this point means the game was not killed by a crash.
        Paths.runningMarker(this).delete();
        super.onDestroy();
    }
}
