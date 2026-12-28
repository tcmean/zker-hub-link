package com.zkerhub.link.app;

/**
 * Whether the Undo bar of Map and corrections shows (R52). Once its time is over it stays away until the next change; left or drawn
 * again before that, it has its full time again. The time runs only while the screen is in front. No Android, so it is tested as is.
 */
final class UndoShow {
    private final Anim.Once timer;
    private boolean front;
    private boolean over;

    UndoShow(Anim.Delay delay, final Runnable hide, Anim.Poster poster) {
        timer = new Anim.Once(delay, new Runnable() {
            @Override
            public void run() {
                over = true;
                hide.run();
            }
        }, poster);
    }

    /** The bar is drawn: whether to show it, with its time started over. */
    boolean show(boolean canUndo) {
        timer.stop();
        boolean show = canUndo && !over;
        if (show && front) {
            timer.start();
        }
        return show;
    }

    /** An edit was made, changed, removed or undone. */
    void changed() {
        over = false;
    }

    void resume() {
        front = true;
    }

    void pause() {
        front = false;
        timer.stop();
    }

    /** Kept for a screen the system makes again. */
    boolean over() {
        return over;
    }

    void keepOver(boolean wasOver) {
        over = wasOver;
    }
}
