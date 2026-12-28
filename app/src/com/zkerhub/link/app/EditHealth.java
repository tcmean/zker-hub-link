package com.zkerhub.link.app;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Whether the owner's edits still work (release-1-1-1 R14 to R24), judged by metres against the map the editor shows: a range is
 * covered when the way is there and holds its metres, within {@link Corrections#ALIGN_M}; cut points that moved change nothing.
 * The other maps on the device are read, one at a time, only when the shown one lacks an edit's metres. Edits are never changed.
 * Pure Java. {@link Corrections#status} is a different, older rule and is left as it is.
 */
final class EditHealth {
    static final int WORKING = 0;
    static final int OTHER_MAP = 1;
    static final int PARTLY = 2;
    static final int NOT_WORKING = 3;
    static final int CHECKING = 4;
    static final int UNKNOWN = 5;

    static final int BUTTON_NONE = 0;
    static final int BUTTON_MAP = 1;
    static final int BUTTON_FIND = 2;

    private static final String GONE = "Not working: not in any map on this device. Removed a map? Download it again. Road redrawn? ";

    static final class Answer {
        final int state;
        /** The other maps that hold what the shown one lacks. */
        final String where;

        Answer(int state, String where) {
            this.state = state;
            this.where = where;
        }
    }

    /** Another map on the device. */
    interface Source {
        String name();

        OsmLimits open() throws IOException;
    }

    /** What the screen gives for reading another map. */
    interface Maps {
        /** The map already in memory for a pack, or null. */
        OsmLimits held(String id);

        long limitsBytes(String id) throws IOException;

        boolean roomFor(long limitsBytes);

        OsmLimits load(String id) throws IOException;
    }

    /**
     * Every map but the shown one (R20): each pack folder on disk, damaged ones too (R36), and the bundled map even when it is
     * disabled. A map in memory is reused; another is loaded only when there is room for it (R37).
     */
    static List<Source> sources(PackStore store, String shownId, PackMeta bundled, Maps maps) {
        List<String> ids = store.folders();
        ids.add(bundled.id);
        List<Source> out = new ArrayList<>();
        for (String id : ids) {
            if (id.equals(shownId)) {
                continue;
            }
            PackMeta meta = bundled.id.equals(id) ? bundled : store.readInstalled(id);
            out.add(new Source() {
                @Override
                public String name() {
                    return meta.name;
                }

                @Override
                public OsmLimits open() throws IOException {
                    if (meta == null || !meta.id.equals(id)) {
                        throw new IOException("Damaged map folder");
                    }
                    OsmLimits held = maps.held(id);
                    if (held != null) {
                        return held;
                    }
                    if (!maps.roomFor(maps.limitsBytes(id))) {
                        throw new IOException("Not enough free memory");
                    }
                    return maps.load(id);
                }
            });
        }
        return out;
    }

    /** The other maps, listed when a run needs them. */
    interface Others {
        List<Source> list();
    }

    /** Whether a run has been replaced, and what to tell after the shown map is read. */
    interface Progress {
        boolean stale();

        void shownRead(Answer[] soFar);
    }

    private EditHealth() {
    }

    static Answer[] judge(OsmLimits shown, List<EditStore.Edit> edits, List<Source> others) {
        return judge(shown, edits, () -> others, null);
    }

    /** One answer per edit, in order; null when {@code progress} says the run was replaced. */
    static Answer[] judge(OsmLimits shown, List<EditStore.Edit> edits, Others others, Progress progress) {
        int n = edits.size();
        Answer[] out = new Answer[n];
        boolean[][] covered = new boolean[n][];
        boolean[] some = new boolean[n];
        List<Integer> open = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            EditStore.Edit e = edits.get(k);
            covered[k] = new boolean[e.ways.length];
            boolean all = true;
            for (int i = 0; i < e.ways.length; i++) {
                int length = Corrections.lengthIn(shown, e.ways[i]);
                covered[k][i] = Corrections.holds(length, e.from[i], e.to[i]);
                some[k] |= covered[k][i] || e.from[i] < length;
                all &= covered[k][i];
            }
            if (all) {
                out[k] = new Answer(WORKING, "");
            } else {
                open.add(k);
                out[k] = new Answer(CHECKING, "");
            }
        }
        if (open.isEmpty()) {
            return out;
        }
        if (progress != null) {
            progress.shownRead(out.clone());
        }
        String[] where = new String[n];
        boolean unreadable = false;
        List<Source> list;
        try {
            list = others.list();
        } catch (RuntimeException | OutOfMemoryError e) {
            list = new ArrayList<>();
            unreadable = true;
        }
        for (Source source : list) {
            if (open.isEmpty()) {
                break;
            }
            if (progress != null && progress.stale()) {
                return null;
            }
            // One map at a time: the reference ends with this turn of the loop
            OsmLimits map;
            try {
                map = source.open();
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                map = null;
            }
            if (map == null) {
                unreadable = true;
                continue;
            }
            for (int at = open.size() - 1; at >= 0; at--) {
                int k = open.get(at);
                EditStore.Edit e = edits.get(k);
                boolean all = true;
                for (int i = 0; i < e.ways.length; i++) {
                    if (!covered[k][i]) {
                        int length = Corrections.lengthIn(map, e.ways[i]);
                        covered[k][i] = Corrections.holds(length, e.from[i], e.to[i]);
                        some[k] |= covered[k][i] || e.from[i] < length;
                        if (covered[k][i]) {
                            where[k] = added(where[k], source.name());
                        }
                    }
                    all &= covered[k][i];
                }
                if (all) {
                    out[k] = new Answer(OTHER_MAP, where[k]);
                    open.remove(at);
                }
            }
        }
        for (int k : open) {
            out[k] = new Answer(unreadable ? UNKNOWN : some[k] ? PARTLY : NOT_WORKING, "");
        }
        return out;
    }

    /** {@code names} with {@code name}, once: one source is read in one go, so a repeat is the last one added. */
    private static String added(String names, String name) {
        return names == null ? name : names.endsWith(name) ? names : names + ", " + name;
    }

    static boolean problem(int state) {
        return state == PARTLY || state == NOT_WORKING;
    }

    /** The line of its own under an edit, or null for none (R21). No text advises removing an edit. */
    static String text(Answer a, boolean named) {
        if (a == null) {
            return null;
        }
        switch (a.state) {
            case PARTLY:
                return "Partly working: part of this road was redrawn in the map, so your limit covers only some of it.";
            case NOT_WORKING:
                return GONE + (named ? "Set it with Find road." : "Set it again on the map.");
            case OTHER_MAP:
                return "On another map: " + a.where + ".";
            case CHECKING:
                return "Checking your other maps...";
            case UNKNOWN:
                return "Could not check your other maps.";
            default:
                return null;
        }
    }

    static int button(Answer a, boolean named) {
        if (a == null || a.state == WORKING || a.state == PARTLY) {
            return BUTTON_MAP;
        }
        return a.state == NOT_WORKING && named ? BUTTON_FIND : BUTTON_NONE;
    }

    /** The line above the list, or null with no problem. */
    static String summary(int problems) {
        return problems == 0 ? null : problems == 1 ? "1 edit needs attention" : problems + " edits need attention";
    }

    /** An edit's id and ranges: what an answer depends on besides the maps. Its limit does not. */
    static String ranges(EditStore.Edit e) {
        StringBuilder sb = new StringBuilder().append(e.id);
        for (int i = 0; i < e.ways.length; i++) {
            sb.append(";").append(e.ways[i]).append(",").append(e.from[i]).append(",").append(e.to[i]);
        }
        return sb.toString();
    }

    /** Whether the groups are put in order again: always until the list is touched, and when an edit was added, removed or re-made. */
    static boolean resort(boolean touched, Set<String> before, Set<String> now) {
        return !touched || !before.equals(now);
    }

    /** The groups' order (R23): those with a problem first; else as they stood, with new ones at the end. */
    static List<String> order(List<String> alphabetical, Map<String, Integer> problems, List<String> before, boolean resort) {
        List<String> out = new ArrayList<>();
        if (resort) {
            for (boolean first : new boolean[] {true, false}) {
                for (String group : alphabetical) {
                    if (problems.containsKey(group) == first) {
                        out.add(group);
                    }
                }
            }
            return out;
        }
        for (String group : before) {
            if (alphabetical.contains(group)) {
                out.add(group);
            }
        }
        for (String group : alphabetical) {
            if (!out.contains(group)) {
                out.add(group);
            }
        }
        return out;
    }

    /** What of a shown pack tells that it was replaced; the bundled map only changes with the app. */
    static String stamp(PackMeta p) {
        return p == null ? "" : p.bundled ? PackMeta.BUNDLED_ID : p.dataDate + "|" + p.sha256 + "|" + p.installedBytes;
    }

    /** The pack the editor loads again after a map change (R24), or null when the shown one stands. */
    static String reloadTo(String viewing, String shownStamp, List<PackMeta> installed, String activeId) {
        for (PackMeta p : installed) {
            if (p.id.equals(viewing)) {
                return stamp(p).equals(shownStamp) ? null : viewing;
            }
        }
        return viewing == null || viewing.equals(activeId) ? null : activeId;
    }

    /**
     * {@link #reloadTo}, and for an editor that shows no map the one in use as soon as there is one (R70 a). A read of a listed
     * map that is on its way is left to end.
     */
    static String toShow(boolean shows, boolean reading, String viewing, String shownStamp, List<PackMeta> installed, String activeId) {
        if (!shows && !(reading && MapLayout.opens(installed, viewing)) && MapLayout.opens(installed, activeId)) {
            return activeId;
        }
        return reloadTo(viewing, shownStamp, installed, activeId);
    }

    /** The answers, held by the screen (R22): worked out off its thread on a copy of the edits, and a late run changes nothing. */
    static final class Checker {
        interface Threads {
            void background(Runnable r);

            void main(Runnable r);
        }

        private final Threads threads;
        private final Map<String, Answer> answers = new HashMap<>();
        private volatile int run;
        /** One run reads maps at a time. */
        private final Object reading = new Object();

        Checker(Threads threads) {
            this.threads = threads;
        }

        /** Null until the shown map has been read for this edit. */
        Answer answer(EditStore.Edit e, String shownId) {
            return answers.get(key(e, shownId));
        }

        /** The maps changed: everything is asked again, and a run that is out is ignored. */
        void invalidate() {
            run++;
            answers.clear();
        }

        /** Works out the edits that have no answer; {@code changed} runs on the screen's thread when answers arrive. */
        void check(final OsmLimits shown, String shownId, List<EditStore.Edit> edits, final Others others, final Runnable changed) {
            final List<EditStore.Edit> todo = new ArrayList<>();
            final List<String> keys = new ArrayList<>();
            boolean missing = false;
            for (EditStore.Edit e : edits) {
                String key = key(e, shownId);
                Answer a = answers.get(key);
                missing |= a == null;
                if (a == null || a.state == CHECKING) {
                    todo.add(e);
                    keys.add(key);
                }
            }
            if (!missing) {
                return;
            }
            final int mine = ++run;
            threads.background(() -> {
                synchronized (reading) {
                    if (mine != run) {
                        return;
                    }
                    Answer[] done = judge(shown, todo, others, new Progress() {
                        @Override
                        public boolean stale() {
                            return mine != run;
                        }

                        @Override
                        public void shownRead(Answer[] soFar) {
                            post(mine, keys, soFar, changed);
                        }
                    });
                    if (done != null) {
                        post(mine, keys, done, changed);
                    }
                }
            });
        }

        private void post(final int mine, final List<String> keys, final Answer[] found, final Runnable changed) {
            threads.main(() -> {
                if (mine != run) {
                    return;
                }
                for (int i = 0; i < found.length; i++) {
                    answers.put(keys.get(i), found[i]);
                }
                changed.run();
            });
        }

        private static String key(EditStore.Edit e, String shownId) {
            return ranges(e) + "@" + shownId;
        }
    }
}
