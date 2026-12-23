package com.zkerhub.link.app;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The owner's corrections, grouped by road and folded away until opened (DECISIONS S66). Each edit shows the map limit and
 * the owner's, can be nudged up or down by one step, removed, or found on the map. An edit whose ways are gone from the map
 * (after a data update) is highlighted with a warning icon and says why ({@link EditHealth}); roads with such edits come first. A list view recycles its
 * rows, so 2000 edits cost a screenful of views, and an open or closed group keeps the scroll position.
 */
final class EditsList {
    /** What the list asks of its owner. */
    interface Host {
        /** An edit was nudged or removed. */
        void changed();

        /** Show an edit on the map. */
        void showOnMap(EditStore.Edit e);

        /** Search the map for a road name: the ways of an edit are gone. */
        void searchFor(String road);

        /** Whether an edit still works, or null while that is not known yet. */
        EditHealth.Answer health(EditStore.Edit e);
    }

    /** The empty tab: the old sentence, then how an edit gets here. */
    static final String EMPTY = "No corrections yet. Tap a road on the map and choose its limit.\nSave it, and it is listed here by road.";

    private static final int GROUP = 0;
    private static final int EDIT = 1;

    private static final class Item {
        final String road;
        final int count;
        final int problems;
        final EditStore.Edit edit;

        Item(String road, int count, int problems, EditStore.Edit edit) {
            this.road = road;
            this.count = count;
            this.problems = problems;
            this.edit = edit;
        }
    }

    private final Context context;
    private final Corrections corrections;
    private final Host host;
    private final ListView list;
    private final LinearLayout view;
    private final TextView empty;
    private final LinearLayout summary;
    private final TextView summaryText;
    /** The groups as they stand, the edits they held, and whether the owner has touched the list since it was opened. */
    private List<String> order = new ArrayList<>();
    private Set<String> held = new HashSet<>();
    private boolean touched;
    private final Set<String> open = new HashSet<>();
    private final List<Item> items = new ArrayList<>();
    private final BaseAdapter adapter = new BaseAdapter() {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int position) {
            return items.get(position).edit == null ? GROUP : EDIT;
        }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            Item item = items.get(position);
            return item.edit == null ? groupRow(item, convert) : editRow(item.edit, convert);
        }
    };

    EditsList(Context context, Corrections corrections, Host host) {
        this.context = context;
        this.corrections = corrections;
        this.host = host;
        view = Ui.column(context);
        summary = Ui.row(context);
        int gap = Ui.dp(context, Theme.TARGET_GAP_DP);
        summary.setPadding(gap, gap, gap, 0);
        summary.addView(Ui.warningIcon(context), Ui.wrap(context, false));
        summaryText = Ui.text(context, "", false, false);
        summaryText.setPadding(gap, 0, 0, 0);
        summary.addView(summaryText, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        summary.setVisibility(View.GONE);
        view.addView(summary, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
        empty = Ui.text(context, EMPTY, false, true);
        empty.setGravity(Theme.GRAVITY_CENTER);
        view.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));
        list = new ListView(context) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                touched = true;
                return super.dispatchTouchEvent(ev);
            }
        };
        list.setDivider(null);
        list.setAdapter(adapter);
        view.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        refresh();
    }

    View view() {
        return view;
    }

    private static String groupName(EditStore.Edit e) {
        return e.road.isEmpty() ? "Unnamed roads" : e.road;
    }

    /** The list is opened: roads with a problem go first. */
    void opened() {
        touched = false;
        refresh();
    }

    private boolean problem(EditStore.Edit e) {
        EditHealth.Answer a = host.health(e);
        return a != null && EditHealth.problem(a.state);
    }

    /** Builds the rows again from the store. The scroll position stays. */
    void refresh() {
        TreeMap<String, List<EditStore.Edit>> groups = new TreeMap<>();
        for (EditStore.Edit e : corrections.edits().all()) {
            String key = groupName(e);
            List<EditStore.Edit> g = groups.get(key.toLowerCase(Locale.ROOT) + "\n" + key);
            if (g == null) {
                g = new ArrayList<>();
                groups.put(key.toLowerCase(Locale.ROOT) + "\n" + key, g);
            }
            g.add(e);
        }
        Map<String, List<EditStore.Edit>> byName = new HashMap<>();
        List<String> alphabetical = new ArrayList<>();
        Map<String, Integer> problems = new HashMap<>();
        Set<String> now = new HashSet<>();
        int total = 0;
        for (List<EditStore.Edit> g : groups.values()) {
            String name = groupName(g.get(0));
            byName.put(name, g);
            alphabetical.add(name);
            int bad = 0;
            for (EditStore.Edit e : g) {
                now.add(EditHealth.ranges(e));
                bad += problem(e) ? 1 : 0;
            }
            if (bad > 0) {
                problems.put(name, bad);
                total += bad;
            }
        }
        order = EditHealth.order(alphabetical, problems, order, EditHealth.resort(touched, held, now));
        held = now;
        items.clear();
        for (String name : order) {
            List<EditStore.Edit> g = byName.get(name);
            int bad = problems.containsKey(name) ? problems.get(name) : 0;
            items.add(new Item(name, g.size(), bad, null));
            if (open.contains(name)) {
                for (EditStore.Edit e : g) {
                    items.add(new Item(name, g.size(), bad, e));
                }
            }
        }
        String line = EditHealth.summary(total);
        summary.setVisibility(line == null ? View.GONE : View.VISIBLE);
        summaryText.setText(line == null ? "" : Ui.label(line));
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        ((View) list).setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
    }

    /** A row's highlight: tinted, with a coloured edge; cleared from a recycled row. */
    private void highlight(View row, boolean on) {
        if (on) {
            row.setBackground(Ui.edged(context, Theme.pillFill(1), Theme.warnInk));
        } else {
            row.setBackground(null);
        }
    }

    private static final class Group {
        View icon;
        TextView button;
    }

    private View groupRow(final Item item, View convert) {
        LinearLayout box;
        Group group;
        if (convert instanceof LinearLayout && convert.getTag() instanceof Group) {
            box = (LinearLayout) convert;
            group = (Group) box.getTag();
        } else {
            box = Ui.row(context);
            int pad = Ui.dp(context, Theme.TARGET_GAP_DP);
            box.setPadding(pad, pad, pad, 0);
            group = new Group();
            group.icon = Ui.warningIcon(context);
            box.addView(group.icon, Ui.wrap(context, false));
            group.button = Ui.button(context, "", false, null);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1);
            bp.leftMargin = pad;
            box.addView(group.button, bp);
            box.setTag(group);
        }
        TextView b = group.button;
        group.icon.setVisibility(item.problems > 0 ? View.VISIBLE : View.GONE);
        highlight(box, item.problems > 0);
        b.setText(Ui.label((open.contains(item.road) ? "▾ " : "▸ ") + item.road + " (" + item.count + ")" + (item.problems > 0 ? " · " + EditHealth.summary(item.problems) : "")));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!open.remove(item.road)) {
                    open.add(item.road);
                }
                refresh();
            }
        });
        return box;
    }

    private static final class Row {
        TextView text;
        LinearLayout reason;
        View icon;
        TextView why;
        TextView less;
        TextView more;
        TextView where;
        TextView remove;
    }

    private View editRow(final EditStore.Edit e, View convert) {
        Row row;
        LinearLayout box;
        if (convert instanceof LinearLayout && convert.getTag() instanceof Row) {
            box = (LinearLayout) convert;
            row = (Row) box.getTag();
        } else {
            box = Ui.column(context);
            int pad = Ui.dp(context, Theme.TARGET_GAP_DP);
            box.setPadding(pad, pad, pad, pad);
            row = new Row();
            row.text = Ui.text(context, "", false, false);
            box.addView(row.text);
            row.reason = Ui.row(context);
            row.icon = Ui.warningIcon(context);
            row.reason.addView(row.icon, Ui.wrap(context, false));
            row.why = Ui.text(context, "", false, false);
            row.why.setPadding(pad, 0, 0, 0);
            row.reason.addView(row.why, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
            box.addView(row.reason, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
            LinearLayout buttons = Ui.row(context);
            row.less = Ui.button(context, "−", false, null);
            row.more = Ui.button(context, "+", false, null);
            row.where = Ui.button(context, "", false, null);
            row.remove = Ui.button(context, "Remove", false, null);
            buttons.addView(row.less, Ui.weighted(context, 1, false));
            buttons.addView(row.more, Ui.weighted(context, 1, true));
            buttons.addView(row.where, Ui.weighted(context, 1, true));
            buttons.addView(row.remove, Ui.weighted(context, 1, true));
            box.addView(buttons, Ui.below(context, -1));
            box.setTag(row);
        }
        EditHealth.Answer answer = host.health(e);
        boolean named = !e.road.isEmpty();
        boolean bad = answer != null && EditHealth.problem(answer.state);
        row.text.setText(Ui.label(Corrections.shown(e.original) + " → " + e.limit + " km/h · " + Corrections.dateText(e.changed)));
        String why = EditHealth.text(answer, named);
        row.reason.setVisibility(why == null ? View.GONE : View.VISIBLE);
        row.why.setText(why == null ? "" : why);
        row.icon.setVisibility(bad ? View.VISIBLE : View.GONE);
        highlight(box, bad);
        row.less.setOnClickListener(nudge(e, -1));
        row.more.setOnClickListener(nudge(e, 1));
        final int button = EditHealth.button(answer, named);
        // A partly working edit whose metres are all on another map has nothing to show here
        boolean usable = button != EditHealth.BUTTON_NONE && (!bad || button == EditHealth.BUTTON_FIND || Corrections.recordOf(corrections.map(), e) >= 0);
        row.where.setVisibility(usable ? View.VISIBLE : View.INVISIBLE);
        row.where.setText(button == EditHealth.BUTTON_FIND ? "Find road" : "Map");
        row.where.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (button == EditHealth.BUTTON_FIND) {
                    host.searchFor(e.road);
                } else {
                    host.showOnMap(e);
                }
            }
        });
        row.remove.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (corrections.edits().remove(e)) {
                    host.changed();
                }
            }
        });
        return box;
    }

    private View.OnClickListener nudge(final EditStore.Edit e, final int direction) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int next = EditStore.step(e.limit, direction);
                if (next == e.limit) {
                    return;
                }
                // A save that failed is still a change in memory: the host shows the failure in its notice
                int code = corrections.edits().setLimit(e, next);
                if (code == EditStore.OK || code == EditStore.SAVE_FAILED) {
                    host.changed();
                }
            }
        };
    }
}
