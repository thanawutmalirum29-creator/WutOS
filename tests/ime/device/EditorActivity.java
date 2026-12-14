package dev.wut.os.ime.test;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;

/** Private editors in a separate app. No account, autofill, permissions or persistent data. */
public final class EditorActivity extends Activity {
    EditText plain, password, pin;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        plain = field(content, "Text", InputType.TYPE_CLASS_TEXT);
        password = field(content, "Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pin = field(content, "PIN", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        setContentView(content);
    }

    private EditText field(LinearLayout content, String label, int type) {
        EditText edit = new EditText(this);
        edit.setId(View.generateViewId());
        edit.setSaveEnabled(false);
        edit.setHint(label);
        edit.setInputType(type);
        edit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        content.addView(edit);
        return edit;
    }
}
