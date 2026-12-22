package com.um.rainguard.ui.hazardmap;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.List;

/** The real street map of the campus, with a pin for each hazard. It needs no Google Maps key. */
public class StreetMapView extends View {
    private static final class Pin {
        final double lat, lng;
        final List<HazardPublic> items = new ArrayList<>();
        Severity risk = Severity.LOW;

        Pin(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final RectF target = new RectF();
    private final List<Pin> pins = new ArrayList<>();
    private final MapCamera camera;
    private final GestureDetector gestures;
    private final ScaleGestureDetector pinch;
    private MapTileStore tiles;
    private PublicHazards listener;
    private Runnable onOffline;
    private boolean anyTileShown;
    private int failures;

    public StreetMapView(Context context) { this(context, null); }
    public StreetMapView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public StreetMapView(Context context, AttributeSet attrs, int style) {
        super(context, attrs, style);
        setClickable(true);
        setContentDescription("Campus street map. Select a report in the list below for details.");
        camera = new MapCamera(Math.max(256, dp(128)));
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }

            @Override public boolean onScroll(MotionEvent from, MotionEvent to, float dx, float dy) {
                if (pinching()) return true;
                camera.pan(dx, dy);
                invalidate();
                return true;
            }

            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                performClick();
                tap(e.getX(), e.getY());
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                camera.zoomBy(1.0, e.getX(), e.getY());
                invalidate();
                return true;
            }
        });
        pinch = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                camera.zoomBy(Math.log(d.getScaleFactor()) / Math.log(2.0), d.getFocusX(), d.getFocusY());
                invalidate();
                return true;
            }
        });
    }

    /** onOffline runs when the first map pictures all fail to load. */
    void start(PublicHazards hazards, Runnable whenOffline) {
        listener = hazards;
        onOffline = whenOffline;
        tiles = new MapTileStore(getContext(), this::onTile);
        invalidate();
    }

    void stop() {
        if (tiles != null) tiles.close();
    }

    private void onTile(boolean loaded) {
        if (loaded) {
            anyTileShown = true;
            invalidate();
        } else if (!anyTileShown && ++failures == 3 && onOffline != null) {
            onOffline.run();
        }
    }

    void zoom(int levels) {
        camera.zoomBy(levels, getWidth() / 2f, getHeight() / 2f);
        invalidate();
    }

    void setMapReports(List<HazardPublic> reports) {
        pins.clear();
        for (HazardPublic h : reports) {
            double[] at = CampusMap.latLng(h);
            if (at == null) continue;
            Pin match = null;
            for (Pin p : pins) {
                if (CampusMap.distanceMeters(p.lat, p.lng, at[0], at[1]) < 5.0) { match = p; break; }
            }
            if (match == null) {
                match = new Pin(at[0], at[1]);
                pins.add(match);
            }
            match.items.add(h);
            if (h.severity.ordinal() > match.risk.ordinal()) match.risk = h.severity;
        }
        invalidate();
    }

    private boolean pinching() { return pinch.isInProgress(); }

    private int dp(int n) { return UIUtils.dp(getContext(), n); }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        camera.resize(w, h);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.drawColor(0xffe8ecea);
        if (tiles != null) {
            for (MapCamera.Tile tile : camera.visibleTiles()) drawTile(c, tile);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(dp(12));
        for (Pin p : pins) {
            float px = camera.screenX(p.lng), py = camera.screenY(p.lat);
            paint.setColor(0x400e3942);
            c.drawCircle(px, py + dp(2), dp(17), paint);
            paint.setColor(0xffffffff);
            c.drawCircle(px, py, dp(16), paint);
            paint.setColor(UIUtils.riskColor(p.risk));
            c.drawCircle(px, py, dp(13), paint);
            paint.setColor(0xffffffff);
            c.drawText(p.items.size() > 1 ? String.valueOf(p.items.size()) : p.risk.name().substring(0, 1),
                    px, py + dp(4), paint);
        }
    }

    private void drawTile(Canvas c, MapCamera.Tile tile) {
        // Half a pixel wider, so that no thin line shows between two pictures.
        target.set(tile.left, tile.top, tile.left + tile.size + 0.5f, tile.top + tile.size + 0.5f);
        paint.setColor(0xffffffff);
        Bitmap picture = tiles.peek(tile.zoom, tile.x, tile.y);
        if (picture != null) {
            source.set(0, 0, picture.getWidth(), picture.getHeight());
            c.drawBitmap(picture, source, target, paint);
            return;
        }
        tiles.request(tile.zoom, tile.x, tile.y);
        // Until it arrives, enlarge the same area from a picture that is further out.
        for (int up = 1; up <= 3; up++) {
            Bitmap wider = tiles.peek(tile.zoom - up, tile.x >> up, tile.y >> up);
            if (wider == null) continue;
            int part = wider.getWidth() >> up;
            int left = (tile.x - ((tile.x >> up) << up)) * part;
            int top = (tile.y - ((tile.y >> up) << up)) * part;
            source.set(left, top, left + part, top + part);
            c.drawBitmap(wider, source, target, paint);
            return;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        gestures.onTouchEvent(e); // sees every finger, so the map does not jump after a pinch
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    private void tap(float px, float py) {
        if (listener == null) return;
        List<HazardPublic> hits = new ArrayList<>();
        for (Pin pin : pins) {
            if (Math.hypot(camera.screenX(pin.lng) - px, camera.screenY(pin.lat) - py) <= dp(24)) {
                hits.addAll(pin.items);
            }
        }
        if (hits.isEmpty()) listener.choosePlace(camera.latAt(py), camera.lngAt(px), null);
        else listener.chooseHazard(hits);
    }
}
