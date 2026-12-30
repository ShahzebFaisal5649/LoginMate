package io.github.shahzebfaisal5649.loginmate;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import io.github.shahzebfaisal5649.loginmate.core.PasswordGenerator;
import io.github.shahzebfaisal5649.loginmate.core.Validator;
import io.github.shahzebfaisal5649.loginmate.data.AccountRepository;
import io.github.shahzebfaisal5649.loginmate.data.Models;

/** Notes, activity log and account settings. */
public class HomeActivity extends BaseActivity {
    private static final long[] LOCK_VALUES = {0L, 30_000L, 60_000L, 300_000L};
    private static final int[] THEME_VALUES = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};

    private final RowAdapter notes = new RowAdapter();
    private final RowAdapter events = new RowAdapter();
    private BottomNavigationView navigation;
    private MaterialSwitch fingerprintSwitch;
    private TextInputLayout search;
    private boolean showing;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
        applyInsets(findViewById(R.id.root));

        navigation = findViewById(R.id.navigation);
        fingerprintSwitch = findViewById(R.id.fingerprint_switch);
        search = findViewById(R.id.search);

        list(R.id.notes_list, notes);
        list(R.id.events_list, events);
        Forms.watch(search, value -> loadNotes());

        navigation.setOnItemSelectedListener(item -> {
            showPage(item.getItemId(), true);
            return true;
        });
        showPage(navigation.getSelectedItemId(), false);

        findViewById(R.id.add_note).setOnClickListener(v -> openNote(0));
        findViewById(R.id.edit_profile).setOnClickListener(v -> editProfile());
        findViewById(R.id.change_password).setOnClickListener(v -> changePassword());
        findViewById(R.id.lock_after).setOnClickListener(v -> chooseLockDelay());
        findViewById(R.id.theme).setOnClickListener(v -> chooseTheme());
        findViewById(R.id.sign_out).setOnClickListener(v -> signOut());
        findViewById(R.id.delete_account).setOnClickListener(v -> deleteAccount());
        fingerprintSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!showing) {
                setFingerprint(checked);
            }
        });
    }

    @Override
    protected void onRestoreInstanceState(@NonNull Bundle state) {
        super.onRestoreInstanceState(state);
        showPage(navigation.getSelectedItemId(), false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!Session.isOpen()) {
            restartAt(AuthActivity.class);
            return;
        }
        refresh();
    }

    private void list(int id, RowAdapter adapter) {
        RecyclerView view = findViewById(id);
        view.setLayoutManager(new LinearLayoutManager(this));
        view.setAdapter(adapter);
    }

    private void showPage(int item, boolean animate) {
        int shown = item == R.id.tab_security ? R.id.page_security
                : item == R.id.tab_account ? R.id.page_account : R.id.page_notes;
        for (int id : new int[] {R.id.page_notes, R.id.page_security, R.id.page_account}) {
            View page = findViewById(id);
            page.setVisibility(id == shown ? View.VISIBLE : View.GONE);
            if (id == shown && animate) {
                page.setAlpha(0f);
                page.setTranslationY(24f);
                page.animate().alpha(1f).translationY(0f).setDuration(220).start();
            }
        }
        ExtendedFloatingActionButton add = findViewById(R.id.add_note);
        if (shown == R.id.page_notes) {
            add.show();
        } else {
            add.hide();
        }
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(item == R.id.tab_security ? R.string.tab_security
                : item == R.id.tab_account ? R.string.tab_account : R.string.tab_notes);
    }

    private void refresh() {
        if (!Session.isOpen()) {
            return;
        }
        Models.Account account = app().repository().account(Session.accountId(), Session.dataKey());
        if (account == null) {
            signOut();
            return;
        }
        text(R.id.profile_name, account.username);
        text(R.id.profile_email, account.email);
        text(R.id.profile_phone, account.phone.isEmpty() ? getString(R.string.no_phone) : account.phone);
        text(R.id.profile_address,
                account.address.isEmpty() ? getString(R.string.no_address) : account.address);

        boolean available = Fingerprint.available(this);
        showing = true;
        fingerprintSwitch.setChecked(account.fingerprintBlob != null);
        showing = false;
        fingerprintSwitch.setEnabled(available || account.fingerprintBlob != null);
        text(R.id.fingerprint_hint,
                getString(available ? R.string.fingerprint_hint : R.string.fingerprint_none));
        text(R.id.lock_value, getResources().getStringArray(R.array.lock_delays)[lockIndex()]);
        text(R.id.theme_value, getResources().getStringArray(R.array.themes)[themeIndex()]);

        loadNotes();
        loadEvents();
    }

    private void text(int id, CharSequence value) {
        ((TextView) findViewById(id)).setText(value);
    }

    private String when(long at) {
        return DateUtils.formatDateTime(this, at,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH);
    }

    private void loadNotes() {
        if (!Session.isOpen()) {
            return;
        }
        String query = Forms.text(search).trim().toLowerCase(Locale.getDefault());
        byte[] key = Session.dataKey();
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Models.Note note : app().repository().notes(Session.accountId(), key)) {
            if (!query.isEmpty() && !(note.title + "\n" + note.body).toLowerCase(Locale.getDefault())
                    .contains(query)) {
                continue;
            }
            String title = note.title.isEmpty() ? getString(R.string.untitled) : note.title;
            rows.add(new RowAdapter.Row(title, when(note.updatedAt), () -> openNote(note.id)));
        }
        Arrays.fill(key, (byte) 0);
        notes.submit(rows);
        TextView empty = findViewById(R.id.notes_empty);
        empty.setText(query.isEmpty() ? R.string.notes_empty : R.string.notes_no_match);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void loadEvents() {
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Models.Event event : app().repository().events(Session.accountId())) {
            rows.add(new RowAdapter.Row(event.text, when(event.at), null));
        }
        events.submit(rows);
    }

    private void openNote(long id) {
        startActivity(new Intent(this, NoteActivity.class).putExtra(NoteActivity.EXTRA_ID, id));
    }

    private void editProfile() {
        Models.Account account = app().repository().account(Session.accountId(), Session.dataKey());
        View view = getLayoutInflater().inflate(R.layout.dialog_profile, null);
        TextInputLayout email = view.findViewById(R.id.edit_email);
        TextInputLayout phone = view.findViewById(R.id.edit_phone);
        TextInputLayout address = view.findViewById(R.id.edit_address);
        Forms.set(email, account.email);
        Forms.set(phone, account.phone);
        Forms.set(address, account.address);
        form(R.string.edit_profile, R.string.save, view, dialog -> {
            String newEmail = Forms.text(email).trim();
            String newPhone = Forms.text(phone).trim();
            boolean valid = Forms.check(email, Validator.email(newEmail));
            valid &= Forms.check(phone, Validator.phone(newPhone));
            if (!valid || !Session.isOpen()) {
                return;
            }
            app().repository().updateProfile(account.id, Session.dataKey(), newEmail, newPhone, Forms.text(address).trim());
            dialog.dismiss();
            refresh();
        });
    }

    private void changePassword() {
        Models.Account account = app().repository().account(Session.accountId(), Session.dataKey());
        View view = getLayoutInflater().inflate(R.layout.dialog_password, null);
        TextInputLayout current = view.findViewById(R.id.current_password);
        TextInputLayout next = view.findViewById(R.id.new_password);
        TextInputLayout confirm = view.findViewById(R.id.confirm_password);
        LinearProgressIndicator bar = view.findViewById(R.id.strength_bar);
        TextView label = view.findViewById(R.id.strength_label);
        Forms.watch(current, value -> {});
        Forms.watch(next, value -> Forms.showStrength(value, bar, label));
        Forms.watch(confirm, value -> {});
        view.findViewById(R.id.suggest).setOnClickListener(v -> {
            String suggestion = PasswordGenerator.generate(16);
            Forms.set(next, suggestion);
            Forms.set(confirm, suggestion);
        });
        form(R.string.change_password, R.string.save, view, dialog -> {
            String newPassword = Forms.text(next);
            boolean valid = Forms.check(current,
                    Forms.text(current).isEmpty() ? getString(R.string.required) : null);
            valid &= Forms.check(next, Validator.password(newPassword, account.username));
            valid &= Forms.check(confirm,
                    newPassword.equals(Forms.text(confirm)) ? null : getString(R.string.mismatch));
            if (!valid) {
                return;
            }
            AccountRepository repository = app().repository();
            char[] oldChars = Forms.text(current).toCharArray();
            char[] newChars = newPassword.toCharArray();
            View button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setEnabled(false);
            app().run(() -> {
                AccountRepository.Status status = repository.changePassword(account.id, oldChars, newChars);
                Arrays.fill(oldChars, '\0');
                Arrays.fill(newChars, '\0');
                return status;
            }, status -> {
                button.setEnabled(true);
                if (status == AccountRepository.Status.OK) {
                    dialog.dismiss();
                    message(getString(R.string.password_changed));
                    loadEvents();
                } else {
                    Forms.check(current, getString(status == AccountRepository.Status.LOCKED
                            ? R.string.too_many : R.string.wrong_password));
                }
            });
        });
    }

    private void deleteAccount() {
        long id = Session.accountId();
        View view = getLayoutInflater().inflate(R.layout.dialog_delete, null);
        TextInputLayout password = view.findViewById(R.id.delete_password);
        Forms.watch(password, value -> {});
        form(R.string.delete_account, R.string.delete, view, dialog -> {
            if (Forms.text(password).isEmpty()) {
                Forms.check(password, getString(R.string.required));
                return;
            }
            AccountRepository repository = app().repository();
            char[] chars = Forms.text(password).toCharArray();
            View button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setEnabled(false);
            app().run(() -> {
                AccountRepository.SignIn check = repository.verify(id, chars);
                Arrays.fill(chars, '\0');
                if (check.status == AccountRepository.Status.OK) {
                    repository.deleteAccount(id);
                }
                return check.status;
            }, status -> {
                button.setEnabled(true);
                if (status == AccountRepository.Status.OK) {
                    Fingerprint.delete(id);
                    app().prefs().edit().remove("last_user").apply();
                    dialog.dismiss();
                    signOut();
                } else {
                    Forms.check(password, getString(status == AccountRepository.Status.LOCKED
                            ? R.string.too_many : R.string.wrong_password));
                }
            });
        });
    }

    private interface OnConfirm {
        void confirm(AlertDialog dialog);
    }

    /** A dialog that stays open until the input is accepted. */
    private void form(int title, int action, View view, OnConfirm onConfirm) {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(view)
                .setPositiveButton(action, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> onConfirm.confirm(dialog)));
        dialog.show();
    }

    private void setFingerprint(boolean on) {
        if (!Session.isOpen()) {
            return;
        }
        long id = Session.accountId();
        if (!on) {
            Fingerprint.delete(id);
            app().repository().setFingerprint(id, null);
            refresh();
            return;
        }
        byte[] key = Session.dataKey();
        Fingerprint.seal(this, id, key, new Fingerprint.Result() {
            @Override
            public void done(byte[] blob) {
                Arrays.fill(key, (byte) 0);
                app().repository().setFingerprint(id, blob);
                refresh();
            }

            @Override
            public void failed(CharSequence text, boolean invalid) {
                Arrays.fill(key, (byte) 0);
                Fingerprint.delete(id);
                if (text != null) {
                    message(text);
                }
                refresh();
            }
        });
    }

    private int lockIndex() {
        long value = app().lockAfterMs();
        for (int i = 0; i < LOCK_VALUES.length; i++) {
            if (LOCK_VALUES[i] == value) {
                return i;
            }
        }
        return 1;
    }

    private int themeIndex() {
        int value = app().prefs().getInt("theme", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        for (int i = 0; i < THEME_VALUES.length; i++) {
            if (THEME_VALUES[i] == value) {
                return i;
            }
        }
        return 0;
    }

    private void chooseLockDelay() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.lock_after)
                .setSingleChoiceItems(R.array.lock_delays, lockIndex(), (dialog, which) -> {
                    app().prefs().edit().putLong("lock_after", LOCK_VALUES[which]).apply();
                    dialog.dismiss();
                    refresh();
                })
                .show();
    }

    private void chooseTheme() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.theme)
                .setSingleChoiceItems(R.array.themes, themeIndex(), (dialog, which) -> {
                    app().prefs().edit().putInt("theme", THEME_VALUES[which]).apply();
                    dialog.dismiss();
                    AppCompatDelegate.setDefaultNightMode(THEME_VALUES[which]);
                    refresh();
                })
                .show();
    }

    private void signOut() {
        Session.clear();
        restartAt(AuthActivity.class);
    }

    private void message(CharSequence text) {
        Snackbar.make(findViewById(R.id.root), text, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.navigation).show();
    }
}
