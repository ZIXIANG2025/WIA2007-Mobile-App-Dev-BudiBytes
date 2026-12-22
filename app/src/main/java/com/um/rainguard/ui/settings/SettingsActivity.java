package com.um.rainguard.ui.settings;

import android.view.View;

import com.um.rainguard.R;
import com.um.rainguard.auth.AuthAccount;
import com.um.rainguard.auth.AuthService;
import com.um.rainguard.auth.PrefsAccountStore;
import com.um.rainguard.data.model.User;
import com.um.rainguard.databinding.ScreenSettingsBinding;
import com.um.rainguard.ui.base.BaseActivity;

public class SettingsActivity extends BaseActivity {
    private ScreenSettingsBinding binding;

    @Override
    protected int getLayoutResourceId() {
        return R.layout.screen_settings;
    }

    @Override
    protected String getInitialPage() {
        return "settings";
    }

    @Override
    protected void initView() {
        View rootView = findViewById(R.id.main_root_container);
        if (rootView != null) {
            binding = ScreenSettingsBinding.bind(rootView);
            setupSettingsUI();
        }
    }

    private void setupSettingsUI() {
        if (binding == null) return;

        renderAccount(currentUser);
        observe(repository.observeUser(userId), this::renderAccount);

        binding.btnNotificationPreferences.setOnClickListener(v -> showPreferencesBottomSheet());
        binding.btnSettingsSignOut.setOnClickListener(v -> signOut());
    }

    private void renderAccount(User user) {
        if (binding == null) return;
        AuthAccount account = PrefsAccountStore.getInstance(this).findByEmail(userEmail);

        String displayName;
        if (user != null && !user.displayName.isEmpty()) {
            displayName = user.displayName;
        } else if (account != null && !account.displayName.isEmpty()) {
            displayName = account.displayName;
        } else {
            displayName = AuthService.defaultDisplayName(userEmail == null ? "" : userEmail);
        }

        binding.settingsNameValue.setText(displayName);
        binding.settingsEmailValue.setText(userEmail);
        binding.settingsRoleValue.setText(isAdmin()
                ? "Admin / Maintenance Team"
                : "UM Campus User · " + currentRoleLabel());

        String accessLabel = "Registered account";
        if (account != null) {
            if (AuthAccount.PROVIDER_GOOGLE.equals(account.provider)) {
                accessLabel = "Google account";
            } else if (AuthAccount.PROVIDER_FIREBASE.equals(account.provider)) {
                accessLabel = "Cloud-synced account";
            } else if (AuthAccount.PROVIDER_DEMO.equals(account.provider)) {
                accessLabel = "Demo account";
            }
        }
        binding.settingsAccessValue.setText(accessLabel);
    }
}
