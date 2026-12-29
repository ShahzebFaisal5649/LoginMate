package io.github.shahzebfaisal5649.loginmate;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The account's data key is sealed with an Android Keystore key that only works after a
 * fingerprint (or other strong biometric) check, so the check cannot be skipped in code.
 */
final class Fingerprint {
    private static final String STORE = "AndroidKeyStore";
    private static final int IV_BYTES = 12;

    interface Result {
        void done(byte[] value);

        /** message is null when the person cancelled; invalid means the stored key is unusable. */
        void failed(CharSequence message, boolean invalid);
    }

    private Fingerprint() {}

    static boolean available(Context context) {
        return BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private static String alias(long accountId) {
        return "loginmate-fingerprint-" + accountId;
    }

    static void delete(long accountId) {
        try {
            KeyStore store = keyStore();
            store.deleteEntry(alias(accountId));
        } catch (GeneralSecurityException | IOException ignored) {
            // Nothing to remove.
        }
    }

    private static KeyStore keyStore() throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance(STORE);
        store.load(null);
        return store;
    }

    /** Asks for a fingerprint and returns the data key sealed for storage. */
    static void seal(FragmentActivity activity, long accountId, byte[] dataKey, Result result) {
        try {
            delete(accountId);
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE);
            generator.init(new KeyGenParameterSpec.Builder(alias(accountId),
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setUserAuthenticationRequired(true)
                    .setInvalidatedByBiometricEnrollment(true)
                    .build());
            SecretKey key = generator.generateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            prompt(activity, activity.getString(R.string.fingerprint_turn_on), cipher, result, ready -> {
                byte[] sealed = ready.doFinal(dataKey);
                byte[] iv = ready.getIV();
                byte[] blob = Arrays.copyOf(iv, iv.length + sealed.length);
                System.arraycopy(sealed, 0, blob, iv.length, sealed.length);
                return blob;
            });
        } catch (GeneralSecurityException e) {
            result.failed(activity.getString(R.string.fingerprint_unavailable), false);
        }
    }

    /** Asks for a fingerprint and returns the data key. */
    static void open(FragmentActivity activity, long accountId, byte[] blob, Result result) {
        try {
            SecretKey key = (SecretKey) keyStore().getKey(alias(accountId), null);
            if (key == null) {
                result.failed(activity.getString(R.string.fingerprint_changed), true);
                return;
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, blob, 0, IV_BYTES));
            prompt(activity, activity.getString(R.string.fingerprint_sign_in), cipher, result,
                    ready -> ready.doFinal(blob, IV_BYTES, blob.length - IV_BYTES));
        } catch (KeyPermanentlyInvalidatedException e) {
            result.failed(activity.getString(R.string.fingerprint_changed), true);
        } catch (GeneralSecurityException | IOException e) {
            result.failed(activity.getString(R.string.fingerprint_unavailable), false);
        }
    }

    private interface Step {
        byte[] apply(Cipher cipher) throws GeneralSecurityException;
    }

    private static void prompt(FragmentActivity activity, String title, Cipher cipher, Result result, Step step) {
        BiometricPrompt prompt = new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult auth) {
                        BiometricPrompt.CryptoObject crypto = auth.getCryptoObject();
                        if (crypto == null || crypto.getCipher() == null) {
                            result.failed(activity.getString(R.string.fingerprint_unavailable), false);
                            return;
                        }
                        try {
                            result.done(step.apply(crypto.getCipher()));
                        } catch (GeneralSecurityException e) {
                            result.failed(activity.getString(R.string.fingerprint_unavailable), false);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, @NonNull CharSequence message) {
                        boolean cancelled = code == BiometricPrompt.ERROR_USER_CANCELED
                                || code == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                                || code == BiometricPrompt.ERROR_CANCELED;
                        result.failed(cancelled ? null : message, false);
                    }
                });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setNegativeButtonText(activity.getString(R.string.cancel))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build();
        prompt.authenticate(info, new BiometricPrompt.CryptoObject(cipher));
    }
}
