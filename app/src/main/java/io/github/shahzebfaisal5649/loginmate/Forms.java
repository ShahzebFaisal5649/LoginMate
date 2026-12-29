package io.github.shahzebfaisal5649.loginmate;

import android.animation.ObjectAnimator;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputLayout;

import java.util.function.Consumer;

import io.github.shahzebfaisal5649.loginmate.core.Validator;

/** Small helpers for the text fields. */
final class Forms {
    private Forms() {}

    static String text(TextInputLayout field) {
        EditText input = field.getEditText();
        return input == null ? "" : input.getText().toString();
    }

    static void set(TextInputLayout field, String value) {
        EditText input = field.getEditText();
        if (input != null) {
            input.setText(value);
        }
    }

    /** Shows the message under the field. Returns true when there is no error. */
    static boolean check(TextInputLayout field, String error) {
        field.setError(error);
        return error == null;
    }

    static void watch(TextInputLayout field, Consumer<String> onChange) {
        EditText input = field.getEditText();
        if (input == null) {
            return;
        }
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                field.setError(null);
                onChange.accept(s.toString());
            }
        });
    }

    static void showStrength(String password, LinearProgressIndicator bar, TextView label) {
        int score = Validator.strength(password);
        String[] names = label.getResources().getStringArray(R.array.strength);
        bar.setProgressCompat(score * 25, true);
        label.setText(names[score]);
    }

    static void shake(View view) {
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0, -18, 16, -12, 8, -4, 0).setDuration(380).start();
    }
}
