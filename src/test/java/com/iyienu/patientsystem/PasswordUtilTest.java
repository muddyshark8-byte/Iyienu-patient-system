package com.iyienu.patientsystem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class PasswordUtilTest {

    @Test void correctPasswordVerifies() {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash("maple harbor quartz 42", salt);
        assertTrue(PasswordUtil.verify("maple harbor quartz 42", salt, hash));
    }
    @Test void wrongPasswordFails() {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash("maple harbor quartz 42", salt);
        assertFalse(PasswordUtil.verify("maple harbor quartz 43", salt, hash));
    }
    @Test void saltsAreRandomAndSixteenBytes() {
        String a = PasswordUtil.generateSalt();
        String b = PasswordUtil.generateSalt();
        assertNotEquals(a, b);
        assertEquals(16, Base64.getDecoder().decode(a).length);
    }
    @Test void sameInputsGiveTheSameHash() {
        String salt = PasswordUtil.generateSalt();
        assertEquals(PasswordUtil.hash("kT7mQ2vXp9Lw", salt), PasswordUtil.hash("kT7mQ2vXp9Lw", salt));
    }
    @Test void differentSaltsGiveDifferentHashes() {
        assertNotEquals(PasswordUtil.hash("kT7mQ2vXp9Lw", PasswordUtil.generateSalt()),
                        PasswordUtil.hash("kT7mQ2vXp9Lw", PasswordUtil.generateSalt()));
    }
}