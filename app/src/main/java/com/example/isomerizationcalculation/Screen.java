package com.example.isomerizationcalculation;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One calculator screen. It owns its views, recalculates when an input changes, and knows how to
 * clear and restore the fields the user typed.
 */
abstract class Screen {

    protected final View root;

    protected Screen(View root) {
        this.root = root;
    }

    /** Recomputes every result shown on this screen from the current inputs. */
    protected abstract void recalculate();

    /** Called each time this screen becomes the visible one. */
    protected void onShown() {}

    final void setVisible(boolean visible) {
        root.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) onShown();
    }

    protected final <T extends View> T find(int id) {
        return root.findViewById(id);
    }

    /** The text the user typed into a field (a field may show a derived value instead). */
    protected String rawText(EditText field) {
        return field.getText().toString();
    }

    /** Puts a typed value back into a field (used by clear and undo). */
    protected void setRawText(EditText field, String text) {
        field.setText(text);
    }

    /** Runs {@code action} each time the text of any of the given views changes. */
    protected static void onChange(Runnable action, TextView... views) {
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                action.run();
            }
        };
        for (TextView v : views) {
            v.addTextChangedListener(watcher);
        }
    }

    // ----- clearing / undo -----

    /** Fields the user types into (not the read-only or automatic ones). */
    private List<EditText> inputFields() {
        List<EditText> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<EditText> out) {
        if (v instanceof EditText) {
            if (v.isEnabled() && v.isFocusable()) out.add((EditText) v);
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    /** What is currently typed, so a clear can be undone. */
    final Map<EditText, String> snapshot() {
        Map<EditText, String> map = new LinkedHashMap<>();
        for (EditText e : inputFields()) map.put(e, rawText(e));
        return map;
    }

    static boolean hasInput(Map<EditText, String> snapshot) {
        for (String s : snapshot.values()) {
            if (!Num.isBlank(s)) return true;
        }
        return false;
    }

    /** Typed values keyed by the field's resource name; empty fields are left out. */
    final Map<String, String> namedInputs() {
        Map<String, String> map = new LinkedHashMap<>();
        for (EditText e : inputFields()) {
            String name = nameOf(e);
            String text = rawText(e);
            if (name != null && !Num.isBlank(text)) map.put(name, text);
        }
        return map;
    }

    /** Puts the values back by field name; every field not in the map is emptied. */
    final void loadNamed(Map<String, String> values) {
        for (EditText e : inputFields()) {
            String name = nameOf(e);
            String text = name == null ? null : values.get(name);
            setRawText(e, text == null ? "" : text);
        }
        recalculate();
    }

    private static String nameOf(EditText e) {
        if (e.getId() == View.NO_ID) return null;
        try {
            return e.getResources().getResourceEntryName(e.getId());
        } catch (android.content.res.Resources.NotFoundException ex) {
            return null;
        }
    }

    final void clear() {
        for (EditText e : inputFields()) setRawText(e, "");
        recalculate();
    }

    final void restore(Map<EditText, String> snapshot) {
        for (Map.Entry<EditText, String> e : snapshot.entrySet()) setRawText(e.getKey(), e.getValue());
        recalculate();
    }
}
