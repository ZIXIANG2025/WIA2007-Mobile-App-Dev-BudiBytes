package com.um.rainguard.alerts;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.database.AlertDao;
import com.um.rainguard.database.UserDao;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AlertsRepositoryTest {

    private FakeAlertDao alertDao;
    private FakeUserDao userDao;
    private FakeNotificationDispatcher notificationDispatcher;
    private AlertsRepository repository;

    private User adminUser;
    private User studentUser;

    @Before
    public void setUp() {
        alertDao = new FakeAlertDao();
        userDao = new FakeUserDao();
        notificationDispatcher = new FakeNotificationDispatcher();
        repository = new AlertsRepository(alertDao, userDao, notificationDispatcher);

        adminUser = User.create("admin@um.edu.my", "Admin", UserRole.ADMIN);
        studentUser = User.create("student@um.edu.my", "Student", UserRole.STUDENT);
        studentUser.notifyHeavyRain = true;
        studentUser.notifyFlashFlood = true;
        studentUser.weeklySummary = false;
        studentUser.subscribedZones = "KK8,Faculty buildings";

        userDao.upsert(adminUser);
        userDao.upsert(studentUser);
    }

    @Test
    public void createAlert_adminCreatesWholeCampusAlert_succeeds() {
        long futureExpiry = System.currentTimeMillis() + 3_600_000L;
        Result<String> result = repository.createAlert(
                adminUser.userId,
                "Heavy rainfall warning",
                "Expect heavy rain across UM.",
                AlertLevel.SEVERE,
                Collections.emptyList(),
                Arrays.asList("Use covered walkways", "Avoid basement parking"),
                futureExpiry,
                "report-123"
        );

        assertTrue(result.isSuccess());
        assertNotNull(result.getData());
        Alert saved = alertDao.getById(result.getData());
        assertNotNull(saved);
        assertEquals("", saved.affectedAreas);
        assertEquals("report-123", saved.relatedReportId);
        assertEquals(2, saved.precautionList().size());
        assertTrue(notificationDispatcher.dispatchedIds.isEmpty());
    }

    @Test
    public void createAlert_emergencyLevel_triggersPushNotification() {
        Result<String> result = repository.createAlert(
                adminUser.userId,
                "Flash flood emergency",
                "Immediate flooding near KK8.",
                AlertLevel.EMERGENCY,
                Collections.singletonList("KK8"),
                Collections.singletonList("Move to higher ground"),
                null
        );

        assertTrue(result.isSuccess());
        assertEquals(1, notificationDispatcher.dispatchedIds.size());
        assertEquals(result.getData(), notificationDispatcher.dispatchedIds.get(0));
    }

    @Test
    public void createAlert_nonAdmin_isRejected() {
        Result<String> result = repository.createAlert(
                studentUser.userId,
                "Unauthorized alert",
                "Should not be allowed.",
                AlertLevel.INFO,
                Collections.emptyList(),
                Collections.emptyList(),
                null
        );

        assertFalse(result.isSuccess());
        assertNotNull(result.getErrorMessage());
        assertEquals(0, alertDao.count());
    }

    @Test
    public void createAlert_invalidInputs_areRejected() {
        Result<String> blankTitle = repository.createAlert(
                adminUser.userId, "   ", "Valid message", AlertLevel.INFO, null, null, null);
        assertFalse(blankTitle.isSuccess());

        Result<String> blankMessage = repository.createAlert(
                adminUser.userId, "Valid title", "  ", AlertLevel.INFO, null, null, null);
        assertFalse(blankMessage.isSuccess());

        Result<String> invalidZone = repository.createAlert(
                adminUser.userId, "Title", "Message", AlertLevel.ADVISORY,
                Collections.singletonList("Unknown Zone"), null, null);
        assertFalse(invalidZone.isSuccess());

        Result<String> pastExpiry = repository.createAlert(
                adminUser.userId, "Title", "Message", AlertLevel.ADVISORY,
                null, null, System.currentTimeMillis() - 10_000L);
        assertFalse(pastExpiry.isSuccess());
    }

    @Test
    public void deactivateAlert_adminDeactivatesAndCancelsNotification() {
        Result<String> created = repository.createAlert(
                adminUser.userId, "Emergency", "Evacuate low areas",
                AlertLevel.EMERGENCY, null, null, null);
        String alertId = created.getData();
        assertNotNull(alertId);

        Result<Void> studentAttempt = repository.deactivateAlert(studentUser.userId, alertId);
        assertFalse(studentAttempt.isSuccess());
        assertTrue(alertDao.getById(alertId).isActive);

        Result<Void> adminDeactivate = repository.deactivateAlert(adminUser.userId, alertId);
        assertTrue(adminDeactivate.isSuccess());
        assertFalse(alertDao.getById(alertId).isActive);
        assertTrue(notificationDispatcher.cancelledIds.contains(alertId));
    }

    @Test
    public void getAlertDetails_knownAndUnknownIds() {
        Result<String> created = repository.createAlert(
                adminUser.userId, "Advisory", "Watch for puddles",
                AlertLevel.ADVISORY, Collections.singletonList("KK8"),
                Collections.singletonList("Wear non-slip shoes"), null);
        String alertId = created.getData();
        assertNotNull(alertId);

        Result<Alert> found = repository.getAlertDetails(alertId);
        assertTrue(found.isSuccess());
        assertNotNull(found.getData());
        assertEquals("Advisory", found.getData().title);
        assertEquals(Collections.singletonList("Wear non-slip shoes"), found.getData().precautionList());

        Result<Alert> missing = repository.getAlertDetails("missing-id");
        assertFalse(missing.isSuccess());
        assertNull(missing.getData());
    }

    @Test
    public void filterActiveAlertsForUser_respectsExpiryZonesAndPreferenceToggles() {
        long now = 1_700_000_000_000L;

        Alert expired = makeAlert("expired", AlertLevel.SEVERE, "KK8", now - 1_000L, true);
        Alert inactive = makeAlert("inactive", AlertLevel.SEVERE, "KK8", now + 60_000L, false);
        Alert otherZone = makeAlert("otherZone", AlertLevel.ADVISORY, "KK1", now + 60_000L, true);
        Alert flashFlood = makeAlert("flashFlood", AlertLevel.ADVISORY, "KK8", now + 60_000L, true);
        Alert heavyRain = makeAlert("heavyRain", AlertLevel.SEVERE, "", now + 60_000L, true);
        Alert emergency = makeAlert("emergency", AlertLevel.EMERGENCY, "KK8", now + 60_000L, true);

        List<Alert> all = Arrays.asList(expired, inactive, otherZone, flashFlood, heavyRain, emergency);

        studentUser.notifyFlashFlood = false;
        studentUser.notifyHeavyRain = true;
        List<Alert> visibleToStudent = repository.filterActiveAlertsForUser(all, studentUser, now);

        assertEquals(2, visibleToStudent.size());
        assertEquals("heavyRain", visibleToStudent.get(0).alertId);
        assertEquals("emergency", visibleToStudent.get(1).alertId);

        List<Alert> visibleToAdmin = repository.filterActiveAlertsForUser(all, adminUser, now);
        assertEquals(4, visibleToAdmin.size());
    }

    @Test
    public void preferences_getAndSave_validateCampusZones() {
        Result<AlertPreferences> initial = repository.getPreferences(studentUser.userId);
        assertTrue(initial.isSuccess());
        assertNotNull(initial.getData());
        assertTrue(initial.getData().notifyHeavyRain);
        assertEquals(Arrays.asList("KK8", "Faculty buildings"), initial.getData().subscribedZones);

        Result<User> invalid = repository.savePreferences(
                studentUser.userId, true, false, true, Arrays.asList("KK8", "NotAZone"));
        assertFalse(invalid.isSuccess());

        Result<User> updated = repository.savePreferences(
                studentUser.userId, false, true, true, Arrays.asList("kk3", "Central campus", "KK3"));
        assertTrue(updated.isSuccess());
        assertNotNull(updated.getData());
        assertFalse(updated.getData().notifyHeavyRain);
        assertTrue(updated.getData().notifyFlashFlood);
        assertTrue(updated.getData().weeklySummary);
        assertEquals(Arrays.asList("KK3", "Central campus"), updated.getData().zones());
    }

    @Test
    public void getRiskOverview_returnsSampleOutlookAndHotspots() {
        RiskOverview overview = repository.getRiskOverview();
        assertNotNull(overview);
        assertFalse(overview.rainfallOutlook.isEmpty());
        assertFalse(overview.hotspots.isEmpty());
        assertTrue(overview.hotspots.get(0).riskScore > 0);
    }

    @Test
    public void updateAlert_changesTheAlertAndMarksItUpdated() {
        String id = publish("KK8");
        long created = alertDao.getById(id).createdAt;
        Result<String> result = repository.updateAlert(adminUser.userId, id, "Water rising", "Use the bridge",
                AlertLevel.EMERGENCY, Arrays.asList("KK8"), Collections.emptyList(), null);
        assertTrue(result.isSuccess());
        Alert alert = alertDao.getById(id);
        assertEquals("Water rising", alert.title);
        assertEquals(created, alert.createdAt);
        assertEquals("Updated", AlertsRepository.stateLabel(alert, System.currentTimeMillis()));
        assertTrue(notificationDispatcher.dispatchedIds.contains(id));
    }

    @Test
    public void updateAlert_isRefusedForStudentsAndEndedAlerts() {
        String id = publish("KK8");
        assertFalse(repository.updateAlert(studentUser.userId, id, "x", "y", AlertLevel.INFO,
                null, null, null).isSuccess());
        repository.deactivateAlert(adminUser.userId, id);
        assertFalse(repository.updateAlert(adminUser.userId, id, "x", "y", AlertLevel.INFO,
                null, null, null).isSuccess());
        assertNull(alertDao.getById(id).updatedAt);
    }

    @Test
    public void pastAlerts_onlyEndedOrExpiredOnesTheUserFollows() {
        long now = System.currentTimeMillis();
        Alert active = alertDao.getById(publish("KK8"));
        Alert expired = alertDao.getById(publish("KK8"));
        expired.expiresAt = now - 1L;
        Alert ended = alertDao.getById(publish("KK8"));
        ended.isActive = false;
        Alert otherZone = alertDao.getById(publish("KK1"));
        otherZone.isActive = false;

        assertEquals(Arrays.asList(expired, ended), repository.filterPastAlertsForUser(
                Arrays.asList(active, expired, ended, otherZone), studentUser, now));
        assertEquals("Active", AlertsRepository.stateLabel(active, now));
        assertEquals("Expired", AlertsRepository.stateLabel(expired, now));
        assertEquals("Ended", AlertsRepository.stateLabel(ended, now));
    }

    private String publish(String zone) {
        return repository.createAlert(adminUser.userId, "Flood", "Avoid the area", AlertLevel.ADVISORY,
                Arrays.asList(zone), Collections.emptyList(), null).getData();
    }

    @Test
    public void dispatcher_shouldTriggerPushOnlyForActiveEmergency() {
        AlertNotificationDispatcher dispatcher = new FakeNotificationDispatcher();
        Alert activeEmergency = makeAlert("e1", AlertLevel.EMERGENCY, "", null, true);
        Alert inactiveEmergency = makeAlert("e2", AlertLevel.EMERGENCY, "", null, false);
        Alert activeAdvisory = makeAlert("a1", AlertLevel.ADVISORY, "", null, true);

        assertTrue(dispatcher.shouldTriggerPush(activeEmergency));
        assertFalse(dispatcher.shouldTriggerPush(inactiveEmergency));
        assertFalse(dispatcher.shouldTriggerPush(activeAdvisory));
    }

    private Alert makeAlert(String id, AlertLevel level, String areas, Long expiresAt, boolean active) {
        Alert alert = new Alert();
        alert.alertId = id;
        alert.title = "Alert " + id;
        alert.message = "Message " + id;
        alert.level = level;
        alert.affectedAreas = areas;
        alert.expiresAt = expiresAt;
        alert.isActive = active;
        return alert;
    }

    private static class FakeAlertDao implements AlertDao {
        private final Map<String, Alert> store = new LinkedHashMap<>();

        @Override
        public void upsert(Alert alert) {
            store.put(alert.alertId, alert);
        }

        @Override
        public Alert getById(String alertId) {
            return store.get(alertId);
        }

        @Override
        public LiveData<List<Alert>> observeActive() {
            return new MutableLiveData<>(new ArrayList<>(store.values()));
        }

        @Override
        public LiveData<List<Alert>> observeActiveUnexpired(long nowMillis) {
            return new MutableLiveData<>(getActiveUnexpired(nowMillis));
        }

        @Override
        public List<Alert> getActiveUnexpired(long nowMillis) {
            List<Alert> active = new ArrayList<>();
            for (Alert alert : store.values()) {
                if (alert.isActive && (alert.expiresAt == null || alert.expiresAt > nowMillis)) {
                    active.add(alert);
                }
            }
            return active;
        }

        @Override
        public LiveData<List<Alert>> observeSince(long sinceMillis) {
            return new MutableLiveData<>(new ArrayList<>(store.values()));
        }

        @Override
        public void deactivate(String alertId) {
            Alert alert = store.get(alertId);
            if (alert != null) {
                alert.isActive = false;
            }
        }

        @Override
        public int count() {
            return store.size();
        }
    }

    private static class FakeUserDao implements UserDao {
        private final Map<String, User> store = new LinkedHashMap<>();

        @Override
        public void upsert(User user) {
            store.put(user.userId, user);
        }

        @Override
        public User getById(String userId) {
            return store.get(userId);
        }

        @Override
        public LiveData<User> observeById(String userId) {
            return new MutableLiveData<>(store.get(userId));
        }

        @Override
        public User getByEmail(String email) {
            for (User user : store.values()) {
                if (user.email.equalsIgnoreCase(email)) {
                    return user;
                }
            }
            return null;
        }

        @Override
        public int count() {
            return store.size();
        }
    }

    private static class FakeNotificationDispatcher extends AlertNotificationDispatcher {
        final List<String> dispatchedIds = new ArrayList<>();
        final List<String> cancelledIds = new ArrayList<>();

        @Override
        public void dispatchEmergencyNotification(@NonNull Alert alert) {
            if (shouldTriggerPush(alert)) {
                dispatchedIds.add(alert.alertId);
            }
        }

        @Override
        public void cancelNotification(@NonNull String alertId) {
            cancelledIds.add(alertId);
        }
    }
}
