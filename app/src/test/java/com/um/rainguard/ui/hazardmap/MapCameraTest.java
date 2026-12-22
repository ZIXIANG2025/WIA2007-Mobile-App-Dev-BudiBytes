package com.um.rainguard.ui.hazardmap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class MapCameraTest {
    private static MapCamera camera() {
        MapCamera camera = new MapCamera(352);
        camera.resize(1000, 990);
        return camera;
    }

    @Test
    public void startsAtTheCampusCentre() {
        assertEquals(500f, camera().screenX(CampusMap.UM_CENTER_LNG), 0.5f);
        assertEquals(495f, camera().screenY(CampusMap.UM_CENTER_LAT), 0.5f);
    }

    @Test
    public void screenPointGivesBackTheSamePlace() {
        MapCamera camera = camera();
        camera.pan(120, -75);
        camera.zoomBy(0.7, 300, 200);
        for (CampusMap.Site site : CampusMap.SITES) {
            // A float pixel is accurate to well under one metre here.
            assertEquals(site.lat, camera.latAt(camera.screenY(site.lat)), 0.000005);
            assertEquals(site.lng, camera.lngAt(camera.screenX(site.lng)), 0.000005);
        }
    }

    @Test
    public void usesTheOpenStreetMapTileNumbers() {
        // OpenStreetMap's own formula gives tile 16/51273/32199 for the campus centre.
        boolean found = false;
        for (MapCamera.Tile tile : camera().visibleTiles()) {
            if (tile.zoom == 16 && tile.x == 51273 && tile.y == 32199) {
                found = tile.left <= 500 && tile.left + tile.size >= 500
                        && tile.top <= 495 && tile.top + tile.size >= 495;
            }
        }
        assertTrue(found);
    }

    @Test
    public void tilesCoverTheWholeScreenAtEveryZoom() {
        for (double step = -2; step <= 3; step += 0.25) {
            MapCamera camera = camera();
            camera.zoomBy(step, 500, 495);
            List<MapCamera.Tile> tiles = camera.visibleTiles();
            for (int x = 0; x < 1000; x += 37) {
                for (int y = 0; y < 990; y += 37) {
                    boolean covered = false;
                    for (MapCamera.Tile t : tiles) {
                        covered |= x >= t.left && x <= t.left + t.size && y >= t.top && y <= t.top + t.size;
                    }
                    assertTrue(covered);
                }
            }
            assertTrue(tiles.size() <= 36);
        }
    }

    @Test
    public void zoomKeepsThePlaceUnderTheFinger() {
        MapCamera camera = camera();
        double lat = camera.latAt(400), lng = camera.lngAt(600);
        camera.zoomBy(1, 600, 400);
        assertEquals(600f, camera.screenX(lng), 0.5f);
        assertEquals(400f, camera.screenY(lat), 0.5f);
    }

    @Test
    public void cannotLeaveTheCampusOrZoomTooFar() {
        MapCamera camera = camera();
        camera.pan(1_000_000, 1_000_000);
        assertTrue(camera.lngAt(500) <= CampusMap.BOUNDS_EAST + 0.0051);
        assertTrue(camera.latAt(495) >= CampusMap.BOUNDS_SOUTH - 0.0051);
        camera.zoomBy(50, 500, 495);
        assertEquals(MapCamera.MAX_ZOOM, camera.zoom(), 0.0);
        camera.zoomBy(-50, 500, 495);
        assertEquals(MapCamera.MIN_ZOOM, camera.zoom(), 0.0);
    }
}
