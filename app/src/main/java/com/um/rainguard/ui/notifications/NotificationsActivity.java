package com.um.rainguard.ui.notifications;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.um.rainguard.R;
import com.um.rainguard.alerts.AlertsRepository;
import com.um.rainguard.alerts.AlertsViewModel;
import com.um.rainguard.data.model.Alert;
import com.um.rainguard.data.model.AlertLevel;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.databinding.DialogCreateAlertBinding;
import com.um.rainguard.databinding.ItemAlertCardBinding;
import com.um.rainguard.databinding.ItemNotificationCardBinding;
import com.um.rainguard.databinding.ScreenNotificationsBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.utils.NavigationHelper;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class NotificationsActivity extends BaseActivity {

    private static final long HOUR_MILLIS = 3_600_000L;

    private ScreenNotificationsBinding binding;
    private AlertsViewModel alertsViewModel;
    private LiveData<List<Alert>> activeAlertsSource;
    private final Observer<List<Alert>> activeAlertsObserver = this::renderAlerts;
    private List<Alert> recentAlerts;
    private boolean refreshWhileVisible;
    private final Runnable refreshExpiry = () -> {
        if (activeAlertsSource != null && activeAlertsSource.getValue() != null) {
            renderAlerts(activeAlertsSource.getValue());
        }
        renderHistory(); // an alert that just expired moves to the past list
    };

    private AlertDialog activeDialog;
    private boolean pendingDetailsRequest;
    private boolean pendingCreateRequest;
    private boolean pendingUpdateRequest;
    private boolean pendingDeactivateRequest;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            });

    @Override
    protected int getLayoutResourceId() {
        return R.layout.screen_notifications;
    }

    @Override
    protected String getInitialPage() {
        return "notifications";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView == null) return;

        binding = ScreenNotificationsBinding.bind(rootView);
        alertsViewModel = new ViewModelProvider(this).get(AlertsViewModel.class);

        requestNotificationPermissionIfNeeded();

        binding.btnNotifPreferences.setOnClickListener(v -> showPreferencesBottomSheet());
        if (isAdmin()) {
            binding.btnCreateAlert.setVisibility(View.VISIBLE);
            binding.btnCreateAlert.setOnClickListener(v -> showCreateAlertDialog());
        } else {
            binding.btnCreateAlert.setVisibility(View.GONE);
        }

        observe(alertsViewModel.getAlertDetails(), this::onAlertDetailsLoaded);
        observe(alertsViewModel.getCreateAlertResult(), this::onAlertCreated);
        observe(alertsViewModel.getUpdateAlertResult(), this::onAlertUpdated);
        observe(alertsViewModel.getDeactivateAlertResult(), this::onAlertDeactivated);
        observe(alertsViewModel.observeRecentAlerts(), alerts -> {
            recentAlerts = alerts;
            renderHistory();
        });

        observe(repository.observeUser(userId), this::bindAlertsForUser);
        bindAlertsForUser(currentUser);

        observe(repository.observeReports(), this::renderNotifications);
        renderNotifications(repository.getReports());
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void bindAlertsForUser(User user) {
        if (activeAlertsSource != null) {
            activeAlertsSource.removeObserver(activeAlertsObserver);
        }
        activeAlertsSource = alertsViewModel.getActiveAlertsForUser(user);
        activeAlertsSource.observe(this, activeAlertsObserver);
        renderHistory();
    }

    // Start and stop, not resume and pause: a dialog from Android, such as the notification
    // permission question, pauses this screen while its alerts can still be seen behind it.
    @Override
    protected void onStart() {
        super.onStart();
        refreshWhileVisible = true;
        // A deadline may have passed while the screen was stopped or the device asleep.
        refreshExpiry.run();
    }

    @Override
    protected void onStop() {
        refreshWhileVisible = false;
        if (binding != null) binding.notifAlertsContainer.removeCallbacks(refreshExpiry);
        super.onStop();
    }

    private void renderAlerts(List<Alert> alerts) {
        if (binding == null) return;

        binding.notifAlertsContainer.removeCallbacks(refreshExpiry);
        binding.notifAlertsContainer.removeAllViews();
        if (alerts == null || alerts.isEmpty()) {
            binding.notifAlertsEmptyText.setVisibility(View.VISIBLE);
            return;
        }
        long now = System.currentTimeMillis();
        long nextExpiry = Long.MAX_VALUE;
        for (Alert alert : alerts) {
            if (alert.expiresAt != null) {
                if (alert.expiresAt <= now) continue;
                nextExpiry = Math.min(nextExpiry, alert.expiresAt);
            }
            binding.notifAlertsContainer.addView(alertCard(alert, binding.notifAlertsContainer, now));
        }
        binding.notifAlertsEmptyText.setVisibility(
                binding.notifAlertsContainer.getChildCount() == 0 ? View.VISIBLE : View.GONE);
        // Room emits on data changes, but time passing does not change the database.
        if (refreshWhileVisible && nextExpiry != Long.MAX_VALUE) {
            binding.notifAlertsContainer.postDelayed(refreshExpiry,
                    Math.max(0L, nextExpiry - System.currentTimeMillis()));
        }
    }

    private View alertCard(Alert alert, ViewGroup container, long now) {
        ItemAlertCardBinding cardBinding = ItemAlertCardBinding.inflate(
                getLayoutInflater(), container, false);

        int levelColor = UIUtils.alertLevelColor(alert.level);
        int levelBgColor = UIUtils.alertLevelBgColor(alert.level);

        cardBinding.alertLevelStrip.setBackgroundColor(levelColor);
        cardBinding.alertLevelBadge.setText(UIUtils.alertLevelLabel(alert.level).toUpperCase());
        cardBinding.alertLevelBadge.setTextColor(levelColor);

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(levelBgColor);
        badgeBg.setCornerRadius(UIUtils.dp(this, 10));
        cardBinding.alertLevelBadge.setBackground(badgeBg);

        cardBinding.alertTime.setText(AlertsRepository.stateLabel(alert, now) + " · "
                + UIUtils.relativeTime(alert.updatedAt != null ? alert.updatedAt : alert.createdAt));
        cardBinding.alertTitle.setText(alert.title);
        cardBinding.alertMessage.setText(alert.message);

        List<String> areas = alert.areas();
        cardBinding.alertAreas.setText(areas.isEmpty()
                ? "Whole campus"
                : "Zones: " + String.join(", ", areas));

        View.OnClickListener openDetails = v -> {
            pendingDetailsRequest = true;
            alertsViewModel.loadAlertDetails(alert.alertId);
        };
        cardBinding.btnAlertDetails.setOnClickListener(openDetails);
        cardBinding.getRoot().setOnClickListener(openDetails);
        return cardBinding.getRoot();
    }

    /** FR3.3: alerts of the last 7 days that have expired or were ended. */
    private void renderHistory() {
        if (binding == null || alertsViewModel == null) return;
        long now = System.currentTimeMillis();
        List<Alert> past = alertsViewModel.filterPastAlertsForUser(recentAlerts, currentUser);
        binding.notifHistoryContainer.removeAllViews();
        for (Alert alert : past) {
            View card = alertCard(alert, binding.notifHistoryContainer, now);
            card.setAlpha(0.65f);
            binding.notifHistoryContainer.addView(card);
        }
        binding.notifHistoryEmptyText.setVisibility(past.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void onAlertDetailsLoaded(Result<Alert> result) {
        if (!pendingDetailsRequest || result == null) return;
        pendingDetailsRequest = false;

        if (!result.isSuccess() || result.getData() == null) {
            String message = result.getErrorMessage();
            showToast(message != null ? message : "Alert not found.");
            return;
        }
        showAlertDetailsDialog(result.getData());
    }

    private void showAlertDetailsDialog(Alert alert) {
        dismissActiveDialog();

        StringBuilder body = new StringBuilder();
        long now = System.currentTimeMillis();
        String state = AlertsRepository.stateLabel(alert, now);
        body.append("Status: ").append(state).append("\n");
        body.append("Level: ").append(UIUtils.alertLevelLabel(alert.level)).append("\n");

        List<String> areas = alert.areas();
        body.append("Affected areas: ")
                .append(areas.isEmpty() ? "Whole campus" : String.join(", ", areas))
                .append("\n");
        body.append("Published: ").append(UIUtils.formatStamp(alert.createdAt)).append("\n");
        if (alert.updatedAt != null) {
            body.append("Updated: ").append(UIUtils.formatStamp(alert.updatedAt)).append("\n");
        }
        if (alert.expiresAt != null) {
            body.append("Expires: ").append(UIUtils.formatStamp(alert.expiresAt)).append("\n");
        }
        body.append("\n").append(alert.message);

        List<String> precautions = alert.precautionList();
        if (!precautions.isEmpty()) {
            body.append("\n\nSafety precautions:");
            for (String precaution : precautions) {
                body.append("\n• ").append(precaution);
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(alert.title)
                .setMessage(body.toString())
                .setPositiveButton("Close", null);

        if (isAdmin() && ("Active".equals(state) || "Updated".equals(state))) {
            builder.setNeutralButton("Edit", (d, which) -> showAlertForm(alert));
            builder.setNegativeButton("Deactivate", (d, which) -> {
                pendingDeactivateRequest = true;
                alertsViewModel.deactivateAlert(userId, alert.alertId);
            });
        }

        activeDialog = builder.create();
        activeDialog.show();
    }

    private void showCreateAlertDialog() {
        showAlertForm(null);
    }

    /** The same form publishes a new alert (existing is null) or edits a published one. */
    private void showAlertForm(Alert existing) {
        dismissActiveDialog();

        DialogCreateAlertBinding dialogBinding = DialogCreateAlertBinding.inflate(getLayoutInflater());

        AlertLevel[] levels = AlertLevel.values();
        List<String> levelLabels = new ArrayList<>();
        for (AlertLevel level : levels) {
            levelLabels.add(UIUtils.alertLevelLabel(level));
        }
        ArrayAdapter<String> levelAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, levelLabels);
        levelAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dialogBinding.createAlertLevel.setAdapter(levelAdapter);
        dialogBinding.createAlertLevel.setSelection(1);

        // The first choice keeps the current end time when editing.
        String keepOrNone = existing == null ? "No expiry" : existing.expiresAt == null
                ? "Keep: no expiry" : "Keep: " + UIUtils.formatStamp(existing.expiresAt);
        List<String> expiryLabels = Arrays.asList(
                keepOrNone, "3 hours", "6 hours", "12 hours", "24 hours");
        long[] expiryDurations = new long[]{0L, 3 * HOUR_MILLIS, 6 * HOUR_MILLIS, 12 * HOUR_MILLIS, 24 * HOUR_MILLIS};
        ArrayAdapter<String> expiryAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, expiryLabels);
        expiryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dialogBinding.createAlertExpiry.setAdapter(expiryAdapter);
        dialogBinding.createAlertExpiry.setSelection(2);

        List<String> selectedZones = new ArrayList<>();
        if (existing != null) {
            dialogBinding.createAlertTitle.setText(existing.title);
            dialogBinding.createAlertMessage.setText(existing.message);
            dialogBinding.createAlertPrecautions.setText(existing.precautions);
            dialogBinding.createAlertLevel.setSelection(existing.level.ordinal());
            dialogBinding.createAlertExpiry.setSelection(0);
            selectedZones.addAll(existing.areas());
        }
        bindZonePills(dialogBinding.createAlertZonesContainer, selectedZones);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Publish campus alert" : "Edit campus alert")
                .setView(dialogBinding.getRoot())
                .setNegativeButton("Cancel", null)
                .setPositiveButton(existing == null ? "Publish" : "Save changes", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = dialogBinding.createAlertTitle.getText().toString().trim();
            String message = dialogBinding.createAlertMessage.getText().toString().trim();
            if (title.isEmpty() || message.isEmpty()) {
                showToast("Title and message are required.");
                return;
            }

            int levelIndex = dialogBinding.createAlertLevel.getSelectedItemPosition();
            AlertLevel level = (levelIndex >= 0 && levelIndex < levels.length)
                    ? levels[levelIndex]
                    : AlertLevel.ADVISORY;

            int expiryIndex = dialogBinding.createAlertExpiry.getSelectedItemPosition();
            long duration = (expiryIndex >= 0 && expiryIndex < expiryDurations.length)
                    ? expiryDurations[expiryIndex]
                    : 0L;
            Long expiresAt = duration > 0L ? Long.valueOf(System.currentTimeMillis() + duration)
                    : existing == null ? null : existing.expiresAt;

            String precautionsText = dialogBinding.createAlertPrecautions.getText().toString();
            List<String> precautions = Arrays.asList(precautionsText.split("\\r?\\n"));

            if (existing == null) {
                pendingCreateRequest = true;
                alertsViewModel.createAlert(
                        userId, title, message, level, new ArrayList<>(selectedZones), precautions, expiresAt);
            } else {
                pendingUpdateRequest = true;
                alertsViewModel.updateAlert(userId, existing.alertId, title, message, level,
                        new ArrayList<>(selectedZones), precautions, expiresAt);
            }
            dialog.dismiss();
        }));

        activeDialog = dialog;
        activeDialog.show();
    }

    private void onAlertCreated(Result<String> result) {
        if (!pendingCreateRequest || result == null) return;
        pendingCreateRequest = false;

        if (result.isSuccess()) {
            showToast("Campus alert published.");
        } else {
            String error = result.getErrorMessage();
            showToast(error != null ? error : "Unable to publish alert.");
        }
    }

    private void onAlertUpdated(Result<String> result) {
        if (!pendingUpdateRequest || result == null) return;
        pendingUpdateRequest = false;
        String error = result.getErrorMessage();
        showToast(result.isSuccess() ? "Alert updated."
                : error != null ? error : "Unable to update alert.");
    }

    private void onAlertDeactivated(Result<Void> result) {
        if (!pendingDeactivateRequest || result == null) return;
        pendingDeactivateRequest = false;

        if (result.isSuccess()) {
            showToast("Alert deactivated.");
        } else {
            String error = result.getErrorMessage();
            showToast(error != null ? error : "Unable to deactivate alert.");
        }
    }

    private void renderNotifications(List<Report> reports) {
        if (binding == null) return;

        binding.notifReportsContainer.removeAllViews();

        for (Report item : reports) {
            if (!isAdmin() && !item.reporterId.equals(userId)) continue;

            String code = UIUtils.reportCode(item.reportId);
            ItemNotificationCardBinding cardBinding = ItemNotificationCardBinding.inflate(
                    getLayoutInflater(), binding.notifReportsContainer, false);
            cardBinding.notifItemTitle.setText(code + " · " + UIUtils.statusLabel(item.status));
            cardBinding.notifItemMessage.setText(
                    UIUtils.categoryLabel(item.category) + " at " + item.locationName + ".");

            cardBinding.notifBtnViewDetails.setOnClickListener(v -> NavigationHelper.navigateTo(
                    this, role, userEmail, "report-details", item.reportId, currentPage));
            cardBinding.getRoot().setOnClickListener(v -> NavigationHelper.navigateTo(
                    this, role, userEmail, "report-details", item.reportId, currentPage));

            binding.notifReportsContainer.addView(cardBinding.getRoot());
        }
    }

    private void dismissActiveDialog() {
        if (activeDialog != null && activeDialog.isShowing()) {
            activeDialog.dismiss();
        }
        activeDialog = null;
    }

    @Override
    protected void onDestroy() {
        dismissActiveDialog();
        if (activeAlertsSource != null) {
            activeAlertsSource.removeObserver(activeAlertsObserver);
            activeAlertsSource = null;
        }
        super.onDestroy();
    }
}
