package io.github.shahzebfaisal5649.loginmate.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

final class Database extends SQLiteOpenHelper {
    Database(Context context, String name) {
        super(context, name, null, 1);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE accounts(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " username TEXT NOT NULL UNIQUE COLLATE NOCASE, email TEXT NOT NULL,"
                + " phone TEXT NOT NULL DEFAULT '', address TEXT NOT NULL DEFAULT '',"
                + " salt BLOB NOT NULL, iterations INTEGER NOT NULL, verifier BLOB NOT NULL,"
                + " wrapped_key BLOB NOT NULL, fingerprint BLOB, failures INTEGER NOT NULL DEFAULT 0,"
                + " locked_until INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " account_id INTEGER NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,"
                + " title BLOB NOT NULL, body BLOB NOT NULL, updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " account_id INTEGER NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,"
                + " text TEXT NOT NULL, at INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the only schema so far. Add ALTER TABLE steps here; never drop user data.
    }
}
