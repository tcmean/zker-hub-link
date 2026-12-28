package com.zkerhub.link.app;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;
import java.util.Set;

/**
 * Right-hand sheet over the map editor for viewing, adding and editing speed cameras.
 * Docked in the same right-hand slot as {@link EditorPanel} and mutually exclusive with it.
 * All interactive controls use {@link MapUi} so touch targets stay at least 48 dp.
 */
final class CameraMapPanel {
    interface Host {
        /** Cameras or mutes were written to prefs: reload the map layer and refresh UI. */
        void camerasChanged();

        /** Live preview marker on the map while the sheet is open; call {@link #cameraClosed()} when hidden. */
        void cameraPreview(int latE6, int lonE6, int bearing, int type);

        /** The camera sheet was closed (or cleared). */
        void cameraClosed();
    }

    private final Context context;
    private final AppPrefs prefs;
    private final Host host;
    private final ScrollView scroll;
    private final LinearLayout view;
    private final TextView title;
    private final TextView info;
    private final TextView hint;
    private final TextView facingText;
    private final TextView[] typeChips = new TextView[Theme.MAP_CAM_TYPES.length];
    private final TextView flipButton;
    private final TextView bothWaysButton;
    private final TextView moveButton;
    private final TextView saveButton;
    private final TextView muteButton;
    private final TextView deleteButton;

    private boolean visible;
    private boolean moving;
    private boolean addingNew;
    /** Negative for an existing user camera, >= 0 for an existing built-in camera (ignored when addingNew). */
    private long sourceId;
    private boolean sourceBuiltIn;
    private int pendingLatE6;
    private int pendingLonE6;
    private int pendingType = CameraFile.TYPE_FIXED;
    private int pendingBearing = CameraFile.BEARING_UNKNOWN;
    private String pendingRoad = "";
    private String pendingSide = "";
    private boolean sourceMuted;

    CameraMapPanel(Context context, AppPrefs prefs, Host host) {
        this.context = context;
        this.prefs = prefs;
        this.host = host;
        scroll = new ScrollView(context);
        view = Ui.column(context);
        scroll.addView(view);
        view.setBackground(Ui.edged(context, Theme.surface));
        int pad = Ui.dp(context, Theme.MAP_SHEET_PAD_DP);
        view.setPadding(pad, pad, pad, pad);

        LinearLayout head = Ui.row(context);
        title = Ui.text(context, "", true, false);
        head.addView(title, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        head.addView(MapUi.button(context, "×", false, Theme.MAP_TARGET_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                close();
            }
        }));
        view.addView(head);

        info = Ui.text(context, "", false, true);
        view.addView(info);

        hint = Ui.text(context, "Tap the road side on the map to place — facing follows the lane.", false, false);
        hint.setBackground(Ui.box(context, Theme.raised));
        hint.setPadding(pad, Ui.dp(context, Theme.TARGET_GAP_DP), pad, Ui.dp(context, Theme.TARGET_GAP_DP));
        hint.setVisibility(View.GONE);
        view.addView(hint, Ui.below(context, Theme.WINDOW_WRAP));

        // 2x2 camera type chips
        LinearLayout typeBlock = Ui.column(context);
        LinearLayout row = null;
        for (int i = 0; i < Theme.MAP_CAM_TYPES.length; i++) {
            final int type = Theme.MAP_CAM_TYPES[i];
            if (i % 2 == 0) {
                row = Ui.row(context);
                typeBlock.addView(row, new LinearLayout.LayoutParams(-1, Theme.WINDOW_WRAP));
            }
            typeChips[i] = MapUi.button(context, CameraStore.typeName(type), false, Theme.MAP_TARGET_DP, Theme.MAP_CHIP_DP, new Runnable() {
                @Override
                public void run() {
                    pendingType = type;
                    refreshUi();
                }
            });
            row.addView(typeChips[i], Ui.weighted(context, 1, false));
        }
        view.addView(typeBlock, Ui.below(context, -1));

        facingText = Ui.text(context, "", true, false);
        view.addView(facingText, Ui.below(context, Theme.WINDOW_WRAP));

        LinearLayout dirRow = Ui.row(context);
        flipButton = MapUi.button(context, "Flip 180°", false, Theme.MAP_ACTION_MIN_W_DP, Theme.MAP_CHIP_DP, new Runnable() {
            @Override
            public void run() {
                pendingBearing = MapCameraPlacement.flipBearing(pendingBearing);
                pendingSide = "Flipped";
                refreshUi();
            }
        });
        bothWaysButton = MapUi.button(context, "Both ways", false, Theme.MAP_ACTION_MIN_W_DP, Theme.MAP_CHIP_DP, new Runnable() {
            @Override
            public void run() {
                pendingBearing = CameraFile.BEARING_UNKNOWN;
                pendingSide = "";
                refreshUi();
            }
        });
        dirRow.addView(flipButton, Ui.weighted(context, 1, false));
        dirRow.addView(bothWaysButton, Ui.weighted(context, 1, false));
        view.addView(dirRow, Ui.below(context, -1));

        moveButton = MapUi.button(context, "Move on map", false, Theme.MAP_ACTION_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                moving = !moving;
                refreshUi();
            }
        });
        view.addView(moveButton, Ui.below(context, -1));

        LinearLayout actionRow = Ui.row(context);
        saveButton = MapUi.button(context, "Save", true, Theme.MAP_ACTION_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                save();
            }
        });
        muteButton = MapUi.button(context, "Mute", false, Theme.MAP_ACTION_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                toggleMute();
            }
        });
        actionRow.addView(saveButton, Ui.wrap(context, false));
        actionRow.addView(muteButton, Ui.wrap(context, false));
        view.addView(actionRow, Ui.below(context, Theme.WINDOW_WRAP));

        deleteButton = MapUi.button(context, "Delete camera", false, Theme.MAP_ACTION_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                deleteCamera();
            }
        });
        view.addView(deleteButton, Ui.wrap(context, false));

        scroll.setVisibility(View.GONE);
    }

    View view() {
        return scroll;
    }

    boolean open() {
        return visible;
    }

    /** True while the next map tap should place or move the active camera and re-resolve its road-side facing. */
    boolean moving() {
        return visible && moving;
    }

    void close() {
        if (!visible && !moving) {
            return;
        }
        visible = false;
        moving = false;
        scroll.setVisibility(View.GONE);
        host.cameraClosed();
    }

    /** Takes over the sheet of the panel the page had before it was built again, with what was entered and not saved. */
    void takeOver(CameraMapPanel old) {
        if (old == null || !old.visible) {
            return;
        }
        moving = old.moving;
        addingNew = old.addingNew;
        sourceId = old.sourceId;
        sourceBuiltIn = old.sourceBuiltIn;
        sourceMuted = old.sourceMuted;
        pendingLatE6 = old.pendingLatE6;
        pendingLonE6 = old.pendingLonE6;
        pendingType = old.pendingType;
        pendingBearing = old.pendingBearing;
        pendingRoad = old.pendingRoad;
        pendingSide = old.pendingSide;
        visible = true;
        scroll.setVisibility(View.VISIBLE);
        refreshUi();
    }

    /** Opens the sheet for a newly placed camera from a map tap. */
    void showNew(MapCameraPlacement.Placement p) {
        addingNew = true;
        sourceBuiltIn = false;
        sourceId = 0;
        sourceMuted = false;
        moving = true;
        pendingLatE6 = p.latE6;
        pendingLonE6 = p.lonE6;
        pendingType = CameraFile.TYPE_FIXED;
        pendingBearing = p.bearing;
        pendingRoad = p.road;
        pendingSide = p.side;
        visible = true;
        scroll.setVisibility(View.VISIBLE);
        refreshUi();
    }

    /** Opens the sheet for an existing camera tapped on the map (built-in or user-added). */
    void showExisting(MapCameraPlacement.MapCamera c, String road) {
        addingNew = false;
        sourceBuiltIn = !c.user;
        sourceId = c.id;
        sourceMuted = c.muted;
        moving = false;
        pendingLatE6 = c.latE6;
        pendingLonE6 = c.lonE6;
        pendingType = c.redLight ? CameraFile.TYPE_RED_LIGHT : c.type;
        pendingBearing = c.bearing;
        pendingRoad = road == null ? "" : road;
        pendingSide = "";
        visible = true;
        scroll.setVisibility(View.VISIBLE);
        refreshUi();
    }

    /** Applies a new tap location while adding or moving a camera: position and facing follow the tapped road side. */
    void placeAt(MapCameraPlacement.Placement p) {
        pendingLatE6 = p.latE6;
        pendingLonE6 = p.lonE6;
        pendingBearing = p.bearing;
        pendingRoad = p.road;
        pendingSide = p.side;
        refreshUi();
    }

    private void refreshUi() {
        title.setText(addingNew ? "Add speed camera" : (sourceBuiltIn ? "Speed camera" : "Edit camera"));
        StringBuilder sb = new StringBuilder();
        if (!pendingRoad.isEmpty()) {
            sb.append(pendingRoad).append(" · ");
        }
        sb.append(CameraData.formatCoords(pendingLatE6, pendingLonE6));
        if (sourceBuiltIn) {
            sb.append(" · Built-in");
            if (sourceMuted) {
                sb.append(" (muted)");
            }
        } else if (!addingNew) {
            sb.append(" · My camera");
            if (sourceMuted) {
                sb.append(" (muted)");
            }
        }
        info.setText(Ui.label(sb.toString()));

        hint.setVisibility(moving ? View.VISIBLE : View.GONE);
        MapUi.mark(context, moveButton, moving, Theme.MAP_VISUAL_DP);
        moveButton.setText(moving ? "Tap map to place…" : "Move on map");

        for (int i = 0; i < typeChips.length; i++) {
            MapUi.mark(context, typeChips[i], Theme.MAP_CAM_TYPES[i] == pendingType, Theme.MAP_CHIP_DP);
        }

        String facing = "Travel direction: " + MapCameraPlacement.bearingLabel(pendingBearing);
        if (!pendingSide.isEmpty()) {
            facing += " (" + pendingSide + ")";
        }
        facingText.setText(Ui.label(facing));
        MapUi.mark(context, bothWaysButton, pendingBearing == CameraFile.BEARING_UNKNOWN, Theme.MAP_CHIP_DP);

        saveButton.setText(addingNew ? "Add camera" : (sourceBuiltIn ? "Save edit" : "Save"));
        muteButton.setVisibility(addingNew ? View.GONE : View.VISIBLE);
        muteButton.setText(sourceMuted ? "Unmute" : "Mute");
        deleteButton.setVisibility(!addingNew && !sourceBuiltIn ? View.VISIBLE : View.GONE);

        host.cameraPreview(pendingLatE6, pendingLonE6, pendingBearing, pendingType);
    }

    private void save() {
        List<CameraStore.UserCamera> users = prefs.camUsers();
        int today = Corrections.yyyymmdd(System.currentTimeMillis());
        long targetId = addingNew || sourceBuiltIn ? 0 : sourceId;
        CameraStore.UserCamera saved = CameraStore.saveUser(users, targetId, pendingLatE6, pendingLonE6, pendingType, pendingBearing, today);
        if (saved == null) {
            info.setText("My cameras list is full (500). Delete one first.");
            return;
        }
        prefs.setCamUsers(users);
        // Editing a built-in camera mutes the original read-only dataset entry so it does not double-alert
        if (sourceBuiltIn && !sourceMuted) {
            Set<Long> muted = prefs.camMuted();
            muted.add(sourceId);
            prefs.setCamMuted(muted);
        }
        host.camerasChanged();
        close();
    }

    private void toggleMute() {
        if (addingNew) {
            return;
        }
        sourceMuted = prefs.toggleCamMuted(sourceId);
        host.camerasChanged();
        refreshUi();
    }

    private void deleteCamera() {
        if (addingNew || sourceBuiltIn) {
            return;
        }
        List<CameraStore.UserCamera> users = prefs.camUsers();
        if (CameraStore.removeUser(users, sourceId)) {
            prefs.setCamUsers(users);
            Set<Long> muted = prefs.camMuted();
            if (muted.remove(sourceId)) {
                prefs.setCamMuted(muted);
            }
            host.camerasChanged();
            close();
        }
    }
}
