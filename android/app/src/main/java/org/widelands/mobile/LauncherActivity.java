package org.widelands.mobile;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import android.app.Activity;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * First screen. Unpacks the game data from the APK into app storage when it is
 * missing or from another build, then starts the game. If the previous run did
 * not end cleanly, offers to share the log first.
 */
public class LauncherActivity extends Activity {
    private static final String DATA_ASSET = "data.zip";
    private static final String VERSION_ASSET = "data.version";
    private static final int LOG_TAIL_BYTES = 40 * 1024;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status;
    private ProgressBar progress;
    private LinearLayout buttons;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildLayout();

        if (Paths.runningMarker(this).exists()) {
            showCrashChoice();
        } else {
            prepareAndStart();
        }
    }

    private void buildLayout() {
        int pad = (int) (24 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(pad * 3, pad, pad * 3, pad);

        TextView title = new TextView(this);
        title.setText("Widelands");
        title.setTextColor(0xFFF2D58A);
        title.setTextSize(32);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        status = new TextView(this);
        status.setTextColor(Color.LTGRAY);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, pad, 0, pad / 2);
        root.addView(status, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setVisibility(View.INVISIBLE);
        root.addView(progress, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);
        buttons.setPadding(0, pad / 2, 0, 0);
        root.addView(buttons, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }

    private Button addButton(String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(action);
        buttons.addView(b, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        return b;
    }

    // --- Crash report -------------------------------------------------------

    private void showCrashChoice() {
        status.setText("Widelands did not shut down cleanly last time.");
        addButton("Share log", v -> shareLog());
        addButton("Start game", v -> {
            buttons.removeAllViews();
            prepareAndStart();
        });
    }

    private void shareLog() {
        StringBuilder text = new StringBuilder();
        for (String name : new String[] {"stdout.txt", "stderr.txt"}) {
            text.append("===== ").append(name).append(" =====\n");
            text.append(readTail(new File(Paths.homeDir(this), name))).append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Widelands Android log");
        send.putExtra(Intent.EXTRA_TEXT, text.toString());
        startActivity(Intent.createChooser(send, "Share log"));
    }

    private static String readTail(File file) {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            long start = Math.max(0, in.length() - LOG_TAIL_BYTES);
            byte[] buf = new byte[(int) (in.length() - start)];
            in.seek(start);
            in.readFully(buf);
            return new String(buf, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "(no log: " + e.getMessage() + ")";
        }
    }

    // --- Data unpacking -----------------------------------------------------

    private void prepareAndStart() {
        final String wanted = readAsset(VERSION_ASSET).trim();
        final File stamp = new File(Paths.dataDir(this), ".version");
        if (!wanted.isEmpty() && wanted.equals(readFile(stamp).trim())) {
            startGame();
            return;
        }

        status.setText("Unpacking game data (first start only)…");
        progress.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                unpack(wanted, stamp);
                ui.post(this::startGame);
            } catch (final IOException e) {
                ui.post(() -> {
                    progress.setVisibility(View.INVISIBLE);
                    status.setText("Could not unpack the game data:\n" + e.getMessage()
                            + "\n\nCheck that the device has about 1 GB of free storage.");
                    addButton("Try again", v -> {
                        buttons.removeAllViews();
                        prepareAndStart();
                    });
                });
            }
        }, "unpack").start();
    }

    private void unpack(String version, File stamp) throws IOException {
        File dataDir = Paths.dataDir(this);
        deleteRecursively(dataDir);
        if (!dataDir.mkdirs()) {
            throw new IOException("cannot create " + dataDir);
        }
        String root = dataDir.getCanonicalPath() + File.separator;

        long total;
        try (AssetFileDescriptor fd = getAssets().openFd(DATA_ASSET)) {
            total = Math.max(1, fd.getLength());
        }

        byte[] buf = new byte[1 << 16];
        try (CountingStream counted = new CountingStream(getAssets().open(DATA_ASSET));
                ZipInputStream zip = new ZipInputStream(new BufferedInputStream(counted, 1 << 16))) {
            ZipEntry entry;
            int lastShown = -1;
            while ((entry = zip.getNextEntry()) != null) {
                File out = new File(dataDir, entry.getName());
                if (!out.getCanonicalPath().startsWith(root)) {
                    throw new IOException("bad entry " + entry.getName());
                }
                if (entry.isDirectory()) {
                    out.mkdirs();
                    continue;
                }
                out.getParentFile().mkdirs();
                try (OutputStream os = new BufferedOutputStream(new FileOutputStream(out), 1 << 16)) {
                    int n;
                    while ((n = zip.read(buf)) > 0) {
                        os.write(buf, 0, n);
                    }
                }
                final int permille = (int) (counted.count * 1000 / total);
                if (permille != lastShown) {
                    lastShown = permille;
                    ui.post(() -> progress.setProgress(permille));
                }
            }
        }

        try (OutputStream os = new FileOutputStream(stamp)) {
            os.write(version.getBytes(StandardCharsets.UTF_8));
        }
    }

    private void startGame() {
        try {
            Paths.runningMarker(this).createNewFile();
        } catch (IOException ignored) {
            // Only used for the crash prompt.
        }
        startActivity(new Intent(this, WidelandsActivity.class));
        finish();
    }

    // --- Small helpers ------------------------------------------------------

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            return readAll(in);
        } catch (IOException e) {
            return "";
        }
    }

    private static String readFile(File file) {
        try (InputStream in = new java.io.FileInputStream(file)) {
            return readAll(in);
        } catch (IOException e) {
            return "";
        }
    }

    private static String readAll(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        return out.toString("UTF-8");
    }

    private static void deleteRecursively(File f) {
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteRecursively(c);
            }
        }
        f.delete();
    }

    private static final class CountingStream extends java.io.FilterInputStream {
        volatile long count;

        CountingStream(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int b = super.read();
            if (b >= 0) {
                count++;
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) {
                count += n;
            }
            return n;
        }
    }
}
