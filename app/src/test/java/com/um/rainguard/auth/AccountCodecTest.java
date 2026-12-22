package com.um.rainguard.auth;

import com.um.rainguard.data.model.UserRole;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class AccountCodecTest {

    @Test
    public void encodesAndDecodesSpecialCharactersAndNullMatric() {
        AuthAccount original = new AuthAccount(
                "alice+um@gmail.com",
                "Alice Tan & Co. = Test",
                UserRole.LECTURER,
                null,
                "0123456789abcdef0123456789abcdef",
                "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
                AuthAccount.PROVIDER_LOCAL,
                1734864000000L
        );

        String encoded = AccountCodec.encode(original);
        AuthAccount decoded = AccountCodec.decode(encoded);
        assertNotNull(decoded);
        assertEquals(original.email, decoded.email);
        assertEquals(original.displayName, decoded.displayName);
        assertEquals(original.userRole, decoded.userRole);
        assertNull(decoded.matricNo);
        assertEquals(original.passwordSalt, decoded.passwordSalt);
        assertEquals(original.passwordHash, decoded.passwordHash);
        assertEquals(original.provider, decoded.provider);
        assertEquals(original.createdAt, decoded.createdAt);
    }

    @Test
    public void decodeReturnsNullForBlankOrBrokenInput() {
        assertNull(AccountCodec.decode(null));
        assertNull(AccountCodec.decode(""));
        assertNull(AccountCodec.decode("displayName=NoEmail"));
    }
}
