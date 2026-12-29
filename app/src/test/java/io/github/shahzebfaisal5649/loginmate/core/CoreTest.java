package io.github.shahzebfaisal5649.loginmate.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

public class CoreTest {

    private static String hex(byte[] data) {
        StringBuilder out = new StringBuilder();
        for (byte b : data) {
            out.append(String.format("%02x", b & 0xff));
        }
        return out.toString();
    }

    @Test
    public void pbkdf2MatchesPublishedVector() {
        byte[] out = Crypto.pbkdf2("password".toCharArray(), "salt".getBytes(StandardCharsets.UTF_8), 1);
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", hex(out));
    }

    @Test
    public void encryptionRoundTripsAndChecksContext() throws GeneralSecurityException {
        byte[] key = Crypto.randomBytes(32);
        byte[] sealed = Crypto.encrypt(key, new byte[] {1, 2, 3}, "a");
        assertArrayEquals(new byte[] {1, 2, 3}, Crypto.decrypt(key, sealed, "a"));
        try {
            Crypto.decrypt(key, sealed, "b");
            fail("A different context must not decrypt");
        } catch (GeneralSecurityException expected) {
            // Expected.
        }
    }

    @Test
    public void credentialsUnlockOnlyWithTheRightPassword() {
        byte[] dataKey = Crypto.randomBytes(32);
        Credentials stored = Credentials.create("correct horse 1".toCharArray(), dataKey, 1000);
        assertArrayEquals(dataKey, stored.unlock("correct horse 1".toCharArray()));
        assertNull(stored.unlock("correct horse 2".toCharArray()));
    }

    @Test
    public void samePasswordGivesDifferentStoredValues() {
        byte[] dataKey = Crypto.randomBytes(32);
        Credentials a = Credentials.create("correct horse 1".toCharArray(), dataKey, 1000);
        Credentials b = Credentials.create("correct horse 1".toCharArray(), dataKey, 1000);
        assertFalse(hex(a.salt).equals(hex(b.salt)));
        assertFalse(hex(a.verifier).equals(hex(b.verifier)));
    }

    @Test
    public void usernameEmailAndPhoneRules() {
        assertNull(Validator.username("sam_01"));
        assertNotNull(Validator.username("ab"));
        assertNotNull(Validator.username("has space"));
        assertNull(Validator.email("sam@example.com"));
        assertNotNull(Validator.email("sam@example"));
        assertNotNull(Validator.email("@example.com"));
        assertNull(Validator.phone(""));
        assertNull(Validator.phone("+92 300-1234567"));
        assertNotNull(Validator.phone("12ab"));
    }

    @Test
    public void passwordRules() {
        assertNull(Validator.password("blue-kettle-42", "sam"));
        assertNotNull(Validator.password("short1", "sam"));
        assertNotNull(Validator.password("password123", "sam"));
        assertNotNull(Validator.password("onlyletters", "sam"));
        assertNotNull(Validator.password("xxSAMMY2024", "sammy"));
        assertEquals(0, Validator.strength(""));
        assertEquals(1, Validator.strength("aaaaaaaaaaaa"));
        assertEquals(4, Validator.strength("Blue-kettle-42-river"));
    }

    @Test
    public void lockoutDoublesAndIsCapped() {
        assertEquals(0, LockoutPolicy.delayAfter(4));
        assertEquals(30_000, LockoutPolicy.delayAfter(5));
        assertEquals(60_000, LockoutPolicy.delayAfter(6));
        assertEquals(900_000, LockoutPolicy.delayAfter(50));
        assertEquals(0, LockoutPolicy.remaining(1_000, 2_000));
        assertEquals(900_000, LockoutPolicy.remaining(Long.MAX_VALUE / 2, 0));
    }

    @Test
    public void autoLock() {
        assertFalse(AutoLock.expired(-1, 100_000, 0));
        assertFalse(AutoLock.expired(1_000, 20_000, 30_000));
        assertTrue(AutoLock.expired(1_000, 31_000, 30_000));
    }

    @Test
    public void generatedPasswordsPassTheRules() {
        for (int i = 0; i < 50; i++) {
            String value = PasswordGenerator.generate(16);
            assertEquals(16, value.length());
            assertNull(Validator.password(value, ""));
        }
    }
}
