package com.um.rainguard.ui.hazardmap;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads OpenStreetMap pictures. The rules of the free server are at
 * https://operations.osmfoundation.org/policies/tiles/: say which app is asking, keep a copy for at
 * least 7 days, show the credit line, and never download an area in advance.
 */
final class MapTileStore {
    interface Listener {
        /** Called on the main thread. */
        void onTile(boolean loaded);
    }

    private static final String SERVER = "https://tile.openstreetmap.org/";
    private static final String APP_NAME =
            "UMRainGuard/1.0 (+https://github.com/leejiancheng41-create/WIA2007-Mobile-App-Dev-BudiBytes)";
    private static final long KEEP_MILLIS = 7L * 24L * 60L * 60L * 1000L;
    private static final long RETRY_MILLIS = 15_000L;
    private static final ExecutorService LOADER = Executors.newFixedThreadPool(2);

    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> memory = new LruCache<>(60);
    // Both are used on the main thread only.
    private final Set<String> loading = new HashSet<>();
    private final Map<String, Long> failedAt = new HashMap<>();
    private final File folder;
    private final Listener listener;
    private volatile boolean closed;

    MapTileStore(Context context, Listener listener) {
        folder = new File(context.getCacheDir(), "map_tiles");
        this.listener = listener;
    }

    /** The picture if it is in memory, otherwise null. */
    Bitmap peek(int zoom, int x, int y) {
        return memory.get(zoom + "/" + x + "/" + y);
    }

    /** Starts loading a picture unless that is already happening or has just failed. */
    void request(int zoom, int x, int y) {
        String key = zoom + "/" + x + "/" + y;
        Long failed = failedAt.get(key);
        if (failed != null && System.currentTimeMillis() - failed < RETRY_MILLIS) return;
        if (closed || !loading.add(key)) return;
        LOADER.execute(() -> {
            Bitmap picture = closed ? null : load(key);
            main.post(() -> {
                loading.remove(key);
                if (closed) return;
                if (picture == null) {
                    failedAt.put(key, System.currentTimeMillis());
                } else {
                    failedAt.remove(key);
                    memory.put(key, picture);
                }
                listener.onTile(picture != null);
            });
        });
    }

    void close() {
        closed = true;
    }

    private Bitmap load(String key) {
        File file = new File(folder, key.replace('/', '_') + ".png");
        boolean saved = file.isFile();
        if (saved && System.currentTimeMillis() - file.lastModified() < KEEP_MILLIS) {
            Bitmap picture = decode(file);
            if (picture != null) return picture;
        }
        try {
            byte[] bytes = download(SERVER + key + ".png");
            Bitmap picture = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (picture != null) {
                save(file, bytes);
                return picture;
            }
        } catch (IOException offline) {
            // An old copy is better than an empty square.
        }
        return saved ? decode(file) : null;
    }

    private static Bitmap decode(File file) {
        return BitmapFactory.decodeFile(file.getPath());
    }

    private static byte[] download(String address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        try {
            connection.setRequestProperty("User-Agent", APP_NAME);
            connection.setConnectTimeout(8_000);
            connection.setReadTimeout(8_000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IOException("Map server answered " + connection.getResponseCode());
            }
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                return out.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    /** Written under another name first, so a half-written picture is never used. */
    private void save(File file, byte[] bytes) {
        if (!folder.isDirectory() && !folder.mkdirs()) return;
        File temporary = new File(folder, file.getName() + "." + Thread.currentThread().getId());
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(bytes);
        } catch (IOException full) {
            temporary.delete();
            return;
        }
        if (!temporary.renameTo(file)) temporary.delete();
    }
}
