package com.um.rainguard.ui.riskoverview;

import android.view.View;

import androidx.lifecycle.ViewModelProvider;

import com.um.rainguard.R;
import com.um.rainguard.alerts.AlertsViewModel;
import com.um.rainguard.alerts.RiskOverview;
import com.um.rainguard.data.model.Report;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.ui.hazardmap.PublicHazards;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.databinding.ItemHotspotRiskCardBinding;
import com.um.rainguard.databinding.ItemRiskReportCardBinding;
import com.um.rainguard.databinding.ScreenRiskOverviewBinding;
import com.um.rainguard.ui.base.BaseActivity;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class RiskOverviewActivity extends BaseActivity {

    private ScreenRiskOverviewBinding binding;
    private AlertsViewModel alertsViewModel;
    private PublicHazards publicUi;

    @Override
    protected int getLayoutResourceId() {
        return R.layout.screen_risk_overview;
    }

    @Override
    protected String getInitialPage() {
        return "risk";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView == null) return;

        binding = ScreenRiskOverviewBinding.bind(rootView);
        alertsViewModel = new ViewModelProvider(this).get(AlertsViewModel.class);

        observe(alertsViewModel.getRiskOverview(), this::renderRiskOverview);
        alertsViewModel.loadRiskOverview();

        publicUi = new PublicHazards(this, repository, role, userEmail);
        repository.getMapHazards().observe(this, this::renderRisks);
    }

    private void renderRiskOverview(RiskOverview overview) {
        if (binding == null || overview == null) return;

        binding.riskOutlookTitle.setText(overview.rainfallOutlook);
        binding.riskOutlookSummary.setText(overview.outlookSummary);
        binding.riskHotspotsContainer.removeAllViews();

        for (RiskOverview.HotspotRisk hotspot : overview.hotspots) {
            ItemHotspotRiskCardBinding cardBinding = ItemHotspotRiskCardBinding.inflate(
                    getLayoutInflater(), binding.riskHotspotsContainer, false);

            cardBinding.hotspotPlace.setText(hotspot.locationName);
            cardBinding.hotspotScore.setText("Risk score " + hotspot.riskScore + "/100 · " + hotspot.zone);

            cardBinding.hotspotRainPct.setText(hotspot.rainfallIntensity + "%");
            cardBinding.hotspotRainBar.setProgress(hotspot.rainfallIntensity);

            cardBinding.hotspotSlopePct.setText(hotspot.terrainSlope + "%");
            cardBinding.hotspotSlopeBar.setProgress(hotspot.terrainSlope);

            cardBinding.hotspotRecurrencePct.setText(hotspot.blockageRecurrence + "%");
            cardBinding.hotspotRecurrenceBar.setProgress(hotspot.blockageRecurrence);

            cardBinding.hotspotAdvice.setText(hotspot.advice);
            binding.riskHotspotsContainer.addView(cardBinding.getRoot());
        }
    }

    private void renderRisks(List<Report> reports) {
        if (binding == null) return;

    private void renderRisks(List<HazardPublic> reports) {
        binding.riskActiveReportsContainer.removeAllViews();

        List<HazardPublic> active = new ArrayList<>(reports);
        active.sort(Comparator.comparingInt(item -> riskRank(item.severity)));
        Collections.reverse(active);

        int rank = 1;
        for (HazardPublic item : active) {
            addActiveRiskCard(item, rank++);
        }
    }

    private int riskRank(Severity severity) {
        if (severity == Severity.HIGH) return 3;
        if (severity == Severity.MEDIUM) return 2;
        return 1;
    }

    private void addActiveRiskCard(HazardPublic item, int rank) {
        ItemRiskReportCardBinding cardBinding = ItemRiskReportCardBinding.inflate(getLayoutInflater(), binding.riskActiveReportsContainer, false);
        String risk = UIUtils.riskLabel(item.severity);

        cardBinding.riskRankNum.setText(String.valueOf(rank));
        cardBinding.riskItemPlace.setText(item.locationName);
        cardBinding.riskItemSubtitle.setText(
                UIUtils.categoryLabel(item.category) + " · " + UIUtils.formatStamp(item.createdAt));

        cardBinding.riskItemTag.setText(risk + " risk");
        cardBinding.riskItemTag.setTextColor(UIUtils.riskColor(risk));

        cardBinding.riskBtnViewDetails.setOnClickListener(v -> publicUi.details(item.reportId));
        cardBinding.getRoot().setOnClickListener(v -> publicUi.details(item.reportId));

        binding.riskActiveReportsContainer.addView(cardBinding.getRoot());
    }
}
