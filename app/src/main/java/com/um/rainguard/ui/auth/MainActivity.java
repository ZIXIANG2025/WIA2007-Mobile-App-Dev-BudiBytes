package com.um.rainguard.ui.auth;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.um.rainguard.databinding.ScreenSignInBinding;
import com.um.rainguard.utils.AuthPolicy;
import com.um.rainguard.utils.Constants;
import com.um.rainguard.utils.NavigationHelper;

import java.util.Locale;

public class MainActivity extends Activity {
    private ScreenSignInBinding binding;
    private SharedPreferences preferences;
    private String role;
    private String userEmail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Constants.BG);
        getWindow().setNavigationBarColor(Constants.BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        preferences = getSharedPreferences(Constants.PREFERENCES, MODE_PRIVATE);
        if (preferences.getBoolean("remember", false)) {
            String savedRole = preferences.getString("role", null);
            String savedEmail = preferences.getString("email", null);
            if (AuthPolicy.isValidSession(savedRole, savedEmail)
                    && android.util.Patterns.EMAIL_ADDRESS.matcher(savedEmail).matches()) {
                NavigationHelper.navigateTo(this, savedRole, savedEmail, "dashboard", null, "dashboard");
                finish();
                return;
            }
        }

        binding = ScreenSignInBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        View rootContent = findViewById(android.R.id.content);
        if (rootContent != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootContent, (v, insets) -> {
                Insets statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars());
                v.setPadding(0, statusBarInsets.top, 0, 0);
                return insets;
            });
        }

        setupSignInListeners();
    }

    private void setupSignInListeners() {
        View.OnClickListener chooseRoleListener = view -> {
            role = view.getId() == binding.chooseAdmin.getId() ? "admin" : "student";
            binding.roleSelection.setVisibility(View.GONE);
            binding.loginForm.setVisibility(View.VISIBLE);
            binding.loginRoleTitle.setText("admin".equals(role) ? "Admin" : "Student");
            binding.loginDemoHint.setText("admin".equals(role)
                    ? "Admin accounts only (admin@um.edu.my)."
                    : "Demo: student@um.edu.my · Password: RainGuard123!");
            binding.emailInput.setText("admin".equals(role) ? "admin@um.edu.my" : "student@um.edu.my");
            binding.passwordInput.setText("");
            binding.loginError.setVisibility(View.GONE);
        };

        binding.chooseStudent.setOnClickListener(chooseRoleListener);
        binding.chooseAdmin.setOnClickListener(chooseRoleListener);

        binding.backToRoles.setOnClickListener(view -> {
            role = null;
            binding.roleSelection.setVisibility(View.VISIBLE);
            binding.loginForm.setVisibility(View.GONE);
            binding.loginError.setVisibility(View.GONE);
            binding.passwordInput.setText("");
        });

        binding.signIn.setOnClickListener(view -> {
            String enteredEmail = AuthPolicy.normalise(binding.emailInput.getText().toString());
            String enteredPassword = binding.passwordInput.getText().toString();

            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(enteredEmail).matches()) {
                showLoginError(binding.loginError, "Enter a valid email address.");
                return;
            }

            String loginError = AuthPolicy.validateLogin(role, enteredEmail, enteredPassword);
            if (loginError != null) {
                showLoginError(binding.loginError, loginError);
            } else {
                userEmail = enteredEmail;
                preferences.edit()
                        .putBoolean("remember", true)
                        .putString("role", role)
                        .putString("email", userEmail)
                        .apply();

                NavigationHelper.navigateTo(this, role, userEmail, "dashboard", null, "dashboard");
                finish();
            }
        });
    }

    private void showLoginError(TextView errorView, String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }
}
