package com.um.rainguard.ui.hazardmap;

import java.util.ArrayList;
import java.util.List;

/**
 * Which part of the world the street map shows. It turns latitude and longitude into a position on
 * the screen and back (Web Mercator, the projection used by OpenStreetMap picture tiles).
 */
final class MapCamera {
    static final double MIN_ZOOM = 15.0;
    static final double MAX_ZOOM = 18.0;
    /** How far outside the campus the map may move, in degrees (about 550 m). */
    private static final double MARGIN = 0.005;

    /** One square picture of the map and where to draw it. */
    static final class Tile {
        final int zoom, x, y;
        final float left, top, size;

        Tile(int zoom, int x, int y, float left, float top, float size) {
            this.zoom = zoom;
            this.x = x;
            this.y = y;
            this.left = left;
            this.top = top;
            this.size = size;
        }
    }

    private final double tilePixels;
    private double width = 1, height = 1;
    private double zoom = 16.0;
    // The centre as a fraction of the whole world: 0,0 is the north-west corner and 1,1 the south-east.
    private double centerX = worldX(CampusMap.UM_CENTER_LNG);
    private double centerY = worldY(CampusMap.UM_CENTER_LAT);

    MapCamera(double tilePixels) {
        this.tilePixels = tilePixels;
    }

    static double worldX(double lng) {
        return (lng + 180.0) / 360.0;
    }

    static double worldY(double lat) {
        double r = Math.toRadians(lat);
        return (1.0 - Math.log(Math.tan(r) + 1.0 / Math.cos(r)) / Math.PI) / 2.0;
    }

    void resize(int newWidth, int newHeight) {
        width = Math.max(1, newWidth);
        height = Math.max(1, newHeight);
    }

    double zoom() {
        return zoom;
    }

    private double worldPixels() {
        return tilePixels * Math.pow(2.0, zoom);
    }

    float screenX(double lng) {
        return (float) ((worldX(lng) - centerX) * worldPixels() + width / 2.0);
    }

    float screenY(double lat) {
        return (float) ((worldY(lat) - centerY) * worldPixels() + height / 2.0);
    }

    double lngAt(float x) {
        return (centerX + (x - width / 2.0) / worldPixels()) * 360.0 - 180.0;
    }

    double latAt(float y) {
        double world = centerY + (y - height / 2.0) / worldPixels();
        return Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1.0 - 2.0 * world))));
    }

    void pan(float dx, float dy) {
        centerX += dx / worldPixels();
        centerY += dy / worldPixels();
        keepOnCampus();
    }

    /** Zooms so that the place under the finger stays under the finger. */
    void zoomBy(double levels, float focusX, float focusY) {
        double dx = focusX - width / 2.0, dy = focusY - height / 2.0;
        double before = worldPixels();
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom + levels));
        centerX += dx / before - dx / worldPixels();
        centerY += dy / before - dy / worldPixels();
        keepOnCampus();
    }

    private void keepOnCampus() {
        centerX = clamp(centerX, worldX(CampusMap.BOUNDS_WEST - MARGIN), worldX(CampusMap.BOUNDS_EAST + MARGIN));
        centerY = clamp(centerY, worldY(CampusMap.BOUNDS_NORTH + MARGIN), worldY(CampusMap.BOUNDS_SOUTH - MARGIN));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** The pictures needed to cover the whole screen. */
    List<Tile> visibleTiles() {
        int level = (int) Math.round(zoom);
        double count = Math.pow(2.0, level);
        double size = worldPixels() / count;
        double left = centerX * count - width / 2.0 / size;
        double top = centerY * count - height / 2.0 / size;
        List<Tile> tiles = new ArrayList<>();
        for (int y = (int) Math.floor(top); y < top + height / size; y++) {
            for (int x = (int) Math.floor(left); x < left + width / size; x++) {
                tiles.add(new Tile(level, x, y,
                        (float) ((x - left) * size), (float) ((y - top) * size), (float) size));
            }
        }
        return tiles;
    }
}
