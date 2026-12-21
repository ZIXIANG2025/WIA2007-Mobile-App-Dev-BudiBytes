package com.um.rainguard.ui.hazardmap;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Coordinates on the offline campus illustration, in percent, never GPS measurements. */
public final class CampusMap {
    private CampusMap() {}

    public static final class Site {
        public final String name, zone, label;
        public final float x, y;

        Site(String name, String zone, String label, float x, float y) {
            this.name = name;
            this.zone = zone;
            this.label = label;
            this.x = x;
            this.y = y;
        }
    }

    public static final List<Site> SITES = Collections.unmodifiableList(Arrays.asList(
            new Site("Faculty of Engineering, Block A", "Faculty buildings", "Engineering", 77, 60),
            new Site("KK8 walkway to bus stop", "KK8", "KK8", 18, 26),
            new Site("Main Library back entrance", "Central campus", "Library", 46, 46),
            new Site("Rimba Ilmu car park", "Central campus", "Rimba Ilmu", 72, 16),
            new Site("Dewan Tunku Canselor side drain", "Central campus", "DTC", 24, 68)));

    public static Site nearest(float x, float y) {
        Site best = SITES.get(0);
        double distance = Double.POSITIVE_INFINITY;
        for (Site site : SITES) {
            double d = Math.hypot(site.x - x, site.y - y);
            if (d < distance) {
                best = site;
                distance = d;
            }
        }
        return best;
    }

    public static boolean valid(Float x, Float y) {
        return x != null && y != null && x >= 0 && x <= 100 && y >= 0 && y <= 100;
    }

    /** Older demo records only contain a place name. Never invent a pin for an unknown site. */
    public static Site position(HazardPublic h) {
        if (valid(h.pinX, h.pinY)) {
            return new Site(h.locationName, h.zone, "", h.pinX, h.pinY);
        }
        for (Site site : SITES) if (site.name.equalsIgnoreCase(h.locationName)) return site;
        return null;
    }

    public enum Window {
        ALL(0), DAY(1), WEEK(7);

        final long durationMs;

        Window(int days) {
            durationMs = java.util.concurrent.TimeUnit.DAYS.toMillis(days);
        }
    }

    public static List<HazardPublic> filter(List<HazardPublic> rows, String zone,
            ReportCategory category, Severity severity, ReportStatus status) {
        return filter(rows, zone, category, severity, status, Window.ALL, 0);
    }

    public static List<HazardPublic> filter(List<HazardPublic> rows, String zone,
            ReportCategory category, Severity severity, ReportStatus status,
            Window window, long now) {
        List<HazardPublic> result = new ArrayList<>();
        for (HazardPublic h : rows) {
            if (h.status != ReportStatus.VERIFIED && h.status != ReportStatus.IN_PROGRESS) continue;
            if (zone != null && !zone.equals(h.zone)) continue;
            if (category != null && category != h.category) continue;
            if (severity != null && severity != h.severity) continue;
            if (status != null && status != h.status) continue;
            if (window != Window.ALL
                    && (h.createdAt < now - window.durationMs || h.createdAt > now)) continue;
            result.add(h);
        }
        return result;
    }
}
