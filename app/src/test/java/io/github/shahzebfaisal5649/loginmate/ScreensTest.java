package io.github.shahzebfaisal5649.loginmate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import io.github.shahzebfaisal5649.loginmate.data.AccountRepository;

/** Checks that the screens inflate and guard themselves. This is not a visual check. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScreensTest {

    @After
    public void lock() {
        Session.clear();
    }

    private static void signIn() {
        App app = ApplicationProvider.getApplicationContext();
        app.repository().register("Sam", "sam@example.com", "blue-kettle-42".toCharArray());
        AccountRepository.SignIn result = app.repository().signIn("Sam", "blue-kettle-42".toCharArray());
        Session.open(result.accountId, result.dataKey);
    }

    @Test
    public void signInScreenOpens() {
        AuthActivity activity = Robolectric.buildActivity(AuthActivity.class).setup().get();
        assertEquals(View.GONE, activity.findViewById(R.id.confirm).getVisibility());
        activity.findViewById(R.id.switch_mode).performClick();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.confirm).getVisibility());
    }

    @Test
    public void homeWithoutSessionGoesToSignIn() {
        HomeActivity activity = Robolectric.buildActivity(HomeActivity.class).create().start().get();
        Intent next = Shadows.shadowOf(activity).getNextStartedActivity();
        assertNotNull(next);
        assertEquals(AuthActivity.class.getName(), next.getComponent().getClassName());
    }

    @Test
    public void homeAndNoteOpenWhenSignedIn() {
        signIn();
        HomeActivity home = Robolectric.buildActivity(HomeActivity.class).setup().get();
        assertEquals(View.VISIBLE, home.findViewById(R.id.notes_empty).getVisibility());
        assertNotNull(Robolectric.buildActivity(NoteActivity.class).setup().get().findViewById(R.id.note_body));
    }
}
