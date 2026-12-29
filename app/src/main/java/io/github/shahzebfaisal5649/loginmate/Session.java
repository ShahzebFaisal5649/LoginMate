package io.github.shahzebfaisal5649.loginmate;

import java.util.Arrays;

/** The unlocked account. Held in memory only, so it is gone when the process ends. */
public final class Session {
    private static long accountId = -1;
    private static byte[] dataKey;

    private Session() {}

    public static synchronized void open(long id, byte[] key) {
        clear();
        accountId = id;
        dataKey = key.clone();
    }

    public static synchronized void clear() {
        if (dataKey != null) {
            Arrays.fill(dataKey, (byte) 0);
        }
        dataKey = null;
        accountId = -1;
    }

    public static synchronized boolean isOpen() {
        return dataKey != null;
    }

    public static synchronized long accountId() {
        return accountId;
    }

    public static synchronized byte[] dataKey() {
        return dataKey == null ? null : dataKey.clone();
    }
}
