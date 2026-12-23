package com.iyienu.patientsystem;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test void rejectsShortPasswords() { assertNotNull(PasswordPolicy.problem("short1", null)); }
    @Test void rejectsNull() { assertNotNull(PasswordPolicy.problem(null, null)); }
    @Test void rejectsCommonPasswords() {
        assertNotNull(PasswordPolicy.problem("password123", null));
        assertNotNull(PasswordPolicy.problem("Hospital2026!", null));
        assertNotNull(PasswordPolicy.problem("Iyienu12345", null));
    }
    @Test void rejectsDigitsOnly() { assertNotNull(PasswordPolicy.problem("1234567890", null)); }
    @Test void rejectsRepeatedCharacters() { assertNotNull(PasswordPolicy.problem("aaaaaaaaaaaa", null)); }
    @Test void rejectsUsernameInside() { assertNotNull(PasswordPolicy.problem("mysolomon2026!", "solomon")); }
    @Test void acceptsPassphrase() { assertNull(PasswordPolicy.problem("maple harbor quartz 42", null)); }
    @Test void acceptsRandomPassword() { assertNull(PasswordPolicy.problem("kT7mQ2vXp9Lw", "solomon")); }
}