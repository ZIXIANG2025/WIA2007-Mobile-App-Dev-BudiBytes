package com.um.rainguard.alerts;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.AlertSource;
import com.um.rainguard.data.model.CampusZones;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.database.AlertDao;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.database.UserDao;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class AlertsRepository {

    private static final long HISTORY_MILLIS = 7L * 24L * 60L * 60L * 1000L;

    private static volatile AlertsRepository instance;

    private final AlertDao alertDao;
    private final UserDao userDao;
    private final AlertNotificationDispatcher notificationDispatcher;

    public AlertsRepository(@NonNull AlertDao alertDao,
                            @NonNull UserDao userDao,
                            @NonNull AlertNotificationDispatcher notificationDispatcher) {
        this.alertDao = alertDao;
        this.userDao = userDao;
        this.notificationDispatcher = notificationDispatcher;
    }

    public static AlertsRepository getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (AlertsRepository.class) {
                if (instance == null) {
                    RainGuardDatabase db = RainGuardDatabase.getInstance(context);
                    instance = new AlertsRepository(
                            db.alertDao(),
                            db.userDao(),
                            new AlertNotificationDispatcher(context)
                    );
                }
            }
        }
        return instance;
    }

    public LiveData<List<Alert>> getActiveAlerts(@Nullable List<String> subscribedZones) {
        MediatorLiveData<List<Alert>> filtered = new MediatorLiveData<>();
        LiveData<List<Alert>> source = alertDao.observeActiveUnexpired(System.currentTimeMillis());
        filtered.addSource(source, alerts -> {
            long now = System.currentTimeMillis();
            List<Alert> result = filterActiveAlerts(alerts, subscribedZones, now);
            dispatchEmergencyAlerts(result);
            filtered.setValue(result);
        });
        return filtered;
    }

    public LiveData<List<Alert>> getActiveAlertsForUser(@Nullable User user) {
        MediatorLiveData<List<Alert>> filtered = new MediatorLiveData<>();
        LiveData<List<Alert>> source = alertDao.observeActiveUnexpired(System.currentTimeMillis());
        filtered.addSource(source, alerts -> {
            long now = System.currentTimeMillis();
            List<Alert> result = filterActiveAlertsForUser(alerts, user, now);
            dispatchEmergencyAlerts(result);
            filtered.setValue(result);
        });
        return filtered;
    }

    /** Every alert of the last 7 days, active or not (FR3.3). */
    public LiveData<List<Alert>> observeRecentAlerts() {
        return alertDao.observeSince(System.currentTimeMillis() - HISTORY_MILLIS);
    }

    /** The alerts a user may see that are no longer active. */
    public List<Alert> filterPastAlertsForUser(@Nullable List<Alert> alerts,
                                               @Nullable User user,
                                               long nowMillis) {
        List<Alert> out = new ArrayList<>();
        if (alerts == null) return out;
        for (Alert alert : alerts) {
            if (alert == null || !matchesUserPreferences(alert, user)) continue;
            if (!alert.isActive || isAlertExpired(alert, nowMillis)) out.add(alert);
        }
        return out;
    }

    /** Active, Updated, Expired or Ended (switched off early by an administrator). */
    @NonNull
    public static String stateLabel(@NonNull Alert alert, long nowMillis) {
        if (!alert.isActive) return "Ended";
        if (alert.expiresAt != null && alert.expiresAt <= nowMillis) return "Expired";
        return alert.updatedAt != null ? "Updated" : "Active";
    }

    /** Changes a published alert. It keeps its id and publishing time, and becomes "Updated". */
    public Result<String> updateAlert(@NonNull String adminId,
                                      @NonNull String alertId,
                                      @NonNull String title,
                                      @NonNull String message,
                                      @NonNull AlertLevel level,
                                      @Nullable List<String> affectedAreas,
                                      @Nullable List<String> precautions,
                                      @Nullable Long expiresAt) {
        if (resolveAdmin(adminId) == null) {
            return Result.failure("Not allowed: admin access required.");
        }
        long now = System.currentTimeMillis();
        Alert alert = alertDao.getById(alertId.trim());
        if (alert == null) {
            return Result.failure("Alert not found.");
        }
        if (!alert.isActive || isAlertExpired(alert, now)) {
            return Result.failure("This alert has ended. Publish a new one instead.");
        }
        String cleanTitle = title.trim();
        String cleanMessage = message.trim();
        if (cleanTitle.isEmpty() || cleanMessage.isEmpty()) {
            return Result.failure("Alert title and message are required.");
        }
        List<String> normalizedAreas = normalizeZones(affectedAreas);
        if (normalizedAreas == null) {
            return Result.failure("Affected areas must use valid campus zones.");
        }
        if (expiresAt != null && expiresAt <= now) {
            return Result.failure("Expiry time must be in the future.");
        }
        alert.title = cleanTitle;
        alert.message = cleanMessage;
        alert.level = level;
        alert.affectedAreas = String.join(",", normalizedAreas);
        alert.precautions = formatPrecautions(precautions);
        alert.expiresAt = expiresAt;
        alert.updatedAt = now;
        alertDao.upsert(alert);
        if (notificationDispatcher.shouldTriggerPush(alert)) {
            notificationDispatcher.dispatchEmergencyNotification(alert);
        }
        return Result.success(alert.alertId);
    }

    public List<Alert> filterActiveAlerts(@Nullable List<Alert> alerts,
                                          @Nullable List<String> subscribedZones,
                                          long nowMillis) {
        if (alerts == null || alerts.isEmpty()) {
            return Collections.emptyList();
        }
        List<Alert> out = new ArrayList<>();
        for (Alert alert : alerts) {
            if (alert == null || !alert.isActive) continue;
            if (isAlertExpired(alert, nowMillis)) continue;
            if (!matchesSubscribedZones(alert, subscribedZones)) continue;
            out.add(alert);
        }
        return out;
    }

    public List<Alert> filterActiveAlertsForUser(@Nullable List<Alert> alerts,
                                                 @Nullable User user,
                                                 long nowMillis) {
        if (alerts == null || alerts.isEmpty()) {
            return Collections.emptyList();
        }
        List<Alert> out = new ArrayList<>();
        for (Alert alert : alerts) {
            if (alert == null || !alert.isActive) continue;
            if (isAlertExpired(alert, nowMillis)) continue;
            if (!matchesUserPreferences(alert, user)) continue;
            out.add(alert);
        }
        return out;
    }

    private void dispatchEmergencyAlerts(@NonNull List<Alert> alerts) {
        for (Alert alert : alerts) {
            if (alert.level == AlertLevel.EMERGENCY) {
                notificationDispatcher.dispatchEmergencyNotification(alert);
            }
        }
    }

    public Result<Alert> getAlertDetails(@NonNull String alertId) {
        String trimmed = alertId.trim();
        if (trimmed.isEmpty()) {
            return Result.failure("Alert ID is required.");
        }
        Alert alert = alertDao.getById(trimmed);
        if (alert == null) {
            return Result.failure("Alert not found.");
        }
        return Result.success(alert);
    }

    public Result<String> createAlert(@NonNull String adminId,
                                      @NonNull String title,
                                      @NonNull String message,
                                      @NonNull AlertLevel level,
                                      @Nullable List<String> affectedAreas,
                                      @Nullable List<String> precautions,
                                      @Nullable Long expiresAt) {
        return createAlert(adminId, title, message, level, affectedAreas, precautions, expiresAt, null);
    }

    public Result<String> createAlert(@NonNull String adminId,
                                      @NonNull String title,
                                      @NonNull String message,
                                      @NonNull AlertLevel level,
                                      @Nullable List<String> affectedAreas,
                                      @Nullable List<String> precautions,
                                      @Nullable Long expiresAt,
                                      @Nullable String relatedReportId) {
        User actor = resolveAdmin(adminId);
        if (actor == null) {
            return Result.failure("Not allowed: admin access required.");
        }
        String cleanTitle = title.trim();
        if (cleanTitle.isEmpty()) {
            return Result.failure("Alert title is required.");
        }
        String cleanMessage = message.trim();
        if (cleanMessage.isEmpty()) {
            return Result.failure("Alert message is required.");
        }
        List<String> normalizedAreas = normalizeZones(affectedAreas);
        if (normalizedAreas == null) {
            return Result.failure("Affected areas must use valid campus zones.");
        }
        long now = System.currentTimeMillis();
        if (expiresAt != null && expiresAt <= now) {
            return Result.failure("Expiry time must be in the future.");
        }

        Alert alert = new Alert();
        alert.title = cleanTitle;
        alert.message = cleanMessage;
        alert.level = level;
        alert.affectedAreas = String.join(",", normalizedAreas);
        alert.precautions = formatPrecautions(precautions);
        alert.source = AlertSource.MANUAL;
        alert.relatedReportId = (relatedReportId == null || relatedReportId.trim().isEmpty())
                ? null
                : relatedReportId.trim();
        alert.createdBy = actor.userId;
        alert.createdAt = now;
        alert.expiresAt = expiresAt;
        alert.isActive = true;

        alertDao.upsert(alert);
        if (alert.level == AlertLevel.EMERGENCY || notificationDispatcher.shouldTriggerPush(alert)) {
            notificationDispatcher.dispatchEmergencyNotification(alert);
        }
        return Result.success(alert.alertId);
    }

    public Result<Void> deactivateAlert(@NonNull String adminId, @NonNull String alertId) {
        User actor = resolveAdmin(adminId);
        if (actor == null) {
            return Result.failure("Not allowed: admin access required.");
        }
        String trimmedId = alertId.trim();
        if (trimmedId.isEmpty()) {
            return Result.failure("Alert ID is required.");
        }
        Alert existing = alertDao.getById(trimmedId);
        if (existing == null) {
            return Result.failure("Alert not found.");
        }
        alertDao.deactivate(trimmedId);
        notificationDispatcher.cancelNotification(trimmedId);
        return Result.success(null);
    }

    public Result<AlertPreferences> getPreferences(@NonNull String userId) {
        String trimmedId = userId.trim();
        if (trimmedId.isEmpty()) {
            return Result.failure("User ID is required.");
        }
        User user = userDao.getById(trimmedId);
        if (user == null) {
            return Result.failure("User not found.");
        }
        return Result.success(AlertPreferences.fromUser(user));
    }

    public Result<User> savePreferences(@NonNull String userId,
                                        boolean notifyHeavyRain,
                                        boolean notifyFlashFlood,
                                        boolean weeklySummary,
                                        @NonNull List<String> zones) {
        String trimmedId = userId.trim();
        if (trimmedId.isEmpty()) {
            return Result.failure("User ID is required.");
        }
        List<String> normalized = normalizeZones(zones);
        if (normalized == null) {
            return Result.failure("Selected zones must come from the campus zone list.");
        }
        User user = userDao.getById(trimmedId);
        if (user == null) {
            return Result.failure("User not found.");
        }
        user.notifyHeavyRain = notifyHeavyRain;
        user.notifyFlashFlood = notifyFlashFlood;
        user.weeklySummary = weeklySummary;
        user.subscribedZones = String.join(",", normalized);
        userDao.upsert(user);
        return Result.success(user);
    }

    public RiskOverview getRiskOverview() {
        List<RiskOverview.HotspotRisk> hotspots = new ArrayList<>();
        hotspots.add(new RiskOverview.HotspotRisk(
                "Faculty buildings",
                "Faculty of Engineering, Block A",
                92,
                90,
                60,
                95,
                "Clear before 2 PM rain peak; install leaf guard on box culvert"
        ));
        hotspots.add(new RiskOverview.HotspotRisk(
                "KK8",
                "KK8 walkway to bus stop",
                78,
                85,
                45,
                70,
                "Jet-flush stagnant section; check gradient near bus stop"
        ));
        hotspots.add(new RiskOverview.HotspotRisk(
                "Central campus",
                "Main Library back entrance",
                54,
                70,
                30,
                40,
                "Monitor during rain; schedule routine desilting"
        ));
        return new RiskOverview(
                "Heavy afternoon showers expected (2 PM - 6 PM)",
                "Sample campus outlook based on rainfall intensity, terrain slope, and drainage blockage recurrence.",
                System.currentTimeMillis(),
                hotspots
        );
    }

    public boolean isAlertExpired(@NonNull Alert alert, long nowMillis) {
        return alert.expiresAt != null && alert.expiresAt <= nowMillis;
    }

    public boolean matchesSubscribedZones(@NonNull Alert alert, @Nullable List<String> subscribedZones) {
        List<String> areas = alert.areas();
        if (areas.isEmpty()) {
            return true;
        }
        if (subscribedZones == null) {
            return true;
        }
        if (subscribedZones.isEmpty()) {
            return false;
        }
        for (String area : areas) {
            for (String zone : subscribedZones) {
                if (zone != null && area.equalsIgnoreCase(zone.trim())) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean matchesUserPreferences(@NonNull Alert alert, @Nullable User user) {
        if (user == null || user.role.isAdmin()) {
            return true;
        }
        if (!matchesSubscribedZones(alert, user.zones())) {
            return false;
        }
        if (alert.level == AlertLevel.EMERGENCY) {
            return true;
        }
        if (alert.level == AlertLevel.SEVERE && !user.notifyHeavyRain) {
            return false;
        }
        if (alert.level == AlertLevel.ADVISORY && !user.notifyFlashFlood) {
            return false;
        }
        return true;
    }

    public boolean areValidZones(@Nullable List<String> zones) {
        if (zones == null) {
            return false;
        }
        for (String zone : zones) {
            if (canonicalZone(zone) == null) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private User resolveAdmin(@NonNull String adminId) {
        String trimmed = adminId.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        User user = userDao.getById(trimmed);
        if (user == null || !user.role.isAdmin()) {
            return null;
        }
        return user;
    }

    @Nullable
    protected List<String> normalizeZones(@Nullable List<String> zones) {
        if (zones == null || zones.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String zone : zones) {
            String canonical = canonicalZone(zone);
            if (canonical == null) {
                return null;
            }
            normalized.add(canonical);
        }
        return new ArrayList<>(normalized);
    }

    @Nullable
    private String canonicalZone(@Nullable String zone) {
        if (zone == null) {
            return null;
        }
        String trimmed = zone.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        for (String valid : CampusZones.ALL) {
            if (valid.equalsIgnoreCase(trimmed)) {
                return valid;
            }
        }
        return null;
    }

    @NonNull
    private String formatPrecautions(@Nullable List<String> precautions) {
        if (precautions == null || precautions.isEmpty()) {
            return "";
        }
        List<String> lines = new ArrayList<>();
        for (String line : precautions) {
            if (line != null && !line.trim().isEmpty()) {
                lines.add(line.trim());
            }
        }
        return String.join("\n", lines);
    }

    protected AlertDao getAlertDao() {
        return alertDao;
    }

    protected UserDao getUserDao() {
        return userDao;
    }

    protected AlertNotificationDispatcher getNotificationDispatcher() {
        return notificationDispatcher;
    }
}
