package com.um.rainguard.ui.hazardmap;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.ReportCategory;
import com.um.rainguard.data.model.ReportStatus;
import com.um.rainguard.data.model.Severity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Coordinates on the offline campus illustration, in percent, never GPS measurements. */
public final class CampusMap {
    private CampusMap() {}

    public static final double UM_CENTER_LAT = 3.1225;
    public static final double UM_CENTER_LNG = 101.6540;
    public static final double BOUNDS_NORTH = 3.1320;
    public static final double BOUNDS_SOUTH = 3.1160;
    public static final double BOUNDS_WEST = 101.6470;
    public static final double BOUNDS_EAST = 101.6620;

    public static final class Site {
        public final String name, zone, label;
        public final float x, y;
        public final double lat, lng;

        Site(String name, String zone, String label, float x, float y) {
            this(name, zone, label, x, y,
                    BOUNDS_NORTH - (y / 100.0) * (BOUNDS_NORTH - BOUNDS_SOUTH),
                    BOUNDS_WEST + (x / 100.0) * (BOUNDS_EAST - BOUNDS_WEST));
        }

        Site(String name, String zone, String label, float x, float y, double lat, double lng) {
            this.name = name;
            this.zone = zone;
            this.label = label;
            this.x = x;
            this.y = y;
            this.lat = lat;
            this.lng = lng;
        }
    }

    public static final List<Site> SITES = Collections.unmodifiableList(Arrays.asList(
            new Site("Faculty of Engineering, Block A", "Faculty buildings", "Engineering", 77, 60, 3.1187, 101.6556),
            new Site("KK8 walkway to bus stop", "KK8", "KK8", 18, 26, 3.1285, 101.6497),
            new Site("Main Library back entrance", "Central campus", "Library", 46, 46, 3.1197, 101.6538),
            new Site("Rimba Ilmu car park", "Central campus", "Rimba Ilmu", 72, 16, 3.1306, 101.6576),
            new Site("Dewan Tunku Canselor side drain", "Central campus", "DTC", 24, 68, 3.1214, 101.6548)));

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

    public static Site nearest(double lat, double lng) {
        Site best = SITES.get(0);
        double distance = Double.POSITIVE_INFINITY;
        for (Site site : SITES) {
            double d = Math.hypot(site.lat - lat, site.lng - lng);
            if (d < distance) {
                best = site;
                distance = d;
            }
        }
        return best;
    }

    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double earthRadiusMeters = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2.0) * Math.sin(dLng / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return earthRadiusMeters * c;
    }

    public static String zoneFor(double lat, double lng) {
        Site site = nearest(lat, lng);
        return distanceMeters(lat, lng, site.lat, site.lng) <= 300.0 ? site.zone : "Central campus";
    }

    public static String fallbackLabel(double lat, double lng) {
        Site site = nearest(lat, lng);
        if (distanceMeters(lat, lng, site.lat, site.lng) <= 150.0) {
            return "Near " + site.label;
        }
        return String.format(Locale.US, "Pinned spot (%.5f, %.5f)", lat, lng);
    }

    public static float[] percent(double lat, double lng) {
        double rawX = (lng - BOUNDS_WEST) * 100.0 / (BOUNDS_EAST - BOUNDS_WEST);
        double rawY = (BOUNDS_NORTH - lat) * 100.0 / (BOUNDS_NORTH - BOUNDS_SOUTH);
        float x = (float) Math.max(0.0, Math.min(100.0, rawX));
        float y = (float) Math.max(0.0, Math.min(100.0, rawY));
        return new float[]{x, y};
    }

    public static double[] latLng(HazardPublic h) {
        if (h == null) return null;
        if (Double.isFinite(h.latitude) && Double.isFinite(h.longitude)
                && (h.latitude != 0.0 || h.longitude != 0.0)) {
            return new double[]{h.latitude, h.longitude};
        }
        for (Site site : SITES) {
            if (site.name.equalsIgnoreCase(h.locationName)) {
                return new double[]{site.lat, site.lng};
            }
        }
        if (valid(h.pinX, h.pinY)) {
            double lat = BOUNDS_NORTH - (h.pinY / 100.0) * (BOUNDS_NORTH - BOUNDS_SOUTH);
            double lng = BOUNDS_WEST + (h.pinX / 100.0) * (BOUNDS_EAST - BOUNDS_WEST);
            return new double[]{lat, lng};
        }
        return null;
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
