package com.iyienu.patientsystem;

import java.util.HashSet;
import java.util.Set;

public final class PasswordPolicy {

    private static final Set<String> WORDS = Set.of("password", "passw0rd", "qwertyuiop", "qwertyuiopasdf", "iloveyou",
        "welcome", "letmein", "administrator", "admin", "hospital", "iyienu", "uonth", "changeme", "abcdefghij", "monkey", "football");

    private PasswordPolicy() {}

    /** Returns a message describing the problem, or null if the password is acceptable. */
    public static String problem(String pw, String username) {
        if (pw == null || pw.length() < 10) return "The password must be at least 10 characters.";
        if (pw.length() > 128) return "The password is too long (128 characters at most).";
        String lower = pw.toLowerCase();
        Set<Character> distinct = new HashSet<>();
        for (char c : lower.toCharArray()) distinct.add(c);
        if (distinct.size() < 5) return "Use a wider mix of characters.";
        if (lower.chars().allMatch(Character::isDigit)) return "Add letters as well as numbers.";
        String base = lower.replaceAll("[^a-z]+$", "").replaceAll("^[^a-z]+", "");
        if (WORDS.contains(base)) return "That password is too common. Choose something less guessable.";
        if (username != null && username.trim().length() >= 3 && lower.contains(username.trim().toLowerCase())) {
            return "The password must not contain the username.";
        }
        return null;
    }
}