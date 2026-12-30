package io.github.shahzebfaisal5649.loginmate.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

import io.github.shahzebfaisal5649.loginmate.core.Credentials;
import io.github.shahzebfaisal5649.loginmate.core.Crypto;
import io.github.shahzebfaisal5649.loginmate.core.LockoutPolicy;

/** All stored data. Note text and profile details are encrypted with the account's data key. */
public final class AccountRepository implements AutoCloseable {
    public enum Status { OK, WRONG, LOCKED }

    public static final class SignIn {
        public final Status status;
        public final long accountId;
        public final byte[] dataKey;
        public final long waitMs;

        SignIn(Status status, long accountId, byte[] dataKey, long waitMs) {
            this.status = status;
            this.accountId = accountId;
            this.dataKey = dataKey;
            this.waitMs = waitMs;
        }
    }

    private static final int MAX_EVENTS = 100;

    private final Database helper;
    private final LongSupplier clock;
    private final int iterations;

    public AccountRepository(Context context) {
        this(context, "loginmate.db", System::currentTimeMillis, Credentials.DEFAULT_ITERATIONS);
    }

    public AccountRepository(Context context, String name, LongSupplier clock, int iterations) {
        this.helper = new Database(context.getApplicationContext(), name);
        this.clock = clock;
        this.iterations = iterations;
    }

    @Override
    public void close() {
        helper.close();
    }

    private SQLiteDatabase db() {
        return helper.getWritableDatabase();
    }

    private static String[] args(long id) {
        return new String[] {Long.toString(id)};
    }

    /** Returns the new account's id, or -1 when the username is taken. */
    public long register(String username, String email, char[] password) {
        if (accountByName(username) != null) {
            return -1;
        }
        byte[] dataKey = Crypto.randomBytes(32);
        ContentValues values = credentialValues(Credentials.create(password, dataKey, iterations));
        values.put("username", username);
        values.put("email", "");
        try {
            long id = db().insertOrThrow("accounts", null, values);
            // Written second because the account id is part of what the encryption checks.
            ContentValues sealed = new ContentValues();
            putProfile(sealed, id, dataKey, "email", email);
            db().update("accounts", sealed, "id = ?", args(id));
            log(id, "Account created");
            return id;
        } catch (SQLiteConstraintException e) {
            return -1;
        }
    }

    private static ContentValues credentialValues(Credentials c) {
        ContentValues values = new ContentValues();
        values.put("salt", c.salt);
        values.put("iterations", c.iterations);
        values.put("verifier", c.verifier);
        values.put("wrapped_key", c.wrappedKey);
        return values;
    }

    public SignIn signIn(String username, char[] password) {
        return check(username, password, true);
    }

    private SignIn check(String username, char[] password, boolean logSuccess) {
        try (Cursor c = db().rawQuery("SELECT id, salt, iterations, verifier, wrapped_key, failures,"
                + " locked_until FROM accounts WHERE username = ?", new String[] {username})) {
            if (!c.moveToFirst()) {
                // Spend the same time as a real check.
                Crypto.pbkdf2(password, new byte[16], iterations);
                return new SignIn(Status.WRONG, -1, null, 0);
            }
            long id = c.getLong(0);
            long wait = LockoutPolicy.remaining(c.getLong(6), clock.getAsLong());
            if (wait > 0) {
                return new SignIn(Status.LOCKED, id, null, wait);
            }
            byte[] dataKey = new Credentials(c.getBlob(1), c.getInt(2), c.getBlob(3), c.getBlob(4))
                    .unlock(password);
            if (dataKey != null) {
                resetFailures(id);
                protectProfile(id, dataKey);
                if (logSuccess) {
                    log(id, "Signed in with password");
                }
                return new SignIn(Status.OK, id, dataKey, 0);
            }
            long delay = recordFailure(id, c.getInt(5));
            return new SignIn(delay > 0 ? Status.LOCKED : Status.WRONG, id, null, delay);
        }
    }

    private long recordFailure(long id, int previous) {
        int failures = previous + 1;
        long delay = LockoutPolicy.delayAfter(failures);
        ContentValues values = new ContentValues();
        values.put("failures", failures);
        values.put("locked_until", delay > 0 ? clock.getAsLong() + delay : 0);
        db().update("accounts", values, "id = ?", args(id));
        log(id, delay > 0 ? "Wrong password, sign-in paused" : "Wrong password");
        return delay;
    }

    private void resetFailures(long id) {
        ContentValues values = new ContentValues();
        values.put("failures", 0);
        values.put("locked_until", 0);
        db().update("accounts", values, "id = ?", args(id));
    }

    public void recordFingerprintSignIn(long id, byte[] dataKey) {
        resetFailures(id);
        protectProfile(id, dataKey);
        log(id, "Signed in with fingerprint");
    }

    /** The account with its profile details, which need the data key. */
    public Models.Account account(long id, byte[] dataKey) {
        Models.Account a = query("id = ?", Long.toString(id));
        if (a != null) {
            readProfile(a, dataKey);
        }
        return a;
    }

    /** Without the data key: the profile details are left empty. */
    public Models.Account account(long id) {
        return query("id = ?", Long.toString(id));
    }

    public Models.Account accountByName(String username) {
        return query("username = ?", username);
    }

    private Models.Account query(String where, String arg) {
        String[] columns = {"id", "username", "fingerprint"};
        try (Cursor c = db().query("accounts", columns, where, new String[] {arg}, null, null, null)) {
            if (!c.moveToFirst()) {
                return null;
            }
            Models.Account a = new Models.Account();
            a.id = c.getLong(0);
            a.username = c.getString(1);
            a.email = "";
            a.phone = "";
            a.address = "";
            a.fingerprintBlob = c.getBlob(2);
            return a;
        }
    }

    private static final String[] PROFILE = {"email", "phone", "address"};

    private static String profileContext(long accountId, String field) {
        return "profile:" + accountId + ":" + field;
    }

    /** An empty value stays empty; anything else is stored encrypted. */
    private static void putProfile(ContentValues values, long id, byte[] dataKey, String field, String text) {
        if (text.isEmpty()) {
            values.put(field, "");
        } else {
            values.put(field, Crypto.encrypt(dataKey, text.getBytes(StandardCharsets.UTF_8),
                    profileContext(id, field)));
        }
    }

    private void readProfile(Models.Account a, byte[] dataKey) {
        try (Cursor c = db().query("accounts", PROFILE, "id = ?", args(a.id), null, null, null)) {
            if (!c.moveToFirst()) {
                return;
            }
            String[] text = new String[PROFILE.length];
            for (int i = 0; i < PROFILE.length; i++) {
                if (c.getType(i) != Cursor.FIELD_TYPE_BLOB) {
                    text[i] = c.getString(i);
                } else if (dataKey == null) {
                    text[i] = "";
                } else {
                    text[i] = open(dataKey, c.getBlob(i), profileContext(a.id, PROFILE[i]));
                }
            }
            a.email = text[0];
            a.phone = text[1];
            a.address = text[2];
        }
    }

    /** Encrypts details that an earlier version saved as plain text. Runs when the key is available. */
    private void protectProfile(long id, byte[] dataKey) {
        ContentValues values = new ContentValues();
        try (Cursor c = db().query("accounts", PROFILE, "id = ?", args(id), null, null, null)) {
            if (!c.moveToFirst()) {
                return;
            }
            for (int i = 0; i < PROFILE.length; i++) {
                if (c.getType(i) == Cursor.FIELD_TYPE_STRING && !c.getString(i).isEmpty()) {
                    putProfile(values, id, dataKey, PROFILE[i], c.getString(i));
                }
            }
        }
        if (values.size() > 0) {
            db().update("accounts", values, "id = ?", args(id));
        }
    }

    public void updateProfile(long id, byte[] dataKey, String email, String phone, String address) {
        ContentValues values = new ContentValues();
        putProfile(values, id, dataKey, "email", email);
        putProfile(values, id, dataKey, "phone", phone);
        putProfile(values, id, dataKey, "address", address);
        db().update("accounts", values, "id = ?", args(id));
        log(id, "Profile updated");
    }

    /** Checks the current password of a signed-in account. Wrong guesses count towards the lockout. */
    public SignIn verify(long id, char[] password) {
        Models.Account account = account(id);
        if (account == null) {
            return new SignIn(Status.WRONG, id, null, 0);
        }
        return check(account.username, password, false);
    }

    public Status changePassword(long id, char[] current, char[] next) {
        SignIn check = verify(id, current);
        if (check.status != Status.OK) {
            return check.status;
        }
        db().update("accounts", credentialValues(Credentials.create(next, check.dataKey, iterations)),
                "id = ?", args(id));
        log(id, "Password changed");
        return Status.OK;
    }

    public void setFingerprint(long id, byte[] blob) {
        ContentValues values = new ContentValues();
        values.put("fingerprint", blob);
        db().update("accounts", values, "id = ?", args(id));
        log(id, blob == null ? "Fingerprint sign-in turned off" : "Fingerprint sign-in turned on");
    }

    public void deleteAccount(long id) {
        db().delete("accounts", "id = ?", args(id));
    }

    private static String noteContext(long accountId, String field) {
        return "note:" + accountId + ":" + field;
    }

    /** Inserts when noteId is 0, otherwise updates. Returns the note id. */
    public long saveNote(long accountId, byte[] dataKey, long noteId, String title, String body) {
        ContentValues values = new ContentValues();
        values.put("account_id", accountId);
        values.put("title", Crypto.encrypt(dataKey, title.getBytes(StandardCharsets.UTF_8),
                noteContext(accountId, "title")));
        values.put("body", Crypto.encrypt(dataKey, body.getBytes(StandardCharsets.UTF_8),
                noteContext(accountId, "body")));
        values.put("updated_at", clock.getAsLong());
        if (noteId == 0) {
            return db().insertOrThrow("notes", null, values);
        }
        db().update("notes", values, "id = ? AND account_id = ?",
                new String[] {Long.toString(noteId), Long.toString(accountId)});
        return noteId;
    }

    /** Newest first. */
    public List<Models.Note> notes(long accountId, byte[] dataKey) {
        List<Models.Note> out = new ArrayList<>();
        try (Cursor c = db().rawQuery("SELECT id, title, body, updated_at FROM notes WHERE account_id = ?"
                + " ORDER BY updated_at DESC, id DESC", args(accountId))) {
            while (c.moveToNext()) {
                Models.Note note = new Models.Note();
                note.id = c.getLong(0);
                note.title = open(dataKey, c.getBlob(1), noteContext(accountId, "title"));
                note.body = open(dataKey, c.getBlob(2), noteContext(accountId, "body"));
                note.updatedAt = c.getLong(3);
                out.add(note);
            }
        }
        return out;
    }

    private static String open(byte[] key, byte[] data, String context) {
        try {
            return new String(Crypto.decrypt(key, data, context), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            return "(could not be read)";
        }
    }

    public void deleteNote(long accountId, long noteId) {
        db().delete("notes", "id = ? AND account_id = ?",
                new String[] {Long.toString(noteId), Long.toString(accountId)});
    }

    private void log(long accountId, String text) {
        ContentValues values = new ContentValues();
        values.put("account_id", accountId);
        values.put("text", text);
        values.put("at", clock.getAsLong());
        db().insert("events", null, values);
        db().execSQL("DELETE FROM events WHERE account_id = ? AND id NOT IN (SELECT id FROM events"
                + " WHERE account_id = ? ORDER BY id DESC LIMIT " + MAX_EVENTS + ")",
                new Object[] {accountId, accountId});
    }

    public List<Models.Event> events(long accountId) {
        List<Models.Event> out = new ArrayList<>();
        try (Cursor c = db().rawQuery("SELECT text, at FROM events WHERE account_id = ? ORDER BY id DESC",
                args(accountId))) {
            while (c.moveToNext()) {
                Models.Event event = new Models.Event();
                event.text = c.getString(0);
                event.at = c.getLong(1);
                out.add(event);
            }
        }
        return out;
    }
}
