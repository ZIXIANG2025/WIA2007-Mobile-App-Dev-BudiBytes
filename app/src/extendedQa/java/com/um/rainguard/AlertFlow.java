package com.um.rainguard;

import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;

import static org.junit.Assert.*;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.um.rainguard.data.model.*;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.ui.notifications.NotificationsActivity;
import com.um.rainguard.utils.Constants;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AlertFlow {
    final Instrumentation i = InstrumentationRegistry.getInstrumentation();
    final Context c = i.getTargetContext();
    final RainGuardDatabase db = RainGuardDatabase.getInstance(c);
    final String example = "QA visible", old = "QA expired";

    void log(String s) {
        android.os.Bundle b = new android.os.Bundle();
        b.putString("stream", "\nFIELD " + s + "\n");
        i.sendStatus(2, b);
    }

    boolean shown(Activity a, String title) {
        LinearLayout l = a.findViewById(R.id.notif_alerts_container);
        for (int j = 0; j < l.getChildCount(); j++)
            if (((TextView) l.getChildAt(j).findViewById(R.id.alert_title))
                    .getText()
                    .toString()
                    .equals(title)) return true;
        return false;
    }

    @Test
    public void expiryAndRevoke() throws Exception {
        com.um.rainguard.data.repository.DemoData.seedIfEmpty(db);
        Alert stale = new Alert();
        stale.title = old;
        stale.expiresAt = System.currentTimeMillis() - 10000;
        stale.message = "Test expired";
        Alert current = new Alert();
        current.title = example;
        current.expiresAt = System.currentTimeMillis() + 300000;
        current.message = "Test active";
        db.alertDao().upsert(stale);
        db.alertDao().upsert(current);
        c.getSharedPreferences(Constants.PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("remember", true)
                .putString("role", "admin")
                .putString("email", "admin@um.edu.my")
                .commit();
        Intent t =
                new Intent(c, NotificationsActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(Constants.EXTRA_EMAIL, "admin@um.edu.my")
                        .putExtra(Constants.EXTRA_ROLE, "admin");
        try (ActivityScenario<NotificationsActivity> sc = ActivityScenario.launch(t)) {
            SystemClock.sleep(1300);
            i.waitForIdleSync();
            sc.onActivity(
                    a -> {
                        assertTrue(shown(a, example));
                        assertFalse(shown(a, old));
                    });
            log("NOTIF-003 expired hidden with active control");
            long now = System.currentTimeMillis();
            current.expiresAt = now + 2000;
            db.alertDao().upsert(current);
            SystemClock.sleep(3700);
            i.waitForIdleSync();
            sc.onActivity(
                    a -> {
                        assertFalse(shown(a, example));
                        log("Expires while open: visible=" + shown(a, example));
                    });
            sc.recreate();
            SystemClock.sleep(1200);
            sc.onActivity(a -> assertFalse(shown(a, example)));
            Alert urgent = new Alert();
            urgent.level = AlertLevel.EMERGENCY;
            urgent.title = "QA emergency";
            urgent.message = "Synthetic emulator only";
            db.alertDao().upsert(urgent);
            SystemClock.sleep(1000);
            sc.onActivity(a -> assertTrue(shown(a, urgent.title)));
            int perm = c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS);
            log("NOTIF-002 permission=" + perm + " emergency present in-app");
            assertEquals(-1, perm);
            db.alertDao().deactivate(urgent.alertId);
            SystemClock.sleep(1100);
            sc.onActivity(a -> assertFalse(shown(a, urgent.title)));
            log("Deactivated emergency removed from screen");
        }
    }
}
