package io.github.shahzebfaisal5649.loginmate;

import android.os.Bundle;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Arrays;

import io.github.shahzebfaisal5649.loginmate.data.Models;

/** Edits one private note. It is saved whenever the screen is left. */
public class NoteActivity extends BaseActivity {
    static final String EXTRA_ID = "note_id";

    private EditText title;
    private EditText body;
    private long noteId;
    private boolean loaded;
    private boolean deleted;
    private String savedTitle = "";
    private String savedBody = "";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note);
        applyInsets(findViewById(R.id.root));

        title = findViewById(R.id.note_title);
        body = findViewById(R.id.note_body);
        noteId = savedInstanceState != null ? savedInstanceState.getLong(EXTRA_ID)
                : getIntent().getLongExtra(EXTRA_ID, 0);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.note);
        toolbar.setOnMenuItemClickListener(item -> {
            confirmDelete();
            return true;
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(EXTRA_ID, noteId);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!Session.isOpen()) {
            restartAt(AuthActivity.class);
        } else if (!loaded) {
            load();
        }
    }

    private void load() {
        loaded = true;
        if (noteId == 0) {
            return;
        }
        byte[] key = Session.dataKey();
        for (Models.Note note : app().repository().notes(Session.accountId(), key)) {
            if (note.id == noteId) {
                savedTitle = note.title;
                savedBody = note.body;
                title.setText(note.title);
                body.setText(note.body);
            }
        }
        Arrays.fill(key, (byte) 0);
    }

    @Override
    protected void onPause() {
        save();
        super.onPause();
    }

    private void save() {
        if (!loaded || deleted || !Session.isOpen()) {
            return;
        }
        String newTitle = title.getText().toString();
        String newBody = body.getText().toString();
        if (newTitle.equals(savedTitle) && newBody.equals(savedBody)) {
            return;
        }
        byte[] key = Session.dataKey();
        noteId = app().repository().saveNote(Session.accountId(), key, noteId, newTitle, newBody);
        Arrays.fill(key, (byte) 0);
        savedTitle = newTitle;
        savedBody = newBody;
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_note)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    deleted = true;
                    if (noteId != 0 && Session.isOpen()) {
                        app().repository().deleteNote(Session.accountId(), noteId);
                    }
                    finish();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
