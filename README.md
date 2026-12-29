# LoginMate

An Android app (Java) that keeps private notes behind a password of your own. Everything stays on the phone: the app does not request internet access.

## What it does

- Several accounts on one phone, each with its own notes
- Passwords are never stored. Each account keeps a random salt, a PBKDF2-HMAC-SHA256 verifier (310,000 iterations) and an AES-256 data key sealed under the password
- Note titles and text are encrypted with AES-GCM
- Fingerprint sign-in, with the data key sealed by an Android Keystore key that needs a biometric check
- Sign-in pauses after five wrong passwords, with longer pauses after that
- Locks after being left in the background, and blocks screenshots
- Password strength meter and password generator
- Activity log, profile editing, password change, account deletion
- Light and dark themes

## Limits

- There is no password reset. A forgotten password means the notes cannot be recovered.
- There is no sync or backup. Uninstalling the app removes the data.
- Usernames, email, phone, address and the activity log are stored unencrypted in the app's private storage.
- The lockout uses the phone's clock and protects the sign-in screen, not a copied database.

## Build

Needs JDK 17, the Android SDK (platform 35) and Gradle 8.11.1. There is no Gradle wrapper in the repository.

```bash
gradle testDebugUnitTest assembleRelease
```

Android 8.0 (API 26) or newer.

GitHub Actions runs the tests and builds the APK on each push. The APK is attached to the workflow run; pushing a tag such as `v2.0` also publishes it on the [Releases page](https://github.com/ShahzebFaisal5649/LoginMate/releases).

To sign with your own key, add the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Without them the APK is signed with a temporary debug key, so a newer build cannot be installed over an older one.

## Web page

`web/` is a static product page.
