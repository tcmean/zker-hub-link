package com.zkerhub.link.app;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Search by road name (DECISIONS S66, S68): a text box and the stretches whose name holds every word typed, in any case,
 * sorted by name and cut at a cap. Picking one opens it on the map to edit. Unnamed ways are not here; they are edited from
 * the map. On a map file without names the box is replaced by a note. The result list is at most a hundred buttons, so a
 * plain scrolling column is enough.
 */
final class SearchPanel {
    /** What the panel asks of its owner. */
    interface Host {
        /** A result was picked: show it on the map with its editor. */
        void open(Corrections.Stretch s);
    }

    /** The box's hint, and the line under it that says how a search runs. */
    static final String HINT = "Type a road name";
    static final String LINE = "Matches show as you type.";

    private final Context context;
    private final Corrections corrections;
    private final Host host;
    private final LinearLayout view;
    private final EditText box;
    private final TextView note;
    private final TextView line;
    private final LinearLayout results;

    SearchPanel(Context context, Corrections corrections, Host host) {
        this.context = context;
        this.corrections = corrections;
        this.host = host;
        view = Ui.column(context);
        box = new EditText(context);
        box.setHint(HINT);
        box.setSingleLine(true);
        box.setTextSize(Theme.TEXT_PRIMARY_SP);
        box.setTextColor(Theme.pageInk);
        box.setHintTextColor(Theme.pageMuted);
        box.setMinHeight(Ui.dp(context, Theme.APP_TOUCH_DP));
        box.setBackground(Ui.box(context, Theme.surface));
        note = Ui.text(context, "", false, true);
        line = Ui.text(context, "", false, true);
        results = Ui.column(context);
        if (corrections.searchOn()) {
            view.addView(box, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
            line.setText(LINE);
            view.addView(line, Ui.below(context, -1));
            box.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    run();
                }
            });
            view.addView(note, Ui.below(context, -1));
        } else {
            note.setText("This map file has no road names, so search is off. Tap a road on the map instead.");
            view.addView(note, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        }
        ScrollView scroll = new ScrollView(context);
        scroll.addView(results);
        view.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    View view() {
        return view;
    }

    String query() {
        return box.getText().toString();
    }

    /** Puts a road name in the box and searches it. */
    void setQuery(String road) {
        box.setText(road);
        run();
    }

    private void run() {
        results.removeAllViews();
        String query = box.getText().toString();
        if (query.trim().isEmpty()) {
            note.setText("");
            return;
        }
        Corrections.Search found = corrections.search(query);
        note.setText(found.items.isEmpty() ? "No road matches." : found.more ? "More roads match. Type more of the name." : "");
        for (final Corrections.Stretch s : found.items) {
            EditStore.Edit e = corrections.editOf(s);
            String text = s.road + " · " + (e != null ? s.shown() + " → " + e.limit : String.valueOf(s.shown())) + " km/h · "
                    + corrections.lengthM(s) + " m";
            results.addView(Ui.button(context, Ui.label(text), false, new Runnable() {
                @Override
                public void run() {
                    host.open(s);
                }
            }), Ui.below(context, -1));
        }
    }

    /** The edits changed elsewhere: show the results again with the new limits. */
    void refresh() {
        if (corrections.searchOn()) {
            run();
        }
    }
}
