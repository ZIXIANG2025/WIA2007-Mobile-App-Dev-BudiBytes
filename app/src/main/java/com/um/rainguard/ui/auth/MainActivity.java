package com.um.rainguard.ui.auth;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.gms.tasks.Task;
import com.um.rainguard.BuildConfig;
import com.um.rainguard.R;
import com.um.rainguard.auth.AuthAccount;
import com.um.rainguard.auth.AuthService;
import com.um.rainguard.cloud.CloudConfig;
import com.um.rainguard.data.model.Result;
import com.um.rainguard.data.model.UserRole;
import com.um.rainguard.database.RainGuardDatabase;
import com.um.rainguard.databinding.ScreenSignInBinding;
import com.um.rainguard.utils.AuthPolicy;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.NavigationHelper;
import com.um.rainguard.utils.UIUtils;

public class MainActivity extends Activity {
    private static final String STATE_ROLE = "state_role";
    private static final String STATE_REGISTER = "state_register";

    private ScreenSignInBinding binding;
    private SharedPreferences preferences;
    private SharedPreferences uiPrefs;
    private AuthService authService;

    private String role;
    private boolean isRegisterMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Constants.BG);
        getWindow().setNavigationBarColor(Constants.BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        preferences = getSharedPreferences(Constants.PREFERENCES, MODE_PRIVATE);
        uiPrefs = getSharedPreferences(Constants.AUTH_UI_PREFS, MODE_PRIVATE);
        authService = AuthService.getInstance(this);

        if (preferences.getBoolean("remember", false)) {
            String savedRole = preferences.getString("role", null);
            String savedEmail = preferences.getString("email", null);
            if (authService.isValidSession(savedRole, savedEmail)
                    && AuthPolicy.isValidEmail(savedEmail)) {
                // A tapped emergency notification asks for the alerts page.
                String page = "notifications".equals(getIntent().getStringExtra(Constants.EXTRA_PAGE))
                        ? "notifications" : "dashboard";
                NavigationHelper.navigateTo(this, savedRole, savedEmail, page, null, page);
                finishAffinity();
                return;
            }
        }

        binding = ScreenSignInBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        View rootContent = findViewById(android.R.id.content);
        if (rootContent != null) {
            UIUtils.keepClearOfSystemBars(rootContent);
        }

        ArrayAdapter<String> campusRoleAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item,
                new String[]{"Student", "Staff", "Lecturer"});
        campusRoleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.registerCampusRoleSpinner.setAdapter(campusRoleAdapter);

        setupSignInListeners();

        if (savedInstanceState != null) {
            String restoredRole = savedInstanceState.getString(STATE_ROLE);
            boolean restoredRegister = savedInstanceState.getBoolean(STATE_REGISTER, false);
            if (restoredRole != null) {
                openPortal(restoredRole, restoredRegister, false);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (role != null) {
            outState.putString(STATE_ROLE, role);
            outState.putBoolean(STATE_REGISTER, isRegisterMode);
        }
    }

    private void setupSignInListeners() {
        binding.chooseStudent.setOnClickListener(view -> openPortal("student", false, true));
        binding.chooseAdmin.setOnClickListener(view -> openPortal("admin", false, true));

        binding.tabSignIn.setOnClickListener(view -> setRegisterMode(false));
        binding.tabRegister.setOnClickListener(view -> setRegisterMode(true));
        binding.btnSwitchAuthMode.setOnClickListener(view -> setRegisterMode(!isRegisterMode));

        binding.backToRoles.setOnClickListener(view -> {
            role = null;
            isRegisterMode = false;
            binding.roleSelection.setVisibility(View.VISIBLE);
            binding.loginForm.setVisibility(View.GONE);
            binding.loginError.setVisibility(View.GONE);
            binding.passwordInput.setText("");
            binding.registerConfirmPasswordInput.setText("");
            binding.registerAdminCodeInput.setText("");
        });

        binding.signIn.setOnClickListener(view -> submitEmailForm());
        binding.btnGoogleSignIn.setOnClickListener(view -> startGoogleSignIn());
    }

    private void openPortal(String selectedRole, boolean registerMode, boolean prefillEmail) {
        role = selectedRole;
        binding.roleSelection.setVisibility(View.GONE);
        binding.loginForm.setVisibility(View.VISIBLE);
        binding.loginRoleTitle.setText("admin".equals(role) ? "Admin" : "Student / Campus User");
        if (prefillEmail) {
            String lastEmail = uiPrefs.getString("last_email_" + role, "");
            binding.emailInput.setText(lastEmail);
        }
        binding.passwordInput.setText("");
        binding.registerConfirmPasswordInput.setText("");
        binding.registerAdminCodeInput.setText("");
        setRegisterMode(registerMode);
    }

    private void setRegisterMode(boolean register) {
        isRegisterMode = register;
        boolean adminPortal = "admin".equals(role);

        if (register) {
            binding.tabSignIn.setBackground(null);
            binding.tabSignIn.setTextColor(Color.parseColor("#475569"));
            binding.tabRegister.setBackgroundResource(R.drawable.primary_button_background);
            binding.tabRegister.setTextColor(Color.WHITE);
        } else {
            binding.tabSignIn.setBackgroundResource(R.drawable.primary_button_background);
            binding.tabSignIn.setTextColor(Color.WHITE);
            binding.tabRegister.setBackground(null);
            binding.tabRegister.setTextColor(Color.parseColor("#475569"));
        }

        binding.registerFieldsTop.setVisibility(register ? View.VISIBLE : View.GONE);
        binding.registerCampusGroup.setVisibility(register && !adminPortal ? View.VISIBLE : View.GONE);
        binding.registerAdminGroup.setVisibility(register && adminPortal ? View.VISIBLE : View.GONE);
        binding.registerConfirmPasswordInput.setVisibility(register ? View.VISIBLE : View.GONE);

        binding.signIn.setText(register ? "Create Account" : "Sign In");
        binding.btnSwitchAuthMode.setText(register
                ? "Already have an account? Sign In"
                : "Don't have an account? Create Account");

        if (register) {
            binding.loginDemoHint.setText(adminPortal
                    ? "Create an Admin account using the team access code."
                    : "Create a campus account once and sign in with it anytime.");
        } else {
            binding.loginDemoHint.setText(adminPortal
                    ? "Sign in with your Admin account or Google. Demo: admin@um.edu.my"
                    : "Sign in with your account or Google. Demo: student@um.edu.my · RainGuard123!");
        }
        binding.loginError.setVisibility(View.GONE);
    }

    private void submitEmailForm() {
        final String currentRole = role;
        final boolean register = isRegisterMode;
        final String email = AuthPolicy.normalise(binding.emailInput.getText().toString());
        final String password = binding.passwordInput.getText().toString();
        final String confirmPassword = binding.registerConfirmPasswordInput.getText().toString();
        final String displayName = binding.registerNameInput.getText().toString().trim();
        final String matricNo = binding.registerMatricInput.getText().toString().trim();
        final String adminCode = binding.registerAdminCodeInput.getText().toString().trim();
        final UserRole campusRole = selectedCampusRole();

        if (!AuthPolicy.isValidEmail(email)) {
            showLoginError(binding.loginError, "Enter a valid email address.");
            return;
        }

        binding.loginError.setVisibility(View.GONE);
        setAuthBusy(true);

        RainGuardDatabase.databaseExecutor.execute(() -> {
            Result<AuthAccount> result = register
                    ? authService.register(currentRole, displayName, email, password,
                    confirmPassword, campusRole, matricNo, adminCode)
                    : authService.signIn(currentRole, email, password);

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setAuthBusy(false);
                if (result.isSuccess() && result.getData() != null) {
                    completeLogin(result.getData());
                } else {
                    showLoginError(binding.loginError,
                            result.getErrorMessage() != null ? result.getErrorMessage() : "Sign-in failed.");
                }
            });
        });
    }

    private void startGoogleSignIn() {
        binding.loginError.setVisibility(View.GONE);
        GoogleSignInOptions.Builder options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestProfile();

        String webClientId = resolveGoogleWebClientId();
        if (!webClientId.isEmpty()) {
            options.requestIdToken(webClientId);
        }

        GoogleSignInClient client = GoogleSignIn.getClient(this, options.build());
        client.signOut().addOnCompleteListener(this, task -> {
            if (isFinishing() || isDestroyed()) return;
            try {
                startActivityForResult(client.getSignInIntent(), Constants.REQUEST_GOOGLE_SIGN_IN);
            } catch (Exception e) {
                showLoginError(binding.loginError,
                        "Google Sign-In is unavailable on this device. Use email & password above.");
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != Constants.REQUEST_GOOGLE_SIGN_IN) return;

        Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
        try {
            GoogleSignInAccount account = task.getResult(ApiException.class);
            if (account == null || account.getEmail() == null) {
                showLoginError(binding.loginError,
                        "Google did not return an email address. Try another account.");
                return;
            }
            handleGoogleAccount(account.getEmail(), account.getDisplayName(), account.getIdToken(), null);
        } catch (ApiException e) {
            int code = e.getStatusCode();
            if (code == GoogleSignInStatusCodes.SIGN_IN_CANCELLED || code == CommonStatusCodes.CANCELED) {
                return;
            }
            if (code == CommonStatusCodes.DEVELOPER_ERROR) {
                showLoginError(binding.loginError,
                        "Google Sign-In requires registering this build's SHA-1 fingerprint in Firebase Console (see README). Use email & password above.");
            } else if (code == CommonStatusCodes.NETWORK_ERROR) {
                showLoginError(binding.loginError,
                        "Network error during Google Sign-In. Check your connection or use email & password.");
            } else {
                showLoginError(binding.loginError,
                        "Google Sign-In unavailable (code " + code + "). Use email & password above.");
            }
        }
    }

    private void handleGoogleAccount(String googleEmail, String displayName, String idToken, String adminCode) {
        final String currentRole = role;
        final UserRole campusRole = selectedCampusRole();
        setAuthBusy(true);

        RainGuardDatabase.databaseExecutor.execute(() -> {
            Result<AuthAccount> result = authService.signInWithGoogle(
                    currentRole, googleEmail, displayName, idToken, campusRole, adminCode);

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setAuthBusy(false);
                if (result.isSuccess() && result.getData() != null) {
                    completeLogin(result.getData());
                } else if (AuthService.ERROR_ADMIN_CODE_REQUIRED.equals(result.getErrorMessage())) {
                    promptForAdminCode(googleEmail, displayName, idToken);
                } else {
                    showLoginError(binding.loginError,
                            result.getErrorMessage() != null ? result.getErrorMessage() : "Google Sign-In failed.");
                }
            });
        });
    }

    private void promptForAdminCode(String googleEmail, String displayName, String idToken) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = UIUtils.dp(this, 20);
        container.setPadding(pad, UIUtils.dp(this, 8), pad, 0);

        EditText codeInput = new EditText(this);
        codeInput.setHint("Admin access code");
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        codeInput.setSingleLine(true);
        codeInput.setBackgroundResource(R.drawable.input_field_background);
        int hPad = UIUtils.dp(this, 12);
        codeInput.setPadding(hPad, UIUtils.dp(this, 12), hPad, UIUtils.dp(this, 12));
        container.addView(codeInput);

        new AlertDialog.Builder(this)
                .setTitle("Admin Verification")
                .setMessage("Enter the team Admin access code to enable Admin access for " + googleEmail + ".")
                .setView(container)
                .setPositiveButton("Verify", (dialog, which) -> {
                    String entered = codeInput.getText().toString().trim();
                    if (entered.isEmpty()) {
                        showLoginError(binding.loginError, "Admin access code is required.");
                        return;
                    }
                    handleGoogleAccount(googleEmail, displayName, idToken, entered);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void completeLogin(AuthAccount account) {
        String portal = account.portalRole();
        preferences.edit()
                .putBoolean("remember", true)
                .putString("role", portal)
                .putString("email", account.email)
                .apply();
        uiPrefs.edit()
                .putString("last_email_" + portal, account.email)
                .apply();

        String page = "notifications".equals(getIntent().getStringExtra(Constants.EXTRA_PAGE))
                ? "notifications" : "dashboard";
        NavigationHelper.navigateTo(this, portal, account.email, page, null, page);
        finishAffinity();
    }

    private UserRole selectedCampusRole() {
        int position = binding.registerCampusRoleSpinner.getSelectedItemPosition();
        if (position == 1) return UserRole.STAFF;
        if (position == 2) return UserRole.LECTURER;
        return UserRole.STUDENT;
    }

    private String resolveGoogleWebClientId() {
        String fromBuild = BuildConfig.GOOGLE_WEB_CLIENT_ID;
        if (fromBuild != null && !fromBuild.trim().isEmpty() && !fromBuild.contains("YOUR-")) {
            return fromBuild.trim();
        }
        CloudConfig config = CloudConfig.load(this);
        return config.hasGoogleWebClientId() ? config.googleWebClientId : "";
    }

    private void setAuthBusy(boolean busy) {
        binding.signIn.setEnabled(!busy);
        binding.btnGoogleSignIn.setEnabled(!busy);
        binding.tabSignIn.setEnabled(!busy);
        binding.tabRegister.setEnabled(!busy);
        binding.signIn.setAlpha(busy ? 0.6f : 1f);
        binding.btnGoogleSignIn.setAlpha(busy ? 0.6f : 1f);
    }

    private void showLoginError(TextView errorView, String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }
}
