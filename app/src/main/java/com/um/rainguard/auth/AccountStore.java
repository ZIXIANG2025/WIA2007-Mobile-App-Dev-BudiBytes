package com.um.rainguard.auth;

/** Persistence abstraction for registered user accounts. */
public interface AccountStore {
    AuthAccount findByEmail(String email);

    void save(AuthAccount account);
}
