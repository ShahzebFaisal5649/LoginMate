package io.github.shahzebfaisal5649.loginmate.core;

/** Decides whether a session left in the background has to be locked. */
public final class AutoLock {
    private AutoLock() {}

    public static boolean expired(long leftAt, long now, long timeoutMs) {
        return leftAt >= 0 && now - leftAt >= timeoutMs;
    }
}
