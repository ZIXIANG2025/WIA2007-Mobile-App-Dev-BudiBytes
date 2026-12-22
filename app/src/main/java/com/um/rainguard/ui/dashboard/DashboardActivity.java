package com.um.rainguard.ui.dashboard;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import com.um.rainguard.R;
import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.ui.hazardmap.PublicHazards;
import com.um.rainguard.data.model.VerificationLog;
import com.um.rainguard.databinding.ItemActivityEntryBinding;
import com.um.rainguard.databinding.ItemReportTableRowBinding;
import com.um.rainguard.databinding.ScreenAdminDashboardBinding;
import com.um.rainguard.databinding.ScreenDashboardBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.utils.NavigationHelper;
import com.um.rainguard.utils.UIUtils;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import java.util.ArrayList;
import java.util.List;

public class DashboardActivity extends BaseActivity {
    private ScreenDashboardBinding studentBinding;
    private ScreenAdminDashboardBinding adminBinding;
    private String observedBriefReportId;
    private LiveData<AiTriage> briefTriage;
    private Observer<AiTriage> briefObserver;
    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> { });

    @Override
    protected int getLayoutResourceId() {
        return isAdmin() ? R.layout.screen_admin_dashboard : R.layout.screen_dashboard;
    }

    @Override
    protected String getInitialPage() {
        return "dashboard";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView == null) return;
        askForNotifications();

        if (isAdmin()) {
            adminBinding = ScreenAdminDashboardBinding.bind(rootView);
            setupAdminDashboardUI();

            observe(repository.observeReports(), reports -> {
                renderAdminSummary();
                updateAdminTable();
            });
            observe(repository.observeActivity(100), this::renderRecentActivity);

            renderAdminSummary();
            updateAdminTable();
        } else {
            studentBinding = ScreenDashboardBinding.bind(rootView);
            setupStudentDashboardUI();

            new PublicHazards(this, repository, role, userEmail).bindHome(studentBinding);
            repository.getMapHazards().observe(this, this::updateAiIncidentBrief);
        }
    }

    /** Asked once after signing in, because emergency alerts cannot be shown without it. */
    private void askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || preferences.getBoolean("asked_notifications", false)
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        preferences.edit().putBoolean("asked_notifications", true).apply();
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    // --- STUDENT DASHBOARD ---
    private void setupStudentDashboardUI() {
        if (studentBinding == null) return;

        studentBinding.dashSettingsBtn.setOnClickListener(v -> navigate("settings"));
        studentBinding.dashBellBtn.setOnClickListener(v -> navigate("notifications"));

        studentBinding.dashActionTitle.setText("Report a drain");
        studentBinding.dashActionSubtitle.setText("Takes 30 seconds");
        studentBinding.dashActionCard.setOnClickListener(v -> navigate("report"));

        studentBinding.dashViewMapLink.setOnClickListener(v -> navigate("map"));
        studentBinding.dashWeatherCard.setOnClickListener(v -> navigate("risk"));
    }

    private void updateAiIncidentBrief(List<HazardPublic> hazards) {
        if (studentBinding == null) return;
        if (hazards == null || hazards.isEmpty()) {
            clearBriefObserver();
            studentBinding.dashAiBriefText.setText("No tips yet.");
            studentBinding.dashAiBriefFootnote.setText("Automatic advice for the latest hazard");
            observedBriefReportId = null;
            return;
        }

        HazardPublic latest = hazards.get(0);
        if (latest.reportId.equals(observedBriefReportId)) return;
        clearBriefObserver();
        observedBriefReportId = latest.reportId;
        briefTriage = repository.getAiSuggestion(latest.reportId, UserRole.STUDENT);
        briefObserver = suggestion -> {
            if (studentBinding == null) return;
            boolean available = suggestion != null
                    && suggestion.status == AiStatus.SUCCESS
                    && suggestion.safetyAdviceGenerated != null
                    && !suggestion.safetyAdviceGenerated.trim().isEmpty();
            studentBinding.dashAiBriefText.setText(available
                    ? suggestion.safetyAdviceGenerated
                    : "AI tip unavailable");
            studentBinding.dashAiBriefFootnote.setText("Automatic advice for the latest hazard");
        };
        briefTriage.observe(this, briefObserver);
    }

    private void clearBriefObserver() {
        if (briefTriage != null && briefObserver != null) {
            briefTriage.removeObserver(briefObserver);
        }
        briefTriage = null;
        briefObserver = null;
    }
    // --- ADMIN DASHBOARD ---
    private void setupAdminDashboardUI() {
        if (adminBinding == null) return;

        setupSpinner(adminBinding.adminStatusSpinner, new String[]{
                "All", "Submitted", "Under Review", "Verified", "Rejected", "Duplicate", "In progress", "Resolved"
        });
        List<String> categories = new ArrayList<>();
        categories.add("All");
        for (ReportCategory category : ReportCategory.values()) categories.add(UIUtils.categoryLabel(category));
        setupSpinner(adminBinding.adminCategorySpinner, categories.toArray(new String[0]));
        setupSpinner(adminBinding.adminRiskSpinner, new String[]{"All", "High", "Medium", "Low"});

        TextWatcher textWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateAdminTable();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };

        adminBinding.adminSearchInput.addTextChangedListener(textWatcher);
        adminBinding.adminDateInput.addTextChangedListener(textWatcher);

        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateAdminTable();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        };

        adminBinding.adminStatusSpinner.setOnItemSelectedListener(listener);
        adminBinding.adminCategorySpinner.setOnItemSelectedListener(listener);
        adminBinding.adminRiskSpinner.setOnItemSelectedListener(listener);
    }

    private void setupSpinner(Spinner spinner, String[] options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void renderAdminSummary() {
        if (adminBinding == null) return;

        adminBinding.adminStatAllSubmitted.setText(String.valueOf(repository.countAll()));
        adminBinding.adminStatAwaitingReview.setText(String.valueOf(repository.countStatus("Under Review")));
        adminBinding.adminStatVerifiedActive.setText(String.valueOf(repository.countStatus("Verified")));
        adminBinding.adminStatHighRisk.setText(String.valueOf(repository.countHighRisk()));
        adminBinding.adminStatInProgress.setText(String.valueOf(repository.countStatus("In progress")));
        adminBinding.adminStatResolved.setText(String.valueOf(repository.countStatus("Resolved")));
    }

    private void updateAdminTable() {
        if (adminBinding == null) return;

        String query = adminBinding.adminSearchInput.getText().toString();
        String status = adminBinding.adminStatusSpinner.getSelectedItem().toString();
        String category = adminBinding.adminCategorySpinner.getSelectedItem().toString();
        String risk = adminBinding.adminRiskSpinner.getSelectedItem().toString();
        String day = adminBinding.adminDateInput.getText().toString().trim();

        List<Report> matches = repository.visibleReports(true, userId, query, status, category, risk, day);

        adminBinding.adminReportsSubtitle.setText(matches.size() + " reports");

        adminBinding.adminTableBody.removeAllViews();
        if (matches.isEmpty()) {
            adminBinding.adminReportsEmptyText.setVisibility(View.VISIBLE);
        } else {
            adminBinding.adminReportsEmptyText.setVisibility(View.GONE);
            for (Report item : matches) {
                addAdminTableRow(item);
            }
        }
    }

    private void addAdminTableRow(Report item) {
        ItemReportTableRowBinding rowBinding = ItemReportTableRowBinding.inflate(getLayoutInflater(), adminBinding.adminTableBody, false);

        String status = UIUtils.statusLabel(item.status);
        String risk = UIUtils.riskLabel(item.severity);

        rowBinding.rowReportId.setText(UIUtils.reportCode(item.reportId));
        rowBinding.rowReportPlace.setText(item.locationName);
        rowBinding.rowReportDate.setText(UIUtils.formatStamp(item.createdAt));

        rowBinding.rowReportCategory.setText(UIUtils.categoryLabel(item.category));
        rowBinding.rowReportRisk.setText(risk + " risk");
        rowBinding.rowReportRisk.setTextColor(UIUtils.riskColor(risk));

        rowBinding.rowReportStatus.setText(status);
        rowBinding.rowReportStatus.setTextColor(UIUtils.statusColor(status));
        rowBinding.rowReportStatus.setBackground(UIUtils.createButtonDrawable(this,
                UIUtils.statusBgColor(status), UIUtils.statusBgColor(status), 6));

        // The button is off the screen on a phone in portrait, so the whole row opens the report too.
        View.OnClickListener openDetails = v -> NavigationHelper.navigateTo(
                this, role, userEmail, "report-details", item.reportId, currentPage);
        rowBinding.getRoot().setOnClickListener(openDetails);
        rowBinding.rowBtnViewDetails.setOnClickListener(openDetails);

        adminBinding.adminTableBody.addView(rowBinding.getRoot());
    }

    private void renderRecentActivity(List<VerificationLog> logs) {
        if (adminBinding == null) return;

        adminBinding.adminRecentActivityContainer.removeAllViews();
        if (logs == null || logs.isEmpty()) return;

        for (VerificationLog entry : logs) {
            ItemActivityEntryBinding entryBinding = ItemActivityEntryBinding.inflate(getLayoutInflater(), adminBinding.adminRecentActivityContainer, false);
            entryBinding.activityText.setText(UIUtils.reportCode(entry.reportId) + " · " + entry.remarks);
            entryBinding.activityDate.setText(UIUtils.formatStamp(entry.createdAt));

            adminBinding.adminRecentActivityContainer.addView(entryBinding.getRoot());
        }
    }
}
