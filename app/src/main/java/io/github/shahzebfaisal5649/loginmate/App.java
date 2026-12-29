package io.github.shahzebfaisal5649.loginmate;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

import io.github.shahzebfaisal5649.loginmate.core.AutoLock;
import io.github.shahzebfaisal5649.loginmate.data.AccountRepository;

public class App extends Application {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private AccountRepository repository;
    private int started;
    private long leftAt = -1;

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(
                prefs().getInt("theme", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                started++;
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {
                if (--started == 0 && !activity.isChangingConfigurations()) {
                    leftAt = SystemClock.elapsedRealtime();
                }
            }

            @Override public void onActivityCreated(@NonNull Activity a, @Nullable Bundle b) {}
            @Override public void onActivityResumed(@NonNull Activity a) {}
            @Override public void onActivityPaused(@NonNull Activity a) {}
            @Override public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle b) {}
            @Override public void onActivityDestroyed(@NonNull Activity a) {}
        });
    }

    /** Called by each screen as it comes to the front; locks if the app was away too long. */
    void lockIfAway() {
        if (AutoLock.expired(leftAt, SystemClock.elapsedRealtime(), lockAfterMs())) {
            Session.clear();
        }
        leftAt = -1;
    }

    public static App from(Context context) {
        return (App) context.getApplicationContext();
    }

    public SharedPreferences prefs() {
        return getSharedPreferences("settings", MODE_PRIVATE);
    }

    public long lockAfterMs() {
        return prefs().getLong("lock_after", 30_000L);
    }

    public synchronized AccountRepository repository() {
        if (repository == null) {
            repository = new AccountRepository(this);
        }
        return repository;
    }

    /** Runs slow work, such as password hashing, off the main thread. */
    public <T> void run(Supplier<T> work, Consumer<T> done) {
        worker.execute(() -> {
            T result = work.get();
            main.post(() -> done.accept(result));
        });
    }
}
