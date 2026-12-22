package com.um.rainguard;

import static org.junit.Assert.*;

import android.content.*;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.view.accessibility.AccessibilityNodeInfo;

import com.um.rainguard.ui.myreports.MyReportsActivity;
import com.um.rainguard.ui.report.ReportSubmissionActivity;
import com.um.rainguard.ui.reportdetails.ReportDetailsActivity;
import com.um.rainguard.utils.Constants;

import org.junit.Test;

public class PhotoCheck extends FlowSupport {
    void form() {
        go(ReportSubmissionActivity.class, owner);
        select(R.id.place_spinner, 2);
        select(R.id.category_spinner, 3);
        input(R.id.description_input, marker);
    }

    void send(int n) {
        hit(R.id.btn_submit_report);
        confirmSubmission();
        screen(MyReportsActivity.class);
        waitUntil("expected entries", () -> count(R.id.reports_table_body) == n);
        assertEquals(5 + n, db.reportDao().count());
        hit(R.id.row_btn_view_details);
        screen(ReportDetailsActivity.class);
        status("Under Review");
    }

    String id() {
        return a.getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
    }

    @Test
    public void photoTest() throws Exception {
        login(owner);
        String name = "RainProof" + System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("_display_name", name + ".png");
        v.put("mime_type", "image/png");
        android.net.Uri picture =
                c.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        try (java.io.OutputStream out = c.getContentResolver().openOutputStream(picture)) {
            Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            b.eraseColor(0xff2567ab);
            assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, out));
        }
        form();
        SystemClock.sleep(900);
        hit(R.id.btn_choose_photo);
        android.app.UiAutomation u = i.getUiAutomation();
        boolean picked = false;
        for (int j = 0; j < 30; j++) {
            SystemClock.sleep(550);
            AccessibilityNodeInfo root = u.getRootInActiveWindow();
            if (root == null) continue;
            if (!String.valueOf(root.getPackageName()).contains("documentsui")) {
                if (picked && c.getPackageName().equals(String.valueOf(root.getPackageName())))
                    break;
                if (j % 5 == 0) log("window " + root.getPackageName());
                continue;
            }
            java.util.ArrayList<AccessibilityNodeInfo> all = new java.util.ArrayList<>();
            all.add(root);
            for (int k = 0; k < all.size(); k++) {
                AccessibilityNodeInfo n = all.get(k);
                for (int m = 0; m < n.getChildCount(); m++) {
                    AccessibilityNodeInfo child = n.getChild(m);
                    if (child != null) all.add(child);
                }
                String t = n.getText() == null ? "" : n.getText().toString();
                String d =
                        n.getContentDescription() == null
                                ? ""
                                : n.getContentDescription().toString();
                if ((!picked && (d.startsWith(name) || t.startsWith(name)))
                        || (picked
                                && (t.equalsIgnoreCase("Open")
                                        || t.equalsIgnoreCase("Select")
                                        || t.equalsIgnoreCase("Use this file")))) {
                    android.graphics.Rect rect = new android.graphics.Rect();
                    n.getBoundsInScreen(rect);
                    if (rect.isEmpty()) continue;
                    try (android.os.ParcelFileDescriptor fd =
                            u.executeShellCommand(
                                    "input tap "
                                            + rect.centerX()
                                            + " "
                                            + (rect.top + rect.height() / 3))) {
                        new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).read();
                    }
                    picked = true;
                    SystemClock.sleep(900);
                    break;
                }
            }
        }
        assertTrue("synthetic image in picker", picked);
        screen(ReportSubmissionActivity.class);
        waitUntil("photo selected", () -> txt(R.id.btn_choose_photo).contains("Photo selected"));
        send(1);
        String uri = db.reportDao().getById(id()).photoUri;
        assertNotNull(uri);
        assertTrue(uri.contains("documents"));
        assertTrue(
                c.getContentResolver().getPersistedUriPermissions().stream()
                        .anyMatch(p -> p.isReadPermission() && p.getUri().toString().equals(uri)));
        c.getSharedPreferences("qa", 0).edit().putString("testId", id()).commit();
        log("REP-005 document URI saved and persistable read grant confirmed");
    }

    @Test
    public void reread() throws Exception {
        String key = c.getSharedPreferences("qa", 0).getString("testId", null);
        assertNotNull(key);
        String uri = db.reportDao().getById(key).photoUri;
        try (java.io.InputStream in =
                c.getContentResolver().openInputStream(android.net.Uri.parse(uri))) {
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
            assertEquals(64, b.getWidth());
            assertEquals(0xff2567ab, b.getPixel(0, 0));
        }
        findOwn();
        status("Under Review");
        assertEquals(key, id());
        waitUntil(
                "report image visible",
                () ->
                        count(R.id.detail_photo_container) > 0
                                && ((android.widget.ImageView)
                                                        ((android.view.ViewGroup)
                                                                        view(
                                                                                R.id
                                                                                        .detail_photo_container))
                                                                .getChildAt(0))
                                                .getDrawable()
                                        != null);
        log(
                "REP-005 same record, decoded correct pixel, report details image loaded after"
                    + " force-stop");
    }
}
