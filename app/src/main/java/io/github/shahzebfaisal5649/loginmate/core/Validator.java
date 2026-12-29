package io.github.shahzebfaisal5649.loginmate.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Input rules. Each check returns null when the value is acceptable, otherwise a message. */
public final class Validator {
    public static final int MIN_PASSWORD = 8;
    public static final int MAX_PASSWORD = 128;

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,24}");
    private static final Pattern EMAIL = Pattern.compile(
            "[A-Za-z0-9._%+-]+@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("\\+?[0-9]{7,15}");
    private static final Set<String> COMMON = new HashSet<>(Arrays.asList(
            "password", "password1", "password12", "password123", "passw0rd", "12345678", "123456789",
            "1234567890", "qwerty123", "qwertyuiop", "11111111", "iloveyou", "abc12345", "letmein1",
            "admin123", "welcome1"));

    private Validator() {}

    public static String username(String value) {
        return USERNAME.matcher(value).matches() ? null
                : "3 to 24 letters, numbers, dots, dashes or underscores";
    }

    public static String email(String value) {
        return value.length() <= 254 && EMAIL.matcher(value).matches() ? null : "Enter a valid email address";
    }

    /** Phone is optional. Spaces, dashes and brackets are ignored. */
    public static String phone(String value) {
        if (value.isEmpty()) {
            return null;
        }
        return PHONE.matcher(value.replaceAll("[\\s()-]", "")).matches() ? null
                : "Enter 7 to 15 digits, with an optional + at the start";
    }

    public static String password(String value, String username) {
        if (value.length() < MIN_PASSWORD) {
            return "Use at least " + MIN_PASSWORD + " characters";
        }
        if (value.length() > MAX_PASSWORD) {
            return "Use at most " + MAX_PASSWORD + " characters";
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (COMMON.contains(lower)) {
            return "That password is too common";
        }
        if (username.length() >= 3 && lower.contains(username.toLowerCase(Locale.ROOT))) {
            return "Do not put your username in the password";
        }
        boolean letter = false;
        boolean other = false;
        for (int i = 0; i < value.length(); i++) {
            if (Character.isLetter(value.charAt(i))) {
                letter = true;
            } else {
                other = true;
            }
        }
        return letter && other ? null : "Mix letters with numbers or symbols";
    }

    /** A rough guide from 0 (empty) to 4 (strong), based on length and variety. */
    public static int strength(String value) {
        if (value.isEmpty()) {
            return 0;
        }
        if (value.length() < MIN_PASSWORD || COMMON.contains(value.toLowerCase(Locale.ROOT))
                || value.chars().distinct().count() < 5) {
            return 1;
        }
        int kinds = 0;
        if (value.matches("(?s).*[a-z].*")) {
            kinds++;
        }
        if (value.matches("(?s).*[A-Z].*")) {
            kinds++;
        }
        if (value.matches("(?s).*[0-9].*")) {
            kinds++;
        }
        if (value.matches("(?s).*[^A-Za-z0-9].*")) {
            kinds++;
        }
        int score = 1;
        if (value.length() >= 12) {
            score++;
        }
        if (value.length() >= 16) {
            score++;
        }
        if (kinds >= 3) {
            score++;
        }
        return Math.min(score, 4);
    }
}
