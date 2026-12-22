package com.um.rainguard;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.repository.DemoData;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.ui.notifications.NotificationsActivity;
import com.um.rainguard.utils.Constants;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.Assert.*;

/** NOTIF-003. Run on a disposable device with the notification permission prompt resolved. */
@RunWith(AndroidJUnit4.class)
public class AlertExpiryTest {
    private static boolean visible(NotificationsActivity activity, Alert alert) {
        LinearLayout list = activity.findViewById(R.id.notif_alerts_container);
        for (int i = 0; i < list.getChildCount(); i++) {
            TextView title = list.getChildAt(i).findViewById(R.id.alert_title);
            if (alert.title.contentEquals(title.getText())) return true;
        }
        return false;
    }

    private static void await(ActivityScenario<NotificationsActivity> screen, Alert item,
                              boolean expected, long timeoutMs) {
        AtomicBoolean found = new AtomicBoolean();
        long end = SystemClock.elapsedRealtime() + timeoutMs;
        do {
            screen.onActivity(a -> found.set(visible(a, item)));
            if (found.get() == expected) return;
            SystemClock.sleep(75);
        } while (SystemClock.elapsedRealtime() < end);
        fail(item.title + " expected visible=" + expected);
    }

    private static Alert sample(String label) {
        Alert alert = new Alert();
        alert.title = label + " " + alert.alertId;
        alert.message = "Synthetic expiry test";
        return alert;
    }

    @Test public void expiryWhileOpenAndAfterResume() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        RainGuardDatabase db = RainGuardDatabase.getInstance(context);
        DemoData.seedIfEmpty(db);
        Alert control = sample("No expiry");
        Alert timed = sample("Timed");
        Alert old = sample("Already expired");
        old.expiresAt = System.currentTimeMillis() - 10000;
        db.alertDao().upsert(old);
        db.alertDao().upsert(control);
        context.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("remember", true)
                .putString("role", "admin")
                .putString("email", "admin@um.edu.my")
                .commit();
        Intent intent = new Intent(context, NotificationsActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Constants.EXTRA_EMAIL, "admin@um.edu.my")
                .putExtra(Constants.EXTRA_ROLE, "admin");
        try (ActivityScenario<NotificationsActivity> screen = ActivityScenario.launch(intent)) {
            await(screen, control, true, 12000);
            screen.onActivity(a -> assertFalse(visible(a, old)));
            timed.expiresAt = System.currentTimeMillis() + 4000;
            db.alertDao().upsert(timed);
            await(screen, timed, true, 3500);
            // No DB write, navigation or recreation between these two checks.
            await(screen, timed, false, 6000);
            assertTrue("Removed too early", System.currentTimeMillis() >= timed.expiresAt);
            screen.onActivity(a -> assertTrue(visible(a, control)));

            timed.expiresAt = System.currentTimeMillis() + 3500;
            db.alertDao().upsert(timed);
            await(screen, timed, true, 3000);
            screen.moveToState(Lifecycle.State.CREATED);
            SystemClock.sleep(Math.max(0, timed.expiresAt - System.currentTimeMillis() + 200));
            screen.moveToState(Lifecycle.State.RESUMED);
            await(screen, timed, false, 2000);
            screen.onActivity(a -> assertTrue(visible(a, control)));
        } finally {
            db.alertDao().deactivate(old.alertId);
            db.alertDao().deactivate(control.alertId);
            db.alertDao().deactivate(timed.alertId);
        }
    }
}
