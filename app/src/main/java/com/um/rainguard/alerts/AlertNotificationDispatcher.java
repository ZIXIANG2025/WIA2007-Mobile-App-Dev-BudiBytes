package com.um.rainguard.alerts;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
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

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AlertNotificationDispatcher {

    public static final String CHANNEL_EMERGENCY_ID = "rainguard_emergency_alerts";
    public static final String CHANNEL_GENERAL_ID = "rainguard_general_alerts";

    @Nullable
    private final Context appContext;
    private final Set<String> dispatchedAlertIds = Collections.synchronizedSet(new HashSet<>());

    public AlertNotificationDispatcher(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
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

        createNotificationChannels();

        Intent openApp = new Intent(appContext, MainActivity.class);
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
        NotificationManagerCompat.from(appContext).cancel(notificationId(alertId));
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
