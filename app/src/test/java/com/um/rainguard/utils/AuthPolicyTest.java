package com.um.rainguard.utils;

import com.um.rainguard.data.model.UserRole;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AuthPolicyTest {

    @Test
    public void validateLoginChecksRoleAllowListAndSeparatePasswords() {
        assertEquals("Choose a role first.",
                AuthPolicy.validateLogin(null, "student@um.edu.my", AuthPolicy.STUDENT_PASSWORD));
        assertEquals("This email is not an admin account.",
                AuthPolicy.validateLogin("admin", "student@um.edu.my", AuthPolicy.ADMIN_PASSWORD));
        assertEquals("Incorrect admin password.",
                AuthPolicy.validateLogin("admin", "admin@um.edu.my", AuthPolicy.STUDENT_PASSWORD));
        assertNull(AuthPolicy.validateLogin("admin", " Admin@UM.edu.my ", AuthPolicy.ADMIN_PASSWORD));

        assertEquals("Use Admin sign-in for this account.",
                AuthPolicy.validateLogin("student", "admin@um.edu.my", AuthPolicy.STUDENT_PASSWORD));
        assertEquals("Incorrect password.",
                AuthPolicy.validateLogin("student", "student@um.edu.my", "wrong"));
        assertNull(AuthPolicy.validateLogin("student", "student@um.edu.my", AuthPolicy.STUDENT_PASSWORD));
    }

    @Test
    public void isValidSessionMatchesRoleAndAllowList() {
        assertTrue(AuthPolicy.isValidSession("admin", "admin@um.edu.my"));
        assertTrue(AuthPolicy.isValidSession("admin", " ADMIN@UM.EDU.MY "));
        assertFalse(AuthPolicy.isValidSession("admin", "student@um.edu.my"));
        assertFalse(AuthPolicy.isValidSession("student", "admin@um.edu.my"));
        assertTrue(AuthPolicy.isValidSession("student", "student@um.edu.my"));
        assertFalse(AuthPolicy.isValidSession("student", "   "));
        assertFalse(AuthPolicy.isValidSession(null, "student@um.edu.my"));
        assertNotNull(AuthPolicy.validateLogin("other", "student@um.edu.my", AuthPolicy.STUDENT_PASSWORD));
    }

    @Test
    public void roleForNewUserNeverGrantsAdminToNonAllowListedEmail() {
        assertEquals(UserRole.ADMIN, AuthPolicy.roleForNewUser("admin", "admin@um.edu.my"));
        assertEquals(UserRole.STUDENT, AuthPolicy.roleForNewUser("admin", "student@um.edu.my"));
        assertEquals(UserRole.STUDENT, AuthPolicy.roleForNewUser("student", "admin@um.edu.my"));
        assertEquals(UserRole.STUDENT, AuthPolicy.roleForNewUser("student", "student@um.edu.my"));
    }

    @Test
    public void isValidEmailChecksBasicFormat() {
        assertTrue(AuthPolicy.isValidEmail("student@um.edu.my"));
        assertTrue(AuthPolicy.isValidEmail("  user+test@gmail.com  "));
        assertFalse(AuthPolicy.isValidEmail(null));
        assertFalse(AuthPolicy.isValidEmail(""));
        assertFalse(AuthPolicy.isValidEmail("not-an-email"));
        assertFalse(AuthPolicy.isValidEmail("user@localhost"));
    }
}
