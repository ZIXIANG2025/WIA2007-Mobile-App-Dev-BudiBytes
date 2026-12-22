package com.um.rainguard.ui.hazardmap;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.um.rainguard.BuildConfig;
import com.um.rainguard.R;
import com.um.rainguard.data.model.CampusZones;
import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.databinding.ScreenHazardMapBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HazardMapActivity extends BaseActivity {
    private static final Severity[] RISKS = {null, Severity.HIGH, Severity.MEDIUM, Severity.LOW};
    private static final ReportStatus[] STATES = {null, ReportStatus.VERIFIED, ReportStatus.IN_PROGRESS};
    private static final int[][] PRESETS = {{0,0,0,0,0}, {0,0,1,0,0}, {0,2,0,0,0}, {0,1,0,0,0}, {0,0,0,2,0}};
    private ScreenHazardMapBinding binding;
    private List<HazardPublic> rows = Collections.emptyList();
    private PublicHazards publicUi;
    private GoogleHazardMap googleMap;
    private TextView[] pills;
    private Spinner[] filters;

    @Override protected int getLayoutResourceId() { return R.layout.screen_hazard_map; }
    @Override protected String getInitialPage() { return "map"; }

    @Override protected void initView() {
        binding = ScreenHazardMapBinding.bind(findViewById(R.id.main_root_container));
        publicUi = new PublicHazards(this, repository, role, userEmail);
        binding.mapSketchView.setListener(publicUi);

        boolean hasMapsKey = BuildConfig.MAPS_API_KEY != null && !BuildConfig.MAPS_API_KEY.trim().isEmpty();
        if (hasMapsKey) {
            binding.mapSketchView.setVisibility(View.GONE);
            googleMap = new GoogleHazardMap(binding.googleMapView, publicUi, isAdmin());
            googleMap.init(null);
        } else {
            showStreetMap();
        }

        filters = new Spinner[]{binding.mapZoneSpinner, binding.mapCategorySpinner,
                binding.mapRiskSpinner, binding.mapStatusSpinner, binding.mapRecencySpinner};
        pills = new TextView[]{binding.pillAll, binding.pillHighRisk, binding.pillStagnant,
                binding.pillClogged, binding.pillProgress};
        List<String> zones = new ArrayList<>(CampusZones.ALL);
        zones.add(0, "All");
        List<String> categories = new ArrayList<>();
        categories.add("All");
        for (ReportCategory category : ReportCategory.values()) categories.add(UIUtils.categoryLabel(category));
        setup(filters[0], zones.toArray(new String[0]));
        setup(filters[1], categories.toArray(new String[0]));
        setup(filters[2], "All", "High", "Medium", "Low");
        setup(filters[3], "All", "Verified", "In progress");
        setup(filters[4], "All", "Last 24 hours", "Last 7 days");
        for (int i = 0; i < pills.length; i++) {
            int[] preset = PRESETS[i];
            pills[i].setOnClickListener(v -> {
                for (int j = 0; j < filters.length; j++) filters[j].setSelection(preset[j]);
                render();
            });
        }
        repository.getMapHazards().observe(this, hazards -> {
            rows = hazards;
            render();
        });
    }

    /** The free street map. If no picture of it can be loaded, the drawn map takes its place. */
    private void showStreetMap() {
        binding.mapSketchView.setVisibility(View.INVISIBLE);
        binding.streetMapGroup.setVisibility(View.VISIBLE);
        binding.streetMapView.start(publicUi, () -> {
            binding.streetMapGroup.setVisibility(View.GONE);
            binding.mapSketchView.setVisibility(View.VISIBLE);
        });
        binding.btnMapZoomIn.setOnClickListener(v -> binding.streetMapView.zoom(1));
        binding.btnMapZoomOut.setOnClickListener(v -> binding.streetMapView.zoom(-1));
        binding.streetMapCredit.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/copyright")));
            } catch (ActivityNotFoundException noBrowser) {
                showToast("openstreetmap.org/copyright");
            }
        });
    }

    private void setup(Spinner spinner, String... options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { render(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    private void render() {
        int[] selected = new int[filters.length];
        for (int i = 0; i < selected.length; i++) {
            selected[i] = filters[i].getSelectedItemPosition();
            if (selected[i] < 0) return;
        }
        for (int i = 0; i < pills.length; i++) {
            boolean active = java.util.Arrays.equals(selected, PRESETS[i]);
            pills[i].setBackgroundResource(active ? R.drawable.primary_button_background : R.drawable.card_background);
            pills[i].setTextColor(active ? 0xffffffff : 0xff0f172a);
        }
        List<HazardPublic> result = CampusMap.filter(rows,
                selected[0] == 0 ? null : CampusZones.ALL.get(selected[0] - 1),
                selected[1] == 0 ? null : ReportCategory.values()[selected[1] - 1],
                RISKS[selected[2]], STATES[selected[3]],
                CampusMap.Window.values()[selected[4]], System.currentTimeMillis());
        binding.mapSketchView.setMapReports(result);
        binding.streetMapView.setMapReports(result);
        if (googleMap != null) googleMap.setReports(result);
        binding.mapEmptyText.setVisibility(result.isEmpty() ? View.VISIBLE : View.GONE);
        binding.mapResultsContainer.removeAllViews();
        for (HazardPublic hazard : result) publicUi.addCard(binding.mapResultsContainer, hazard, false);
    }

    @Override protected void onStart() {
        super.onStart();
        if (googleMap != null) googleMap.onStart();
    }

    @Override protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        if (filters != null) render();
        if (googleMap != null) googleMap.onResume();
    }

    @Override protected void onPause() {
        if (googleMap != null) googleMap.onPause();
        super.onPause();
    }

    @Override protected void onStop() {
        if (googleMap != null) googleMap.onStop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        if (googleMap != null) googleMap.onDestroy();
        if (binding != null) binding.streetMapView.stop();
        super.onDestroy();
    }

    @Override public void onLowMemory() {
        super.onLowMemory();
        if (googleMap != null) googleMap.onLowMemory();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (googleMap != null) googleMap.onSaveInstanceState(outState);
    }
}
