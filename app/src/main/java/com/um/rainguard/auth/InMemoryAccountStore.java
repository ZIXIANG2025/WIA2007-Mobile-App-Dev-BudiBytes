package com.um.rainguard.auth;

import com.um.rainguard.utils.AuthPolicy;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Pure-Java in-memory {@link AccountStore} for JVM unit tests. */
public final class InMemoryAccountStore implements AccountStore {
    private final Map<String, AuthAccount> accounts = new ConcurrentHashMap<>();

    public InMemoryAccountStore(boolean seedDemo) {
        if (seedDemo) {
            AuthService.seedDemoAccounts(this);
        }
    }

    @Override
    public AuthAccount findByEmail(String email) {
        String key = AuthPolicy.normalise(email);
        return key.isEmpty() ? null : accounts.get(key);
    }

    @Override
    public void save(AuthAccount account) {
        if (account == null || account.email.isEmpty()) return;
        accounts.put(AuthPolicy.normalise(account.email), account);
    }
}
