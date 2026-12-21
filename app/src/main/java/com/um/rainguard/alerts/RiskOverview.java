package com.um.rainguard.alerts;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RiskOverview {

    @NonNull
    public final String rainfallOutlook;
    @NonNull
    public final String outlookSummary;
    public final long updatedAt;
    @NonNull
    public final List<HotspotRisk> hotspots;

    public RiskOverview(@NonNull String rainfallOutlook,
                        @NonNull String outlookSummary,
                        long updatedAt,
                        @NonNull List<HotspotRisk> hotspots) {
        this.rainfallOutlook = rainfallOutlook;
        this.outlookSummary = outlookSummary;
        this.updatedAt = updatedAt;
        this.hotspots = Collections.unmodifiableList(new ArrayList<>(hotspots));
    }

    public static class HotspotRisk {

        @NonNull
        public final String zone;
        @NonNull
        public final String locationName;
        public final int riskScore;
        public final int rainfallIntensity;
        public final int terrainSlope;
        public final int blockageRecurrence;
        @NonNull
        public final String advice;

        public HotspotRisk(@NonNull String zone,
                           @NonNull String locationName,
                           int riskScore,
                           int rainfallIntensity,
                           int terrainSlope,
                           int blockageRecurrence,
                           @NonNull String advice) {
            this.zone = zone;
            this.locationName = locationName;
            this.riskScore = riskScore;
            this.rainfallIntensity = rainfallIntensity;
            this.terrainSlope = terrainSlope;
            this.blockageRecurrence = blockageRecurrence;
            this.advice = advice;
        }
    }
}
