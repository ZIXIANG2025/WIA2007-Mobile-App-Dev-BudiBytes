package com.um.rainguard.auth;

import android.content.Context;
import android.content.SharedPreferences;

import com.um.rainguard.utils.AuthPolicy;
import com.um.rainguard.utils.Constants;

/**
 * {@link SharedPreferences}-backed persistent store for registered user accounts.
 * Stored in {@link Constants#AUTH_ACCOUNTS_PREFS} so signing out (which clears
 * {@link Constants#PREFERENCES}) never deletes registered accounts.
 */
public final class PrefsAccountStore implements AccountStore {
    private static final String KEY_PREFIX = "acct:";
    private static final String KEY_DEMO_SEEDED = "__demo_seeded_v1";

    private static volatile PrefsAccountStore instance;

    private final SharedPreferences prefs;

    public PrefsAccountStore(SharedPreferences prefs) {
        this.prefs = prefs;
        seedDemoIfNeeded();
    }

    public static PrefsAccountStore getInstance(Context context) {
        if (instance == null) {
            synchronized (PrefsAccountStore.class) {
                if (instance == null) {
                    SharedPreferences sp = context.getApplicationContext()
                            .getSharedPreferences(Constants.AUTH_ACCOUNTS_PREFS, Context.MODE_PRIVATE);
                    instance = new PrefsAccountStore(sp);
                }
            }
        }
        return instance;
    }

    private void seedDemoIfNeeded() {
        if (prefs.getBoolean(KEY_DEMO_SEEDED, false)) {
            return;
        }
        synchronized (this) {
            if (prefs.getBoolean(KEY_DEMO_SEEDED, false)) {
                return;
            }
            AuthService.seedDemoAccounts(this);
            prefs.edit().putBoolean(KEY_DEMO_SEEDED, true).apply();
        }
    }

    @Override
    public AuthAccount findByEmail(String email) {
        String normalised = AuthPolicy.normalise(email);
        if (normalised.isEmpty()) return null;
        String encoded = prefs.getString(KEY_PREFIX + normalised, null);
        return AccountCodec.decode(encoded);
    }

    @Override
    public void save(AuthAccount account) {
        if (account == null || account.email.isEmpty()) return;
        String key = KEY_PREFIX + AuthPolicy.normalise(account.email);
        prefs.edit().putString(key, AccountCodec.encode(account)).commit();
    }
}
