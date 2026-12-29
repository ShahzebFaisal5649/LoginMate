package io.github.shahzebfaisal5649.loginmate.core;

/** After five wrong passwords, waits 30 seconds, doubling with each further failure up to 15 minutes. */
public final class LockoutPolicy {
    public static final int FREE_ATTEMPTS = 5;
    private static final long BASE_MS = 30_000L;
    private static final long MAX_MS = 15 * 60_000L;

    private LockoutPolicy() {}

    public static long delayAfter(int failures) {
        if (failures < FREE_ATTEMPTS) {
            return 0;
        }
        int step = Math.min(failures - FREE_ATTEMPTS, 10);
        return Math.min(BASE_MS << step, MAX_MS);
    }

    /** Time still to wait. Capped so that moving the clock back cannot lock an account for days. */
    public static long remaining(long lockedUntil, long now) {
        return Math.max(0, Math.min(lockedUntil - now, MAX_MS));
    }
}
