package com.um.rainguard.ui.hazardmap;

import com.um.rainguard.data.model.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CampusMapTest {
    private HazardPublic hazard(ReportStatus state) {
        HazardPublic h = new HazardPublic();
        h.status = state;
        h.locationName = "KK8 walkway to bus stop";
        h.zone = "KK8";
        h.category = ReportCategory.STAGNANT_WATER;
        h.severity = Severity.HIGH;
        return h;
    }

    @Test public void visibilityIsAnAllowList() {
        for (ReportStatus state : ReportStatus.values()) {
            List<HazardPublic> rows = Collections.singletonList(hazard(state));
            assertEquals(state == ReportStatus.VERIFIED || state == ReportStatus.IN_PROGRESS,
                    !CampusMap.filter(rows, null, null, null, null).isEmpty());
        }
    }

    @Test public void filtersIntersectAndClear() {
        HazardPublic first = hazard(ReportStatus.VERIFIED);
        List<HazardPublic> rows = Arrays.asList(first, hazard(ReportStatus.IN_PROGRESS));
        assertEquals(Collections.singletonList(first), CampusMap.filter(rows, "KK8",
                ReportCategory.STAGNANT_WATER, Severity.HIGH, ReportStatus.VERIFIED));
        assertTrue(CampusMap.filter(rows, "KK1", null, null, null).isEmpty());
        assertTrue(CampusMap.filter(rows, null, ReportCategory.OTHER, null, null).isEmpty());
        assertTrue(CampusMap.filter(rows, null, null, Severity.LOW, null).isEmpty());
        assertEquals(rows, CampusMap.filter(rows, null, null, null, null));
    }

    @Test public void recencyIncludesExactBoundariesAndIntersectsWithStatus() {
        long day = 86_400_000L;
        long now = 10 * day;
        HazardPublic recent = hazard(ReportStatus.VERIFIED);
        HazardPublic older = hazard(ReportStatus.IN_PROGRESS);
        HazardPublic stale = hazard(ReportStatus.VERIFIED);
        HazardPublic future = hazard(ReportStatus.VERIFIED);
        recent.createdAt = now - day;
        older.createdAt = now - 7 * day;
        stale.createdAt = older.createdAt - 1;
        future.createdAt = now + 1;
        List<HazardPublic> rows = Arrays.asList(recent, older, stale, future);
        assertEquals(Collections.singletonList(recent), CampusMap.filter(rows, null, null,
                null, null, CampusMap.Window.DAY, now));
        assertEquals(Arrays.asList(recent, older), CampusMap.filter(rows, null, null,
                null, null, CampusMap.Window.WEEK, now));
        assertEquals(Collections.singletonList(older), CampusMap.filter(rows, null, null,
                null, ReportStatus.IN_PROGRESS, CampusMap.Window.WEEK, now));
        assertEquals(Collections.singletonList(future), CampusMap.filter(rows, null, null,
                null, null, CampusMap.Window.DAY, now + 1));
        assertEquals(rows, CampusMap.filter(rows, null, null, null, null, CampusMap.Window.ALL, now));
    }

    @Test public void explicitPinOverridesLegacyName() {
        HazardPublic h = hazard(ReportStatus.VERIFIED);
        assertEquals(18f, CampusMap.position(h).x, 0);
        h.pinX = 99f;
        h.pinY = 1f;
        assertEquals(99f, CampusMap.position(h).x, 0);
        assertEquals(1f, CampusMap.position(h).y, 0);
    }

    @Test public void invalidPinsAreNeverPlottedAtRandom() {
        HazardPublic h = hazard(ReportStatus.VERIFIED);
        h.locationName = "Unknown";
        assertNull(CampusMap.position(h));
        assertFalse(CampusMap.valid(Float.NaN, 1f));
        assertFalse(CampusMap.valid(1f, 101f));
        assertFalse(CampusMap.valid(-1f, 0f));
        assertTrue(CampusMap.valid(0f, 100f));
    }

    @Test public void nearestSiteSelectsZone() {
        for (CampusMap.Site s : CampusMap.SITES) assertSame(s, CampusMap.nearest(s.x + 1, s.y + 1));
        assertEquals("KK8", CampusMap.nearest(17, 28).zone);
    }

    @Test public void publicTypeDoesNotCarryAccountData() {
        for (java.lang.reflect.Field f : HazardPublic.class.getFields()) {
            assertFalse(f.getName().matches("(?i).*(reporter|matric|email|phone|userid).*"));
        }
    }

    @Test public void noFivePinLimit() {
        List<HazardPublic> rows = new ArrayList<>();
        for (int i = 0; i < 200; i++) rows.add(hazard(ReportStatus.VERIFIED));
        assertEquals(200, CampusMap.filter(rows, null, null, null, null).size());
    }
}
