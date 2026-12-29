package io.github.shahzebfaisal5649.loginmate.core;

import java.security.SecureRandom;

/** Random passwords without look-alike characters. */
public final class PasswordGenerator {
    private static final String[] SETS = {
            "abcdefghijkmnpqrstuvwxyz", "ABCDEFGHJKLMNPQRSTUVWXYZ", "23456789", "!#$%&*+-=?@"};
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordGenerator() {}

    public static String generate(int length) {
        if (length < SETS.length) {
            throw new IllegalArgumentException("Too short");
        }
        String all = String.join("", SETS);
        char[] out = new char[length];
        for (int i = 0; i < length; i++) {
            String from = i < SETS.length ? SETS[i] : all;
            out[i] = from.charAt(RANDOM.nextInt(from.length()));
        }
        for (int i = length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char swap = out[i];
            out[i] = out[j];
            out[j] = swap;
        }
        return new String(out);
    }
}
