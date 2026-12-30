package io.github.shahzebfaisal5649.loginmate.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AccountRepositoryTest {
    private long now = 1_000_000L;
    private AccountRepository repository;

    @Before
    public void open() {
        Context context = ApplicationProvider.getApplicationContext();
        repository = new AccountRepository(context, "test.db", () -> now, 1000);
    }

    @After
    public void close() {
        repository.close();
    }

    private static char[] chars(String value) {
        return value.toCharArray();
    }

    private long register() {
        return repository.register("Sam", "sam@example.com", chars("blue-kettle-42"));
    }

    @Test
    public void registerAndSignIn() {
        long id = register();
        assertTrue(id > 0);
        assertEquals(-1, repository.register("sam", "x@example.com", chars("blue-kettle-43")));
        assertEquals(AccountRepository.Status.OK, repository.signIn("SAM", chars("blue-kettle-42")).status);
        assertEquals(AccountRepository.Status.WRONG, repository.signIn("Sam", chars("nope-nope-1")).status);
        assertEquals(AccountRepository.Status.WRONG, repository.signIn("nobody", chars("nope-nope-1")).status);
    }

    @Test
    public void fiveWrongPasswordsPauseSignIn() {
        register();
        for (int i = 0; i < 4; i++) {
            assertEquals(AccountRepository.Status.WRONG, repository.signIn("Sam", chars("bad-pass-1")).status);
        }
        assertEquals(AccountRepository.Status.LOCKED, repository.signIn("Sam", chars("bad-pass-1")).status);
        assertEquals(AccountRepository.Status.LOCKED, repository.signIn("Sam", chars("blue-kettle-42")).status);
        now += 30_001;
        assertEquals(AccountRepository.Status.OK, repository.signIn("Sam", chars("blue-kettle-42")).status);
    }

    @Test
    public void notesSurviveAPasswordChange() {
        long id = register();
        byte[] key = repository.signIn("Sam", chars("blue-kettle-42")).dataKey;
        repository.saveNote(id, key, 0, "Title", "Body");
        assertEquals(AccountRepository.Status.OK,
                repository.changePassword(id, chars("blue-kettle-42"), chars("green-lamp-77")));
        assertEquals(AccountRepository.Status.WRONG, repository.signIn("Sam", chars("blue-kettle-42")).status);
        byte[] newKey = repository.signIn("Sam", chars("green-lamp-77")).dataKey;
        assertEquals("Body", repository.notes(id, newKey).get(0).body);
    }

    @Test
    public void anotherKeyCannotReadNotes() {
        long id = register();
        byte[] key = repository.signIn("Sam", chars("blue-kettle-42")).dataKey;
        repository.saveNote(id, key, 0, "Title", "Body");
        assertNotEquals("Body", repository.notes(id, new byte[32]).get(0).body);
    }

    private static SQLiteDatabase rawDatabase() {
        Context context = ApplicationProvider.getApplicationContext();
        return SQLiteDatabase.openDatabase(context.getDatabasePath("test.db").getPath(), null,
                SQLiteDatabase.OPEN_READWRITE);
    }

    private static String storedTypes(long id) {
        try (SQLiteDatabase raw = rawDatabase();
                Cursor c = raw.rawQuery("SELECT typeof(email), typeof(phone), typeof(address) FROM accounts"
                        + " WHERE id = " + id, null)) {
            c.moveToFirst();
            return c.getString(0) + "," + c.getString(1) + "," + c.getString(2);
        }
    }

    @Test
    public void profileDetailsAreStoredEncrypted() {
        long id = register();
        byte[] key = repository.signIn("Sam", chars("blue-kettle-42")).dataKey;
        assertEquals("blob,text,text", storedTypes(id));
        repository.updateProfile(id, key, "new@example.com", "0300 1234567", "4 Example Road");
        assertEquals("blob,blob,blob", storedTypes(id));
        assertEquals("new@example.com", repository.account(id, key).email);
        assertEquals("4 Example Road", repository.account(id, key).address);
        assertEquals("", repository.account(id).phone);
    }

    @Test
    public void detailsSavedAsPlainTextAreEncryptedAtSignIn() {
        long id = register();
        try (SQLiteDatabase raw = rawDatabase()) {
            raw.execSQL("UPDATE accounts SET email = 'old@example.com', phone = '0300 7654321'");
        }
        byte[] key = repository.signIn("Sam", chars("blue-kettle-42")).dataKey;
        assertEquals("blob,blob,text", storedTypes(id));
        assertEquals("old@example.com", repository.account(id, key).email);
        assertEquals("0300 7654321", repository.account(id, key).phone);
    }

    @Test
    public void deletingAnAccountRemovesItsData() {
        long id = register();
        byte[] key = repository.signIn("Sam", chars("blue-kettle-42")).dataKey;
        repository.saveNote(id, key, 0, "Title", "Body");
        repository.deleteAccount(id);
        assertNull(repository.account(id));
        assertTrue(repository.notes(id, key).isEmpty());
        assertTrue(repository.events(id).isEmpty());
    }
}
