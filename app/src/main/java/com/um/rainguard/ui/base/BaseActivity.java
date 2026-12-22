package com.um.rainguard.ui.base;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.um.rainguard.R;
import com.um.rainguard.alerts.AlertsRepository;
import com.um.rainguard.auth.AuthService;
import com.um.rainguard.cloud.CloudSync;
import com.um.rainguard.data.model.CampusZones;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.User;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.data.repository.ReportRepository;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.databinding.BottomSheetPreferencesBinding;
import com.um.rainguard.databinding.DialogNavigationMenuBinding;
import com.um.rainguard.databinding.PopupProfileBinding;
import com.um.rainguard.ui.auth.MainActivity;
import com.um.rainguard.utils.AuthPolicy;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.NavigationHelper;
import com.um.rainguard.utils.UIUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public abstract class BaseActivity extends ComponentActivity {
    protected SharedPreferences preferences;
    protected ReportRepository repository;

    protected String role;
    protected String userEmail;
    /** users.userId for the signed-in account; reports.reporterId is compared against it. */
    protected String userId;
    /** The users row of the signed-in account, once Room has delivered it. */
    protected User currentUser;
    protected String currentPage = "dashboard";
    protected String returnPage = "dashboard";
    protected String selectedReportId;

    private boolean watchingAlerts;
    private final List<Runnable> observerDetach = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        });

        getWindow().setStatusBarColor(Constants.BG);
        getWindow().setNavigationBarColor(Constants.BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        preferences = getSharedPreferences(Constants.PREFERENCES, MODE_PRIVATE);
        repository = ReportRepository.getInstance(this);

        role = getIntent().getStringExtra(Constants.EXTRA_ROLE);
        userEmail = getIntent().getStringExtra(Constants.EXTRA_EMAIL);

        AuthService authService = AuthService.getInstance(this);

        if (role == null && preferences.getBoolean("remember", false)) {
            String savedRole = preferences.getString("role", null);
            String savedEmail = preferences.getString("email", null);
            if (authService.isValidSession(savedRole, savedEmail)
                    && AuthPolicy.isValidEmail(savedEmail)) {
                role = savedRole;
                userEmail = savedEmail;
            }
        }

        if (!authService.isValidSession(role, userEmail)) {
            redirectToSignIn();
            return;
        }

        // Identity comes from the signed-in e-mail; the users table holds profile + preferences.
        userId = ReportRepository.userIdForEmail(userEmail);
        repository.ensureUser(userEmail, role);
        observe(repository.observeUser(userId), user -> {
            currentUser = user;
            TextView roleBadge = findViewById(R.id.workspace_profile);
            if (roleBadge != null) {
                roleBadge.setText(currentRoleLabel());
            }
            if (user == null || watchingAlerts) return;
            watchingAlerts = true;
            // The repository shows the emergency notification, so it must be watched on every screen.
            observe(AlertsRepository.getInstance(this).getActiveAlertsForUser(user), alerts -> { });
        });

        currentPage = getIntent().getStringExtra(Constants.EXTRA_PAGE);
        if (currentPage == null) currentPage = getInitialPage();
        selectedReportId = getIntent().getStringExtra(Constants.EXTRA_REPORT_ID);
        returnPage = getIntent().getStringExtra(Constants.EXTRA_RETURN_PAGE);
        if (returnPage == null) returnPage = "dashboard";

        setContentView(getLayoutResourceId());

        View rootContent = findViewById(android.R.id.content);
        if (rootContent != null) {
            UIUtils.keepClearOfSystemBars(rootContent);
        }

        setupHeaderAndNavigation();
        initView();
    }

    @Override
    protected void onStart() {
        super.onStart();
        CloudSync.getInstance(this).screenStarted();
    }

    @Override
    protected void onStop() {
        CloudSync.getInstance(this).screenStopped();
        super.onStop();
    }

    protected abstract int getLayoutResourceId();

    protected abstract String getInitialPage();

    protected abstract void initView();

    protected boolean isAdmin() {
        return "admin".equals(role);
    }

    protected String currentRoleLabel() {
        if (isAdmin()) return "Admin";
        if (currentUser != null) {
            if (currentUser.role == UserRole.STAFF) return "Staff";
            if (currentUser.role == UserRole.LECTURER) return "Lecturer";
        }
        return "Student";
    }

    protected void setupHeaderAndNavigation() {
        TextView breadcrumb = findViewById(R.id.workspace_breadcrumb);
        if (breadcrumb != null) {
            breadcrumb.setVisibility(View.GONE);
        }

        TextView title = findViewById(R.id.workspace_title);
        if (title != null) {
            title.setText(NavigationHelper.getPageTitle(currentPage, isAdmin()));
        }

        View menuBtn = findViewById(R.id.workspace_menu);
        if (menuBtn != null) {
            menuBtn.setOnClickListener(v -> showNavigationMenu());
        }

        View notifBtn = findViewById(R.id.workspace_notifications);
        if (notifBtn != null) {
            notifBtn.setOnClickListener(v -> navigate("notifications"));
            GradientDrawable notifBg = new GradientDrawable();
            notifBg.setColor(Constants.WHITE);
            notifBg.setCornerRadius(UIUtils.dp(this, 8));
            notifBg.setStroke(UIUtils.dp(this, 1), Color.rgb(226, 232, 240));
            notifBtn.setBackground(notifBg);
        }

        TextView roleBadge = findViewById(R.id.workspace_profile);
        if (roleBadge != null) {
            roleBadge.setText(currentRoleLabel());
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(isAdmin() ? Color.rgb(254, 243, 199) : Color.rgb(239, 246, 255));
            badgeBg.setCornerRadius(UIUtils.dp(this, 12));
            badgeBg.setStroke(UIUtils.dp(this, 1), isAdmin() ? Color.rgb(253, 230, 138) : Color.rgb(191, 219, 254));
            roleBadge.setBackground(badgeBg);
            roleBadge.setTextColor(isAdmin() ? Color.rgb(180, 83, 9) : Color.rgb(29, 78, 216));
            roleBadge.setOnClickListener(v -> showProfileBubble(v));
        }

        TextView mockBadge = findViewById(R.id.mock_data_badge);
        if (mockBadge != null) {
            mockBadge.setVisibility(View.GONE);
        }

        setupBottomNavigation();
    }

    protected void setupBottomNavigation() {
        LinearLayout bottomNav = findViewById(R.id.bottom_navigation);
        if (bottomNav == null) return;

        bottomNav.setVisibility(View.VISIBLE);
        bottomNav.removeAllViews();

        List<String[]> navItems = NavigationHelper.getNavigationItems(isAdmin());
        int visibleCount = Math.min(4, navItems.size());
        for (int i = 0; i < visibleCount; i++) {
            String pageKey = navItems.get(i)[0];
            String label = NavigationHelper.getNavShortLabel(pageKey, isAdmin());
            addNavItem(bottomNav, pageKey, label);
        }
        addNavItem(bottomNav, "more", "More");
    }

    private void addNavItem(LinearLayout parent, String pageKey, String label) {
        TextView item = new TextView(this);
        String glyph = NavigationHelper.getNavGlyph(pageKey);
        SpannableString content = new SpannableString(glyph + "\n" + label);
        content.setSpan(new RelativeSizeSpan(1.5f), 0, glyph.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        item.setText(content);
        item.setGravity(Gravity.CENTER);
        item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        item.setMaxLines(2);
        item.setEllipsize(TextUtils.TruncateAt.END);
        item.setIncludeFontPadding(false);
        item.setLineSpacing(0, 1.0f);
        boolean active = currentPage.equals(pageKey);
        item.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        item.setTextColor(active ? Constants.NAVY : Constants.MUTED);
        item.setPadding(UIUtils.dp(this, 2), UIUtils.dp(this, 4), UIUtils.dp(this, 2), UIUtils.dp(this, 4));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        parent.addView(item, params);

        item.setOnClickListener(v -> {
            if ("more".equals(pageKey)) {
                showNavigationMenu();
            } else {
                navigate(pageKey);
            }
        });
    }

    public void navigate(String target) {
        boolean allowed = "notifications".equals(target);
        for (String[] item : NavigationHelper.getNavigationItems(isAdmin())) {
            if (item[0].equals(target)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            showToast("This page is not available for your role.");
            target = "dashboard";
        }
        openAlone(target);
    }

    /** Opens a page and closes everything under it, so Back never returns to an old copy. */
    private void openAlone(String page) {
        NavigationHelper.navigateTo(this, role, userEmail, page, null, page);
        finishAffinity();
    }

    protected void showNavigationMenu() {
        DialogNavigationMenuBinding binding = DialogNavigationMenuBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(binding.getRoot())
                .create();

        binding.navDialogTitle.setText("Menu");
        binding.navDialogSubtitle.setText(currentRoleLabel());
        binding.btnCloseNavDialog.setOnClickListener(v -> dialog.dismiss());

        List<String[]> nav = NavigationHelper.getNavigationItems(isAdmin());
        for (String[] item : nav) {
            String pageKey = item[0];
            String label = item[1];

            TextView navRow = new TextView(this);
            navRow.setText(NavigationHelper.getNavGlyph(pageKey) + "   " + label);
            navRow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            navRow.setTextColor(Color.rgb(15, 23, 42));
            navRow.setPadding(UIUtils.dp(this, 12), UIUtils.dp(this, 12), UIUtils.dp(this, 12), UIUtils.dp(this, 12));
            navRow.setBackground(UIUtils.createButtonDrawable(this, Constants.WHITE, Color.rgb(241, 245, 249), 6));

            navRow.setOnClickListener(v -> {
                dialog.dismiss();
                navigate(pageKey);
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = UIUtils.dp(this, 4);
            binding.navDialogItemsContainer.addView(navRow, params);
        }

        binding.btnNavSignOut.setOnClickListener(v -> {
            dialog.dismiss();
            signOut();
        });

        dialog.show();
    }

    protected void showProfileBubble(View anchorView) {
        if (anchorView == null) return;

        PopupProfileBinding binding = PopupProfileBinding.inflate(getLayoutInflater());
        String displayLabel = (currentUser != null && !currentUser.displayName.isEmpty())
                ? currentUser.displayName + "\n" + userEmail
                : userEmail;
        binding.popupUserEmail.setText(displayLabel);
        binding.popupUserRole.setText(currentRoleLabel());

        PopupWindow popup = new PopupWindow(binding.getRoot(), UIUtils.dp(this, 240), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setOutsideTouchable(true);
        popup.setFocusable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setElevation(UIUtils.dp(this, 8));

        binding.btnPopupSignOut.setOnClickListener(v -> {
            popup.dismiss();
            signOut();
        });

        popup.showAsDropDown(anchorView, -UIUtils.dp(this, 120), UIUtils.dp(this, 4));
    }

    public void showPreferencesBottomSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        BottomSheetPreferencesBinding binding = BottomSheetPreferencesBinding.inflate(getLayoutInflater());

        binding.btnClosePreferences.setOnClickListener(v -> sheet.dismiss());

        // Preferences live on the users row, not in a JSON blob keyed by e-mail.
        List<String> selectedZoneList = new ArrayList<>();
        if (currentUser != null) {
            binding.switchHeavyRain.setChecked(currentUser.notifyHeavyRain);
            binding.switchFlashFlood.setChecked(currentUser.notifyFlashFlood);
            binding.switchWeeklySummary.setChecked(currentUser.weeklySummary);
            selectedZoneList.addAll(currentUser.zones());
        } else {
            binding.switchHeavyRain.setChecked(true);
            binding.switchFlashFlood.setChecked(true);
            binding.switchWeeklySummary.setChecked(false);
            selectedZoneList.add("KK8");
        }

        bindZonePills(binding.zonesFlexContainer, selectedZoneList);

        binding.btnSavePreferences.setOnClickListener(v -> {
            boolean heavyRain = binding.switchHeavyRain.isChecked();
            boolean flashFlood = binding.switchFlashFlood.isChecked();
            boolean weekly = binding.switchWeeklySummary.isChecked();
            List<String> zonesCopy = new ArrayList<>(selectedZoneList);
            AlertsRepository alertsRepository = AlertsRepository.getInstance(this);
            RainGuardDatabase.databaseExecutor.execute(() -> {
                Result<User> result = alertsRepository.savePreferences(
                        userId, heavyRain, flashFlood, weekly, zonesCopy);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (result.isSuccess()) {
                        if (result.getData() != null) {
                            currentUser = result.getData();
                        }
                        sheet.dismiss();
                        showToast("Preferences saved.");
                    } else {
                        String error = result.getErrorMessage();
                        showToast(error != null ? error : "Unable to save preferences.");
                    }
                });
            });
        });

        sheet.setContentView(binding.getRoot());
        sheet.show();
    }

    protected void bindZonePills(LinearLayout zoneContainer, List<String> selectedZoneList) {
        zoneContainer.removeAllViews();

        LinearLayout currentRow = new LinearLayout(this);
        currentRow.setOrientation(LinearLayout.HORIZONTAL);
        int currentLineWidth = 0;
        int maxLineWidthDp = 280;

        for (String zone : CampusZones.ALL) {
            TextView zonePill = new TextView(this);
            zonePill.setText(zone);
            zonePill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            zonePill.setPadding(UIUtils.dp(this, 12), UIUtils.dp(this, 6), UIUtils.dp(this, 12), UIUtils.dp(this, 6));

            boolean isSelected = selectedZoneList.contains(zone);
            updateZonePillStyle(zonePill, isSelected);

            zonePill.setOnClickListener(v -> {
                if (selectedZoneList.contains(zone)) {
                    selectedZoneList.remove(zone);
                    updateZonePillStyle(zonePill, false);
                } else {
                    selectedZoneList.add(zone);
                    updateZonePillStyle(zonePill, true);
                }
            });

            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.rightMargin = UIUtils.dp(this, 6);
            p.bottomMargin = UIUtils.dp(this, 6);

            int pillApproxDp = zone.length() * 8 + 24;
            if (currentLineWidth + pillApproxDp > maxLineWidthDp) {
                zoneContainer.addView(currentRow, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                currentLineWidth = 0;
            }
            currentRow.addView(zonePill, p);
            currentLineWidth += pillApproxDp;
        }
        zoneContainer.addView(currentRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void updateZonePillStyle(TextView pill, boolean selected) {
        if (selected) {
            pill.setBackground(UIUtils.createButtonDrawable(this,
                    Color.rgb(27, 73, 101), Color.rgb(17, 50, 71), 16));
            pill.setTextColor(Constants.WHITE);
        } else {
            pill.setBackground(UIUtils.createBorderButtonDrawable(this,
                    Constants.WHITE, Color.rgb(241, 245, 249), Color.rgb(226, 232, 240), 16));
            pill.setTextColor(Color.rgb(15, 23, 42));
        }
    }

    protected void redirectToSignIn() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    public void signOut() {
        preferences.edit().clear().commit();
        AuthService.signOutGoogleClient(this);
        role = null;
        userEmail = null;
        redirectToSignIn();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing() || isDestroyed()) return;
        boolean remembered = preferences != null && preferences.getBoolean("remember", false);
        String savedRole = preferences != null ? preferences.getString("role", null) : null;
        String savedEmail = preferences != null ? preferences.getString("email", null) : null;
        if (!remembered
                || !AuthService.getInstance(this).isValidSession(savedRole, savedEmail)
                || !savedRole.equals(role)
                || !AuthPolicy.normalise(savedEmail).equals(AuthPolicy.normalise(userEmail))) {
            redirectToSignIn();
        }
    }

    protected void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /**
     * Observers use observeForever and are detached in onDestroy to avoid callbacks after
     * this Activity is destroyed.
     */
    protected <T> void observe(LiveData<T> liveData, Observer<T> observer) {
        liveData.observeForever(observer);
        observerDetach.add(() -> liveData.removeObserver(observer));
    }

    @Override
    protected void onDestroy() {
        for (Runnable detach : observerDetach) {
            detach.run();
        }
        observerDetach.clear();
        super.onDestroy();
    }

    /** Back shows the screen this one was opened from, still filtered and scrolled as it was. */
    protected void goBack() {
        if (role == null || !isTaskRoot()) {
            finish();
        } else if ("report-details".equals(currentPage)) {
            openAlone(returnPage);
        } else if (!"dashboard".equals(currentPage)) {
            openAlone("dashboard");
        } else {
            finish();
        }
    }
}
