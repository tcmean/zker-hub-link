package com.zkerhub.link.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The Undo bar of Map and corrections (R52, brief 20), by what it does on a fake clock. The activity's glue is pinned on the source. */
public final class UndoShowTests {
    private static Path probeDir;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();

    private UndoShowTests() {
    }

    public static void runAll(Path dir) throws Exception {
        probeDir = dir;
        passed = 0;
        failures.clear();
        run("expired, then redrawn: stays away", () -> {
            Page p = new Page(true);
            p.pass(Theme.TOAST_MS);
            p.gone();
            p.draw();
            p.gone();
        });
        run("expired, then left and returned to: stays away", () -> {
            Page p = new Page(true);
            p.pass(Theme.TOAST_MS);
            p.leave();
            p.draw();
            p.back();
            p.gone();
            p.pass(Theme.TOAST_MS);
            p.gone();
        });
        run("left before the end and returned to: the full time, then gone", () -> {
            Page p = new Page(true);
            p.pass(Theme.TOAST_MS - 1);
            p.leave();
            p.pass(3L * Theme.TOAST_MS);
            p.back();
            p.pass(Theme.TOAST_MS - 1);
            p.shown();
            p.pass(1);
            p.gone();
        });
        run("redrawn while away: the time does not run unseen", () -> {
            Page p = new Page(true);
            p.leave();
            p.draw();
            p.pass(3L * Theme.TOAST_MS);
            p.back();
            p.pass(Theme.TOAST_MS - 1);
            p.shown();
            p.pass(1);
            p.gone();
        });
        run("redrawn before the end: the full time again, then gone", () -> {
            Page p = new Page(true);
            p.pass(Theme.TOAST_MS - 1);
            p.draw();
            p.pass(Theme.TOAST_MS - 1);
            p.shown();
            p.pass(1);
            p.gone();
        });
        run("expired, then a new edit: shown", () -> {
            Page p = new Page(true);
            p.pass(Theme.TOAST_MS);
            p.change(true);
            p.shown();
            p.pass(Theme.TOAST_MS);
            p.gone();
        });
        run("Undo tapped: gone, also after a redraw and a return", () -> {
            Page p = new Page(true);
            p.change(false);
            p.gone();
            p.draw();
            p.gone();
            p.leave();
            p.back();
            p.gone();
        });
        run("opened anew with a saved undo: shown once", () -> {
            Page p = new Page(true);
            p.shown();
            p.pass(Theme.TOAST_MS);
            p.gone();
            p.draw();
            p.gone();
            new Page(true).shown();
        });
        run("made again by the system after it expired: stays away", () -> {
            Page p = new Page(true);
            p.pass(Theme.TOAST_MS);
            Page again = new Page(true, p.rule.over());
            again.gone();
        });
        run("the screen is wired to the rule", UndoShowTests::wiring);
        if (!failures.isEmpty()) {
            throw new AssertionError(failures.size() + " of " + (passed + failures.size()) + " Undo bar cases failed: " + failures);
        }
    }

    /** A page: the rule, its bar, and a main queue on a fake clock. */
    private static final class Page implements Anim.Poster {
        final UndoShow rule;
        private boolean canUndo;
        private boolean bar;
        private long now;
        private long due;
        private Runnable queued;

        Page(boolean canUndo) {
            this(canUndo, false);
        }

        Page(boolean canUndo, boolean wasOver) {
            this.canUndo = canUndo;
            rule = new UndoShow(() -> Theme.TOAST_MS, () -> bar = false, this);
            rule.keepOver(wasOver);
            draw();
            back();
        }

        void draw() {
            bar = rule.show(canUndo);
        }

        void leave() {
            rule.pause();
        }

        void back() {
            rule.resume();
            draw();
        }

        void change(boolean then) {
            canUndo = then;
            rule.changed();
            draw();
        }

        void pass(long ms) {
            now += ms;
            if (queued != null && now >= due) {
                Runnable r = queued;
                queued = null;
                r.run();
            }
        }

        void shown() {
            check(bar, "the bar is gone at " + now);
        }

        void gone() {
            check(!bar, "the bar shows at " + now);
        }

        @Override
        public void post(Runnable r, Anim.Delay delay) {
            queued = r;
            due = now + delay.ms();
        }

        @Override
        public void cancel(Runnable r) {
            if (queued == r) {
                queued = null;
            }
        }
    }

    private static void wiring() throws Exception {
        SourcePins pins = new SourcePins(probeDir);
        String refresh = pins.body("CorrectionsActivity", "private void refreshUndo()", 1);
        check(refresh.contains("booleanshow=undoShow.show(edits.canUndo());undoBar.setVisibility(show?View.VISIBLE:View.GONE);"), "the bar follows the rule");
        check(pins.body("CorrectionsActivity", "public void changed()", 1).contains("undoShow.changed();refreshUndo();"), "a change shows it again");
        check(pins.body("CorrectionsActivity", "protected void onResume()", 1).contains("undoShow.resume();refreshUndo();"), "a return starts its time");
        check(pins.body("CorrectionsActivity", "protected void onPause()", 1).contains("undoShow.pause();"), "leaving stops it");
        check(pins.body("CorrectionsActivity", "protected void onDestroy()", 1).contains("undoShow.pause();"), "and so does the end");
        check(pins.body("CorrectionsActivity", "protected void onSaveInstanceState(Bundle out)", 1).contains("out.putBoolean(UNDO_OVER,undoShow.over());"), "kept");
        check(pins.body("CorrectionsActivity", "protected void onCreate(Bundle saved)", 1).contains("undoShow.keepOver(saved!=null&&saved.getBoolean(UNDO_OVER));"), "and read");
    }

    private interface Case {
        void run() throws Exception;
    }

    private static void run(String name, Case c) {
        try {
            c.run();
            passed++;
            System.out.println("ok   undo bar: " + name);
        } catch (Throwable t) {
            failures.add(name + ": " + t);
            System.out.println("FAIL undo bar: " + name + ": " + t);
        }
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
