package com.um.rainguard.alerts;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.database.RainGuardDatabase;

import java.util.List;

public class AlertsViewModel extends AndroidViewModel {

    private final AlertsRepository repository;

    private final MutableLiveData<Result<Alert>> alertDetails = new MutableLiveData<>();
    private final MutableLiveData<Result<String>> createAlertResult = new MutableLiveData<>();
    private final MutableLiveData<Result<String>> updateAlertResult = new MutableLiveData<>();
    private final MutableLiveData<Result<Void>> deactivateAlertResult = new MutableLiveData<>();
    private final MutableLiveData<Result<AlertPreferences>> preferences = new MutableLiveData<>();
    private final MutableLiveData<Result<User>> savePreferencesResult = new MutableLiveData<>();
    private final MutableLiveData<RiskOverview> riskOverview = new MutableLiveData<>();

    public AlertsViewModel(@NonNull Application application) {
        super(application);
        this.repository = AlertsRepository.getInstance(application);
    }

    public LiveData<List<Alert>> getActiveAlerts(@Nullable List<String> subscribedZones) {
        return repository.getActiveAlerts(subscribedZones);
    }

    public LiveData<List<Alert>> getActiveAlertsForUser(@Nullable User user) {
        return repository.getActiveAlertsForUser(user);
    }

    public LiveData<List<Alert>> observeRecentAlerts() {
        return repository.observeRecentAlerts();
    }

    public List<Alert> filterPastAlertsForUser(@Nullable List<Alert> alerts, @Nullable User user) {
        return repository.filterPastAlertsForUser(alerts, user, System.currentTimeMillis());
    }

    public LiveData<Result<Alert>> getAlertDetails() {
        return alertDetails;
    }

    public void loadAlertDetails(@NonNull String alertId) {
        RainGuardDatabase.databaseExecutor.execute(() ->
                alertDetails.postValue(repository.getAlertDetails(alertId)));
    }

    public LiveData<Result<String>> getCreateAlertResult() {
        return createAlertResult;
    }

    public void createAlert(@NonNull String adminId,
                            @NonNull String title,
                            @NonNull String message,
                            @NonNull AlertLevel level,
                            @Nullable List<String> affectedAreas,
                            @Nullable List<String> precautions,
                            @Nullable Long expiresAt) {
        createAlert(adminId, title, message, level, affectedAreas, precautions, expiresAt, null);
    }

    public void createAlert(@NonNull String adminId,
                            @NonNull String title,
                            @NonNull String message,
                            @NonNull AlertLevel level,
                            @Nullable List<String> affectedAreas,
                            @Nullable List<String> precautions,
                            @Nullable Long expiresAt,
                            @Nullable String relatedReportId) {
        RainGuardDatabase.databaseExecutor.execute(() ->
                createAlertResult.postValue(repository.createAlert(
                        adminId, title, message, level, affectedAreas, precautions, expiresAt, relatedReportId)));
    }

    public LiveData<Result<String>> getUpdateAlertResult() {
        return updateAlertResult;
    }

    public void updateAlert(@NonNull String adminId,
                            @NonNull String alertId,
                            @NonNull String title,
                            @NonNull String message,
                            @NonNull AlertLevel level,
                            @Nullable List<String> affectedAreas,
                            @Nullable List<String> precautions,
                            @Nullable Long expiresAt) {
        RainGuardDatabase.databaseExecutor.execute(() ->
                updateAlertResult.postValue(repository.updateAlert(
                        adminId, alertId, title, message, level, affectedAreas, precautions, expiresAt)));
    }

    public LiveData<Result<Void>> getDeactivateAlertResult() {
        return deactivateAlertResult;
    }

    public void deactivateAlert(@NonNull String adminId, @NonNull String alertId) {
        RainGuardDatabase.databaseExecutor.execute(() ->
                deactivateAlertResult.postValue(repository.deactivateAlert(adminId, alertId)));
    }

    public LiveData<Result<AlertPreferences>> getPreferences() {
        return preferences;
    }

    public void loadPreferences(@NonNull String userId) {
        RainGuardDatabase.databaseExecutor.execute(() ->
                preferences.postValue(repository.getPreferences(userId)));
    }

    public LiveData<Result<User>> getSavePreferencesResult() {
        return savePreferencesResult;
    }

    public void savePreferences(@NonNull String userId,
                                boolean notifyHeavyRain,
                                boolean notifyFlashFlood,
                                boolean weeklySummary,
                                @NonNull List<String> zones) {
        RainGuardDatabase.databaseExecutor.execute(() ->
                savePreferencesResult.postValue(repository.savePreferences(
                        userId, notifyHeavyRain, notifyFlashFlood, weeklySummary, zones)));
    }

    public LiveData<RiskOverview> getRiskOverview() {
        return riskOverview;
    }

    public void loadRiskOverview() {
        riskOverview.postValue(repository.getRiskOverview());
    }
}
