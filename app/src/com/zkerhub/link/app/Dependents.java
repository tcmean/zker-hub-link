package com.zkerhub.link.app;

import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * The one helper that hides a Settings row until it applies (DECISIONS settings-structure SS4): each dependent row is added with its rule
 * ({@link Applies}), is GONE (not greyed) while the rule is false, and shows again, directly under its parent, when it is true. The rule is asked
 * again on every refresh, so a row shows and hides as the stored state changes, from here, from an Undo or from a Reset. Hiding never writes a
 * stored value. When the set of shown rows changes it tells the page, which decides its columns again, as the layout engine sees a hidden row as
 * absent.
 */
final class Dependents {
    /** Whether the row applies now. */
    interface Rule {
        boolean applies();
    }

    private final List<View> rows = new ArrayList<>();
    private final List<Rule> rules = new ArrayList<>();
    private final List<Boolean> shown = new ArrayList<>();
    private final List<Integer> off = new ArrayList<>();
    private Runnable changed;

    /** What runs after rows appeared or went: the page's columns are decided again. */
    void onChange(Runnable changed) {
        this.changed = changed;
    }

    /** Forgets the rows of a page that is being replaced. */
    void clear() {
        rows.clear();
        rules.clear();
        shown.clear();
        off.clear();
    }

    /** Adds a row with its rule and shows or hides it now, without telling the page (the page is still being built). */
    <V extends View> V add(V row, Rule rule) {
        return add(row, rule, View.GONE);
    }

    /** As {@link #add}, for a row whose room stays while it is hidden, so nothing after it moves (R80). */
    <V extends View> V addKept(V row, Rule rule) {
        return add(row, rule, View.INVISIBLE);
    }

    private <V extends View> V add(V row, Rule rule, int hidden) {
        boolean on = rule.applies();
        rows.add(row);
        rules.add(rule);
        shown.add(on);
        off.add(hidden);
        row.setVisibility(on ? View.VISIBLE : hidden);
        return row;
    }

    /** Asks every rule again; true, and the page told, when any row appeared or went. */
    boolean sync() {
        boolean any = false;
        for (int i = 0; i < rows.size(); i++) {
            boolean on = rules.get(i).applies();
            if (on != shown.get(i)) {
                shown.set(i, on);
                rows.get(i).setVisibility(on ? View.VISIBLE : off.get(i));
                any = true;
            }
        }
        if (any && changed != null) {
            changed.run();
        }
        return any;
    }

    /** How many rows are hidden now. */
    int hidden() {
        int n = 0;
        for (boolean on : shown) {
            n += on ? 0 : 1;
        }
        return n;
    }
}
