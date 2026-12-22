package com.um.rainguard.auth;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class PasswordHasherTest {

    @Test
    public void hashAndVerifyRoundTripWithUniqueSalts() {
        String salt1 = PasswordHasher.generateSaltHex();
        String salt2 = PasswordHasher.generateSaltHex();
        assertEquals(32, salt1.length());
        assertNotEquals(salt1, salt2);

        String hash1 = PasswordHasher.hashHex("MySecret123!", salt1);
        String hash2 = PasswordHasher.hashHex("MySecret123!", salt2);
        assertEquals(64, hash1.length());
        assertNotEquals(hash1, hash2);

        assertTrue(PasswordHasher.verify("MySecret123!", salt1, hash1));
        assertTrue(PasswordHasher.verify("MySecret123!", salt2, hash2));
        assertFalse(PasswordHasher.verify("WrongPassword!", salt1, hash1));
        assertFalse(PasswordHasher.verify("MySecret123!", salt1, hash2));
        assertFalse(PasswordHasher.verify("", salt1, hash1));
        assertFalse(PasswordHasher.verify("MySecret123!", "zz", hash1));
        assertFalse(PasswordHasher.verify("MySecret123!", salt1, "not-hex"));
    }
}
