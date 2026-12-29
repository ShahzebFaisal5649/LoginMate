package io.github.shahzebfaisal5649.loginmate.data;

/** Plain holders for what the screens show. */
public final class Models {
    private Models() {}

    public static final class Account {
        public long id;
        public String username;
        public String email;
        public String phone;
        public String address;
        /** Data key sealed by the device keystore for fingerprint sign-in, or null. */
        public byte[] fingerprintBlob;
    }

    public static final class Note {
        public long id;
        public String title;
        public String body;
        public long updatedAt;
    }

    public static final class Event {
        public String text;
        public long at;
    }
}
