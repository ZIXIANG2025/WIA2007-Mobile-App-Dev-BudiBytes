package com.um.rainguard.ui.report;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;

import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import com.um.rainguard.R;
import com.um.rainguard.data.model.AiStatus;
import com.um.rainguard.data.model.AiTriage;
import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.databinding.ScreenReportSubmissionBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.ui.hazardmap.CampusMap;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.NavigationHelper;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.List;

public class ReportSubmissionActivity extends BaseActivity {
    private ScreenReportSubmissionBinding binding;
    private Uri selectedPhoto;
    private boolean submissionConfirmationShown;
    private List<HazardPublic> active = new ArrayList<>();
    private HazardPublic similar;

    @Override
    protected int getLayoutResourceId() {
        return R.layout.screen_report_submission;
    }

    @Override
    protected String getInitialPage() {
        return "report";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView == null) return;

        binding = ScreenReportSubmissionBinding.bind(rootView);
        setupReportFormUI();
    }

    private void setupReportFormUI() {
        if (binding == null) return;

        List<String> places = new ArrayList<>();
        for (CampusMap.Site site : CampusMap.SITES) places.add(site.name);
        String selected = getIntent().getStringExtra("place");
        if (selected != null && !places.contains(selected)) places.add(selected);
        setupSpinner(binding.placeSpinner, places.toArray(new String[0]));
        if (selected != null) binding.placeSpinner.setSelection(places.indexOf(selected));

        List<String> categories = new ArrayList<>();
        for (ReportCategory c : ReportCategory.values()) categories.add(UIUtils.categoryLabel(c));
        setupSpinner(binding.categorySpinner, categories.toArray(new String[0]));
        setupSpinner(binding.riskSpinner, new String[]{"Medium", "Low", "High"});

        binding.activeReportBox.setVisibility(View.GONE);
        AdapterView.OnItemSelectedListener listener = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { matchReport(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        };
        binding.placeSpinner.setOnItemSelectedListener(listener);
        binding.categorySpinner.setOnItemSelectedListener(listener);
        repository.getMapHazards().observe(this, rows -> {
            active = rows;
            matchReport();
        });
        binding.btnContinueNew.setOnClickListener(v -> {
            binding.activeReportBox.setVisibility(View.GONE);
            binding.descriptionInput.requestFocus();
        });
        binding.btnConfirmExisting.setOnClickListener(v -> {
            if (similar == null) return;
            repository.addStillThere(similar.reportId);
            showToast("Existing report confirmed.");
            NavigationHelper.navigateTo(this, role, userEmail, "map", null, "report");
            finish();
        });

        binding.btnChoosePhoto.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, Constants.REQUEST_REPORT_PHOTO);
        });

        binding.btnSubmitReport.setOnClickListener(v -> {
            String details = binding.descriptionInput.getText().toString().trim();
            if (details.length() < 10) {
                binding.descriptionInput.setError("Describe the issue using at least 10 characters.");
                return;
            }
            createReport(
                    binding.placeSpinner.getSelectedItem().toString(),
                    binding.categorySpinner.getSelectedItem().toString(),
                    binding.riskSpinner.getSelectedItem().toString(),
                    details
            );
        });
    }

    private void matchReport() {
        Object place = binding.placeSpinner.getSelectedItem();
        ReportCategory category = UIUtils.categoryFromLabel(String.valueOf(binding.categorySpinner.getSelectedItem()));
        similar = null;
        for (HazardPublic h : active) {
            if (h.locationName.equals(place) && h.category == category) {
                similar = h;
                break;
            }
        }
        binding.activeReportBox.setVisibility(similar == null ? View.GONE : View.VISIBLE);
        if (similar == null) return;
        binding.activeReportTitle.setText("Similar active report: " + UIUtils.reportCode(similar.reportId));
        binding.activeReportSubtitle.setText(similar.locationName + " / " + UIUtils.categoryLabel(similar.category)
                + " / " + UIUtils.statusLabel(similar.status));
    }

    private void setupSpinner(Spinner spinner, String[] options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void createReport(String place, String categoryLabel, String riskLabel, String details) {
        if (isAdmin()) {
            showToast("Campus users only.");
            return;
        }

        ReportCategory category = UIUtils.categoryFromLabel(categoryLabel);
        Severity severity = UIUtils.severityFromLabel(riskLabel);
        String zone = UIUtils.zoneForPlace(place);
        String photoUri = selectedPhoto == null ? null : selectedPhoto.toString();

        Float x = null, y = null;
        double lat = 0, lon = 0;
        for (CampusMap.Site site : CampusMap.SITES) {
            if (site.name.equals(place)) {
                x = site.x;
                y = site.y;
                zone = site.zone;
                break;
            }
        }
        Intent launch = getIntent();
        if (place.equals(launch.getStringExtra("place"))) {
            String suppliedZone = launch.getStringExtra("zone");
            if (suppliedZone != null && !suppliedZone.isEmpty()) zone = suppliedZone;
            if (launch.hasExtra("pinX") && launch.hasExtra("pinY")) {
                x = launch.getFloatExtra("pinX", 0);
                y = launch.getFloatExtra("pinY", 0);
            }
            lat = launch.getDoubleExtra("latitude", 0);
            lon = launch.getDoubleExtra("longitude", 0);
        }
        String reportId = repository.createReport(userId, place, zone, category, severity, details, photoUri,
                x, y, lat, lon);

        selectedPhoto = null;
        binding.btnSubmitReport.setEnabled(false);
        showToast("Report submitted. Preparing safety advice.");
        observe(repository.getAiSuggestion(reportId, UserRole.STUDENT), this::showSubmissionConfirmation);
    }

    private void showSubmissionConfirmation(AiTriage suggestion) {
        if (submissionConfirmationShown || suggestion == null) return;
        submissionConfirmationShown = true;

        String advice = suggestion.status == AiStatus.SUCCESS
                && suggestion.safetyAdviceGenerated != null
                && !suggestion.safetyAdviceGenerated.trim().isEmpty()
                ? suggestion.safetyAdviceGenerated
                : "AI unavailable, manual review";
        new AlertDialog.Builder(this)
                .setTitle("Report submitted")
                .setMessage("Your report has been sent for administrator review.\n"
                        + "Reference: " + UIUtils.reportCode(suggestion.reportId)
                        + "\n\nSafety advice\n" + advice)
                .setPositiveButton("Continue", (dialog, which) -> {
                    NavigationHelper.navigateTo(this, role, userEmail, "reports", null, "report");
                    finish();
                })
                .setCancelable(false)
                .show();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
        }

        if (requestCode == Constants.REQUEST_REPORT_PHOTO) {
            selectedPhoto = uri;
            if (binding != null) {
                binding.btnChoosePhoto.setText("Photo selected · " + uri.getLastPathSegment());
            }
        }
    }
}
