package dev.inkhome;

import android.content.Context;
import android.content.SharedPreferences;

/** What the owner chose on the personalize screen. */
final class Prefs {

    private final SharedPreferences store;

    Prefs(Context context) {
        store = context.getSharedPreferences("inkhome", Context.MODE_PRIVATE);
    }

    String name() {
        return store.getString("name", "");
    }

    String title() {
        return store.getString("title", "");
    }

    Glyph.Kind mark() {
        try {
            return Glyph.Kind.valueOf(store.getString("mark", Glyph.Kind.PROMPT.name()));
        } catch (IllegalArgumentException e) {
            // a mark that an older or newer version knew about
            return Glyph.Kind.PROMPT;
        }
    }

    /** Package the mark on the status line opens. No screen for it yet. */
    String markApp() {
        return store.getString("markApp", "com.termux");
    }

    /**
     * The Boox Notes notebook Quick note opens, by its id (the folder name
     * under .ksync/document). Empty means a new blank note each time.
     * No screen for it yet.
     */
    String quickNoteId() {
        return store.getString("quickNoteId", "f5c535ee11e3454fa2ce2b5a4cc3ec9f");
    }

    String quickNoteTitle() {
        return store.getString("quickNoteTitle", "Quick Notes");
    }

    void save(String name, String title, Glyph.Kind mark) {
        store.edit()
                .putString("name", name.trim())
                .putString("title", title.trim())
                .putString("mark", mark.name())
                .apply();
    }
}
