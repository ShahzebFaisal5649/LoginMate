package io.github.shahzebfaisal5649.loginmate.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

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
