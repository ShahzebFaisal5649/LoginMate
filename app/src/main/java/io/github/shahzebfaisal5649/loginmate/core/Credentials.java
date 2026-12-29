package io.github.shahzebfaisal5649.loginmate.core;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * What is stored for a password: a random salt, the iteration count, a verifier and the
 * account's data key sealed under a key derived from the password. The password is never stored.
 */
public final class Credentials {
    public static final int DEFAULT_ITERATIONS = 310_000;
    private static final String KEY_CONTEXT = "data-key";

    public final byte[] salt;
    public final int iterations;
    public final byte[] verifier;
    public final byte[] wrappedKey;

    public Credentials(byte[] salt, int iterations, byte[] verifier, byte[] wrappedKey) {
        this.salt = salt;
        this.iterations = iterations;
        this.verifier = verifier;
        this.wrappedKey = wrappedKey;
    }

    public static Credentials create(char[] password, byte[] dataKey, int iterations) {
        byte[] salt = Crypto.randomBytes(16);
        byte[] master = Crypto.pbkdf2(password, salt, iterations);
        try {
            return new Credentials(salt, iterations, Crypto.hmac(master, "verify"),
                    Crypto.encrypt(Crypto.hmac(master, "wrap"), dataKey, KEY_CONTEXT));
        } finally {
            Arrays.fill(master, (byte) 0);
        }
    }

    /** Returns the data key, or null when the password is wrong. */
    public byte[] unlock(char[] password) {
        byte[] master = Crypto.pbkdf2(password, salt, iterations);
        try {
            if (!MessageDigest.isEqual(verifier, Crypto.hmac(master, "verify"))) {
                return null;
            }
            return Crypto.decrypt(Crypto.hmac(master, "wrap"), wrappedKey, KEY_CONTEXT);
        } catch (GeneralSecurityException e) {
            return null;
        } finally {
            Arrays.fill(master, (byte) 0);
        }
    }
}
