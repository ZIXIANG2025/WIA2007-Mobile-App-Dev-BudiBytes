package com.um.rainguard.alerts;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.ui.auth.MainActivity;
import com.um.rainguard.utils.Constants;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AlertNotificationDispatcher {

    public static final String CHANNEL_EMERGENCY_ID = "rainguard_emergency_alerts";
    public static final String CHANNEL_GENERAL_ID = "rainguard_general_alerts";
    private static final String NOTIFIED_PREFERENCES = "rainguard_notified_alerts";
    private static final String KEY_NOTIFIED_IDS = "alert_ids";

    @Nullable
    private final Context appContext;
    /** Alerts this phone has already announced. Saved, so a restart does not announce them again. */
    private final Set<String> dispatchedAlertIds = Collections.synchronizedSet(new HashSet<>());

    public AlertNotificationDispatcher(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        dispatchedAlertIds.addAll(notifiedPreferences(appContext)
                .getStringSet(KEY_NOTIFIED_IDS, Collections.emptySet()));
    }

    protected AlertNotificationDispatcher() {
        this.appContext = null;
    }

    @Nullable
    public Context getAppContext() {
        return appContext;
    }

    public void createNotificationChannels() {
        if (appContext == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = appContext.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel emergency = new NotificationChannel(
                CHANNEL_EMERGENCY_ID,
                "Emergency Campus Alerts",
                NotificationManager.IMPORTANCE_HIGH
        );
        emergency.setDescription("Immediate flood and severe weather emergencies on campus.");
        emergency.enableVibration(true);

        NotificationChannel general = new NotificationChannel(
                CHANNEL_GENERAL_ID,
                "Campus Safety Updates",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        general.setDescription("Heavy rainfall warnings, advisories, and drainage updates.");

        manager.createNotificationChannel(emergency);
        manager.createNotificationChannel(general);
    }

    public boolean shouldTriggerPush(@NonNull Alert alert) {
        return alert.isActive && alert.level == AlertLevel.EMERGENCY;
    }

    public void dispatchEmergencyNotification(@NonNull Alert alert) {
        if (!shouldTriggerPush(alert) || appContext == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (!dispatchedAlertIds.add(alert.alertId)) {
            return;
        }
        saveDispatchedIds();

        createNotificationChannels();

        Intent openApp = new Intent(appContext, MainActivity.class);
        openApp.putExtra(Constants.EXTRA_PAGE, "notifications");
        openApp.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                appContext,
                notificationId(alert.alertId),
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String body = buildNotificationBody(alert);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, CHANNEL_EMERGENCY_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("EMERGENCY: " + alert.title)
                .setContentText(alert.message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        NotificationManagerCompat.from(appContext).notify(notificationId(alert.alertId), builder.build());
    }

    public void cancelNotification(@NonNull String alertId) {
        dispatchedAlertIds.remove(alertId);
        if (appContext == null) {
            return;
        }
        saveDispatchedIds();
        NotificationManagerCompat.from(appContext).cancel(notificationId(alertId));
    }

    private void saveDispatchedIds() {
        synchronized (dispatchedAlertIds) {
            notifiedPreferences(appContext).edit()
                    .putStringSet(KEY_NOTIFIED_IDS, new HashSet<>(dispatchedAlertIds))
                    .apply();
        }
    }

    private static SharedPreferences notifiedPreferences(Context context) {
        return context.getSharedPreferences(NOTIFIED_PREFERENCES, Context.MODE_PRIVATE);
    }

    private String buildNotificationBody(@NonNull Alert alert) {
        StringBuilder sb = new StringBuilder(alert.message);
        List<String> precautions = alert.precautionList();
        if (!precautions.isEmpty()) {
            sb.append("\nPrecautions:");
            for (String item : precautions) {
                sb.append("\n- ").append(item);
            }
        }
        return sb.toString();
    }

    private int notificationId(@NonNull String alertId) {
        return Math.abs(alertId.hashCode());
    }
}
