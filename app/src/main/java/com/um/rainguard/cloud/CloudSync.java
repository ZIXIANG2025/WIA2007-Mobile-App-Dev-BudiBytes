package com.um.rainguard.cloud;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.room.InvalidationTracker;

import com.um.rainguard.database.RainGuardDatabase;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Keeps this phone and the cloud database in step while the app is on screen.
 *
 * <p>The screens still read and write Room only. This class notices changes in Room, sends them to
 * the cloud, and writes changes from other phones back into Room, where the screens pick them up
 * by themselves. With no internet the app carries on, and the changes are sent later.
 */
public final class CloudSync {

    private static final String TAG = "RainGuardCloud";
    private static final long EVERY_SECONDS = 10L;
    private static final long AFTER_CHANGE_MILLIS = 700L;

    private static volatile CloudSync instance;

    private final Context context;
    private final CloudConfig config;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();

    // Used on the main thread only.
    private int visibleScreens;
    private ScheduledFuture<?> timer;

    // Used on the worker thread only.
    private CloudSyncEngine engine;
    private String lastProblem;

    private volatile ScheduledFuture<?> soon;

    private CloudSync(Context context) {
        this.context = context;
        this.config = CloudConfig.load(context);
        if (!config.isEnabled()) {
            Log.i(TAG, "Cloud is off: no app/src/main/assets/cloud.properties. Data stays on this phone.");
        }
    }

    public static CloudSync getInstance(Context context) {
        if (instance == null) {
            synchronized (CloudSync.class) {
                if (instance == null) instance = new CloudSync(context.getApplicationContext());
            }
        }
        return instance;
    }

    /** Call from onStart. */
    public void screenStarted() {
        visibleScreens++;
        if (config.isEnabled() && timer == null) {
            timer = worker.scheduleWithFixedDelay(this::syncNow, 0L, EVERY_SECONDS, TimeUnit.SECONDS);
        }
    }

    /** Call from onStop. The timer rests while no screen of the app is visible. */
    public void screenStopped() {
        visibleScreens = Math.max(0, visibleScreens - 1);
        if (visibleScreens == 0 && timer != null) {
            timer.cancel(false);
            timer = null;
            worker.execute(this::syncNow);
        }
    }

    private void syncNow() {
        try {
            if (engine == null) engine = createEngine();
            CloudSyncEngine.Summary result = engine.sync();
            if (lastProblem != null) Log.i(TAG, "Cloud is working again.");
            lastProblem = null;
            if (result.sent + result.received + result.rejected > 0) {
                Log.i(TAG, "Synced: sent " + result.sent + ", received " + result.received
                        + ", refused " + result.rejected);
            }
        } catch (IOException | RuntimeException problem) {
            // Never crash the app because of the cloud. Say each new problem once, not every 10 s.
            String message = String.valueOf(problem.getMessage());
            if (!message.equals(lastProblem)) Log.w(TAG, "Cloud sync failed, will try again: " + message);
            lastProblem = message;
        }
    }

    private CloudSyncEngine createEngine() {
        RainGuardDatabase db = RainGuardDatabase.getInstance(context);
        SharedPreferences session = context.getSharedPreferences("rainguard-cloud", Context.MODE_PRIVATE);
        CloudApi api = new CloudApi(config.databaseUrl, config.apiKey, new CloudApi.TokenStore() {
            @Override
            public String loadRefreshToken() {
                return session.getString("refreshToken", null);
            }

            @Override
            public void saveRefreshToken(String token) {
                session.edit().putString("refreshToken", token).apply();
            }
        });
        // Tell us when the app saves something, so other phones see it within a second or two.
        db.getInvalidationTracker().addObserver(new InvalidationTracker.Observer(
                "reports", "ai_triage", "verification_logs", "alerts") {
            @Override
            public void onInvalidated(@NonNull Set<String> tables) {
                syncSoon();
            }
        });
        return new CloudSyncEngine(new RoomStore(db), api,
                new FileBase(new File(context.getFilesDir(), "cloud_base.json")));
    }

    private void syncSoon() {
        ScheduledFuture<?> waiting = soon;
        if (waiting != null && !waiting.isDone()) waiting.cancel(false);
        soon = worker.schedule(this::syncNow, AFTER_CHANGE_MILLIS, TimeUnit.MILLISECONDS);
    }

    /** Remembers each row as it was after the last sync. */
    private static final class FileBase implements CloudSyncEngine.BaseStore {
        private final File file;

        FileBase(File file) {
            this.file = file;
        }

        @Override
        public Map<CloudTable, Map<String, Map<String, Object>>> load() {
            try {
                return CloudJson.read(file.exists() ? readFile() : null);
            } catch (IOException | JSONException unreadable) {
                try {
                    return CloudJson.read(null);
                } catch (JSONException impossible) {
                    throw new IllegalStateException(impossible);
                }
            }
        }

        @Override
        public void save(Map<CloudTable, Map<String, Map<String, Object>>> base) throws IOException {
            // Write next to it, then swap, so a crash cannot leave half a file.
            File next = new File(file.getPath() + ".new");
            try (FileOutputStream out = new FileOutputStream(next)) {
                out.write(CloudJson.write(base).getBytes(StandardCharsets.UTF_8));
            } catch (JSONException broken) {
                throw new IOException(broken);
            }
            if (!next.renameTo(file)) throw new IOException("Could not save " + file.getName());
        }

        private String readFile() throws IOException {
            try (InputStream in = new FileInputStream(file)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        }
    }
}
