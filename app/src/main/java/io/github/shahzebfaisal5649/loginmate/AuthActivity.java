package io.github.shahzebfaisal5649.loginmate;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.transition.TransitionManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Arrays;

import io.github.shahzebfaisal5649.loginmate.core.PasswordGenerator;
import io.github.shahzebfaisal5649.loginmate.core.Validator;
import io.github.shahzebfaisal5649.loginmate.data.AccountRepository;
import io.github.shahzebfaisal5649.loginmate.data.Models;

/** Sign in and account creation. */
public class AuthActivity extends BaseActivity {
    private boolean creating;
    private boolean busy;

    private TextInputLayout username;
    private TextInputLayout email;
    private TextInputLayout password;
    private TextInputLayout confirm;
    private MaterialButton submit;
    private MaterialButton fingerprint;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);
        applyInsets(findViewById(R.id.root));

        username = findViewById(R.id.username);
        email = findViewById(R.id.email);
        password = findViewById(R.id.password);
        confirm = findViewById(R.id.confirm);
        submit = findViewById(R.id.submit);
        fingerprint = findViewById(R.id.fingerprint);

        LinearProgressIndicator bar = findViewById(R.id.strength_bar);
        TextView label = findViewById(R.id.strength_label);
        Forms.watch(username, value -> showFingerprintIfSetUp());
        Forms.watch(email, value -> {});
        Forms.watch(password, value -> Forms.showStrength(value, bar, label));
        Forms.watch(confirm, value -> {});

        submit.setOnClickListener(v -> submit());
        fingerprint.setOnClickListener(v -> signInWithFingerprint());
        findViewById(R.id.suggest).setOnClickListener(v -> suggestPassword());
        findViewById(R.id.switch_mode).setOnClickListener(v -> {
            if (!busy) {
                TransitionManager.beginDelayedTransition((ViewGroup) findViewById(R.id.form));
                showMode(!creating);
            }
        });
        for (TextInputLayout field : new TextInputLayout[] {password, confirm}) {
            EditText input = field.getEditText();
            if (input != null) {
                input.setOnEditorActionListener((v, action, event) -> {
                    if (action == EditorInfo.IME_ACTION_DONE) {
                        submit();
                        return true;
                    }
                    return false;
                });
            }
        }

        if (savedInstanceState == null) {
            Forms.set(username, app().prefs().getString("last_user", ""));
        }
        showMode(savedInstanceState != null && savedInstanceState.getBoolean("creating"));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("creating", creating);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (Session.isOpen()) {
            goHome();
        } else {
            showFingerprintIfSetUp();
        }
    }

    private void showMode(boolean create) {
        creating = create;
        int extra = create ? View.VISIBLE : View.GONE;
        for (int id : new int[] {R.id.email, R.id.strength_row, R.id.suggest, R.id.confirm, R.id.no_recovery}) {
            findViewById(id).setVisibility(extra);
        }
        ((TextView) findViewById(R.id.heading)).setText(create ? R.string.create_heading : R.string.sign_in_heading);
        submit.setText(create ? R.string.create_account : R.string.sign_in);
        ((MaterialButton) findViewById(R.id.switch_mode))
                .setText(create ? R.string.have_account : R.string.need_account);
        EditText input = password.getEditText();
        if (input != null) {
            input.setImeOptions(create ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE);
        }
        password.setError(null);
        showFingerprintIfSetUp();
    }

    private void showFingerprintIfSetUp() {
        Models.Account account = creating ? null
                : app().repository().accountByName(Forms.text(username).trim());
        boolean show = account != null && account.fingerprintBlob != null && Fingerprint.available(this);
        fingerprint.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void suggestPassword() {
        String suggestion = PasswordGenerator.generate(16);
        Forms.set(password, suggestion);
        Forms.set(confirm, suggestion);
        EditText input = password.getEditText();
        if (input != null) {
            input.setTransformationMethod(HideReturnsTransformationMethod.getInstance());
        }
        message(getString(R.string.suggested_hint));
    }

    private void submit() {
        if (busy) {
            return;
        }
        String name = Forms.text(username).trim();
        String secret = Forms.text(password);
        if (creating) {
            register(name, secret);
        } else {
            signIn(name, secret);
        }
    }

    private void register(String name, String secret) {
        String address = Forms.text(email).trim();
        boolean valid = Forms.check(username, Validator.username(name));
        valid &= Forms.check(email, Validator.email(address));
        valid &= Forms.check(password, Validator.password(secret, name));
        valid &= Forms.check(confirm,
                secret.equals(Forms.text(confirm)) ? null : getString(R.string.mismatch));
        if (!valid) {
            Forms.shake(submit);
            return;
        }
        setBusy(true);
        AccountRepository repository = app().repository();
        char[] chars = secret.toCharArray();
        app().run(() -> {
            long id = repository.register(name, address, chars);
            AccountRepository.SignIn result = id < 0 ? null : repository.signIn(name, chars);
            Arrays.fill(chars, '\0');
            return result;
        }, result -> {
            setBusy(false);
            if (result == null) {
                Forms.check(username, getString(R.string.username_taken));
                Forms.shake(username);
            } else {
                finishSignIn(name, result.accountId, result.dataKey);
            }
        });
    }

    private void signIn(String name, String secret) {
        boolean valid = Forms.check(username, name.isEmpty() ? getString(R.string.required) : null);
        valid &= Forms.check(password, secret.isEmpty() ? getString(R.string.required) : null);
        if (!valid) {
            return;
        }
        setBusy(true);
        AccountRepository repository = app().repository();
        char[] chars = secret.toCharArray();
        app().run(() -> {
            AccountRepository.SignIn result = repository.signIn(name, chars);
            Arrays.fill(chars, '\0');
            return result;
        }, result -> {
            setBusy(false);
            if (result.status == AccountRepository.Status.OK) {
                finishSignIn(name, result.accountId, result.dataKey);
                return;
            }
            Forms.check(password, result.status == AccountRepository.Status.LOCKED
                    ? getString(R.string.locked_out, (result.waitMs + 999) / 1000)
                    : getString(R.string.wrong_login));
            Forms.shake(password);
        });
    }

    private void signInWithFingerprint() {
        String name = Forms.text(username).trim();
        Models.Account account = app().repository().accountByName(name);
        if (busy || account == null || account.fingerprintBlob == null) {
            return;
        }
        Fingerprint.open(this, account.id, account.fingerprintBlob, new Fingerprint.Result() {
            @Override
            public void done(byte[] dataKey) {
                app().repository().recordFingerprintSignIn(account.id, dataKey);
                finishSignIn(account.username, account.id, dataKey);
            }

            @Override
            public void failed(CharSequence text, boolean invalid) {
                if (invalid) {
                    Fingerprint.delete(account.id);
                    app().repository().setFingerprint(account.id, null);
                    showFingerprintIfSetUp();
                }
                if (text != null) {
                    message(text);
                }
            }
        });
    }

    private void finishSignIn(String name, long accountId, byte[] dataKey) {
        Session.open(accountId, dataKey);
        Arrays.fill(dataKey, (byte) 0);
        app().prefs().edit().putString("last_user", name).apply();
        if (!isFinishing() && !isDestroyed()) {
            goHome();
        }
    }

    private void goHome() {
        startActivity(new Intent(this, HomeActivity.class));
        finish();
    }

    private void setBusy(boolean value) {
        busy = value;
        submit.setEnabled(!value);
        fingerprint.setEnabled(!value);
        findViewById(R.id.progress).setVisibility(value ? View.VISIBLE : View.INVISIBLE);
    }

    private void message(CharSequence text) {
        Snackbar.make(findViewById(R.id.root), text, Snackbar.LENGTH_LONG).show();
    }
}
