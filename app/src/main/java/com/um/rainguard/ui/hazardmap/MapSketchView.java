package com.um.rainguard.ui.hazardmap;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import com.um.rainguard.data.model.HazardPublic;
import com.um.rainguard.data.model.Severity;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.List;

/** Offline diagram with a stable coordinate system independent of sort order or filters. */
public class MapSketchView extends View {
    private final Path roads = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Pin> pins = new ArrayList<>();
    private PublicHazards listener;
    private float startX, startY;

    private static final class Pin {
        final CampusMap.Site site;
        final List<HazardPublic> items = new ArrayList<>();
        Severity risk = Severity.LOW;
        Pin(CampusMap.Site site) { this.site = site; }
    }

    public MapSketchView(Context context) { this(context, null); }
    public MapSketchView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public MapSketchView(Context context, AttributeSet attrs, int style) {
        super(context, attrs, style);
        setClickable(true);
        setContentDescription("Campus diagram. Select a report in the list below for details.");
    }

    public void setListener(PublicHazards listener) { this.listener = listener; }

    public void setMapReports(List<HazardPublic> reports) {
        pins.clear();
        for (HazardPublic h : reports) {
            CampusMap.Site site = CampusMap.position(h);
            if (site == null) continue;
            Pin match = null;
            for (Pin p : pins) {
                if (p.site.x == site.x && p.site.y == site.y) { match = p; break; }
            }
            if (match == null) {
                match = new Pin(site);
                pins.add(match);
            }
            match.items.add(h);
            if (h.severity.ordinal() > match.risk.ordinal()) match.risk = h.severity;
        }
        invalidate();
    }

    private int dp(int n) { return UIUtils.dp(getContext(), n); }
    private float w() { return Math.max(1, getWidth() - 2 * dp(18)); }
    private float h() { return Math.max(1, getHeight() - dp(62)); }
    private float x(CampusMap.Site s) { return dp(18) + s.x * w() / 100; }
    private float y(CampusMap.Site s) { return dp(18) + s.y * h() / 100; }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffe5f2ed);
        c.drawRoundRect(0, 0, getWidth(), getHeight(), dp(16), dp(16), paint);
        paint.setColor(0xffc7e4ea);
        c.drawOval(w() * .40f, h() * .70f, w() * .63f, h() * .98f, paint);
        paint.setStyle(Paint.Style.STROKE);
        roads.reset();
        roads.moveTo(0, h() * .29f);
        roads.cubicTo(w() * .46f, h() * .32f, w() * .48f, h() * .85f, getWidth(), h() * .66f);
        roads.moveTo(w() * .19f, h() * 1.1f);
        roads.lineTo(w() * .85f, 0);
        paint.setStrokeWidth(dp(12));
        paint.setColor(0xffd1e2dc);
        c.drawPath(roads, paint);
        paint.setStrokeWidth(dp(9));
        paint.setColor(0xfffcfdfb);
        c.drawPath(roads, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(dp(12));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        for (CampusMap.Site site : CampusMap.SITES) {
            paint.setColor(0xff88afa5);
            c.drawCircle(x(site), y(site), dp(4), paint);
            paint.setColor(0xff294e52);
            c.drawText(site.label, x(site), y(site) + dp(27), paint);
        }
        for (Pin p : pins) {
            float px = x(p.site), py = y(p.site);
            paint.setColor(0x260e3942);
            c.drawCircle(px, py + dp(2), dp(16), paint);
            paint.setColor(0xffffffff);
            c.drawCircle(px, py, dp(15), paint);
            paint.setColor(UIUtils.riskColor(p.risk));
            c.drawCircle(px, py, dp(12), paint);
            paint.setColor(0xffffffff);
            c.drawText(p.items.size() > 1 ? String.valueOf(p.items.size()) : p.risk.name().substring(0,1),
                    px, py + dp(4), paint);
        }
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(dp(11));
        Severity[] risks = {Severity.HIGH, Severity.MEDIUM, Severity.LOW};
        for (int i = 0; i < risks.length; i++) {
            float left = getWidth() * (0.10f + i * 0.30f);
            paint.setColor(UIUtils.riskColor(risks[i]));
            c.drawCircle(left, getHeight() - dp(20), dp(5), paint);
            paint.setColor(0xff294e52);
            c.drawText(UIUtils.riskLabel(risks[i]), left + dp(11), getHeight() - dp(16), paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            startX = e.getX();
            startY = e.getY();
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP &&
                Math.hypot(startX - e.getX(), startY - e.getY()) <=
                        ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
            performClick();
            if (listener != null) tap(startX, startY);
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    private void tap(float px, float py) {
        List<HazardPublic> hits = new ArrayList<>();
        for (Pin pin : pins) {
            if (Math.hypot(x(pin.site) - px, y(pin.site) - py) <= dp(24)) hits.addAll(pin.items);
        }
        if (hits.size() == 1) {
            listener.details(hits.get(0).reportId);
        } else if (!hits.isEmpty()) {
            String[] labels = new String[hits.size()];
            for (int i = 0; i < hits.size(); i++) {
                HazardPublic item = hits.get(i);
                labels[i] = item.locationName + " · " + UIUtils.categoryLabel(item.category)
                        + " · " + UIUtils.reportCode(item.reportId);
            }
            new AlertDialog.Builder(getContext()).setTitle("Select a hazard").setItems(labels,
                    (dialog, index) -> listener.details(hits.get(index).reportId)).show();
        } else if (py <= getHeight() - dp(34)) {
            listener.chooseLocation(percent(px, w()), percent(py, h()));
        }
    }

    private float percent(float point, float span) {
        return Math.max(0f, Math.min(100f, (point - dp(18)) * 100f / span));
    }
}
