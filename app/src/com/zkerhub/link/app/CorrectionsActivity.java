package com.zkerhub.link.app;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Debug;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The owner's speed-limit corrections (DECISIONS S66, S68): the offline road map coloured by limit, where a tap on a road
 * opens its limit to edit; the list of edits, grouped by road; and a search by road name. Every change is written to the
 * edits file at once and a counter in the stored settings is moved, so a running drive reads the file again within a second.
 * It stays usable while driving: there is no lock. The map file is read and the geometry built on a thread of its own, so
 * the screen opens at once. The colours follow the Theme setting like the other screens. While it is in front with the Map tab shown it reads the head
 * unit's GPS for a you-are-here dot and a Centre on me button, shown only for a fix younger than a Theme time (ui-audit D-D, U6);
 * it never asks for the location permission.
 *
 * Map redesign B2 (Option A of map-proposal-11): a 48 dp top row (Back, the title, Map / Edits / Search), the map filling the rest
 * with the country background under the roads, the zoom pill top right, the legend card bottom left and the 420 dp editor sheet
 * docked right when a stretch is picked; a picked road is panned clear of the sheet. A turn of day or night does not recreate the
 * screen (M5): the views are made again for the new colours from what is already loaded, and the view, the pick, the chosen but
 * unsaved limit and the Coverage view are kept; the map file and the background are not read again.
 */
public final class CorrectionsActivity extends Activity implements MapView.Host, EditorPanel.Host, EditsList.Host, SearchPanel.Host, CameraMapPanel.Host, CameraEditsList.Host {
    private static final int MAP = 0;
    private static final int EDITS = 1;
    private static final int SEARCH = 2;
    private static int pendingTab = -1;

    /** Opens the Map Editor directly on the 2-column Edits tab (Speed limit + Speed camera edits). */
    static void openEdits(android.content.Context context) {
        pendingTab = EDITS;
        context.startActivity(new android.content.Intent(context, CorrectionsActivity.class));
    }
    private static final String[] TABS = {"Map", "Edits", "Search"};
    private static final float[] NO_LINES = new float[0];
    private static final String STATE = "tab and map view";
    private static final String UNDO_OVER = "undo time over";

    private AppPrefs prefs;
    private EditStore edits;
    private OsmLimits map;
    private MapGeometry geometry;
    private String viewingPackId;
    private List<PackMeta> installedPacks = new ArrayList<>();
    private TextView regionButton;
    private RegionDropMenu regionMenu;
    /** The load failed for want of memory, not because the file is damaged. */
    private volatile boolean outOfMemory;
    private Corrections corrections;
    private MapView mapView;
    /** The land of the country background, made once when the map is loaded; null when the file is missing or too big to hold. */
    private BackgroundPaths backdrop;
    private LegendView legend;
    private TextView camLegendNote;
    private LinearLayout legendCard;
    private TextView limitsSwitch;
    private TextView coverageSwitch;
    private FrameLayout.LayoutParams legendAt;
    private View centre;
    private boolean coverage;
    private LocationFreshness here;
    private GpsInputs gps;
    private ApproxLocation approx;
    private LinearLayout mapTab;
    private EditorPanel editor;
    private CameraMapPanel cameraEditor;
    private CameraFile cameraFile;
    private List<MapCameraPlacement.MapCamera> mapCameras = new ArrayList<>();
    private TextView camerasSwitch;
    private TextView addCamButton;
    private boolean camerasShown = true;
    private boolean addingCamera;
    private EditsList list;
    private CameraEditsList camEdits;
    /** Whether each edit still works: held here, so a new day or night keeps the answers. */
    private final EditHealth.Checker health = new EditHealth.Checker(new EditHealth.Checker.Threads() {
        @Override
        public void background(Runnable r) {
            new Thread(r).start();
        }

        @Override
        public void main(Runnable r) {
            runOnUiThread(r);
        }
    });
    /** {@link EditHealth#stamp} of the shown pack, to tell when it was replaced. */
    private String shownStamp = "";
    /** The latest load asked for: an earlier one that ends late is dropped. */
    private int loadTurn;
    /** A map is being read for this screen. */
    private boolean reading;
    private final MapCache.Listener mapListener = new MapCache.Listener() {
        @Override
        public void onPackChanged(PackMeta meta, OsmLimits limits, CameraFile cameras) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mapsChanged();
                }
            });
        }
    };
    private LinearLayout editsSplit;
    private SearchPanel search;
    private LinearLayout content;
    private LinearLayout tabs;
    private LinearLayout undoBar;
    private final UndoShow undoShow = new UndoShow(new Anim.Delay() {
        @Override
        public long ms() {
            return Theme.TOAST_MS;
        }
    }, new Runnable() {
        @Override
        public void run() {
            if (!closed && undoBar != null) {
                undoBar.setVisibility(View.GONE);
            }
        }
    }, Anim.poster());
    private SharedPreferences.OnSharedPreferenceChangeListener camPrefsListener;
    private LinearLayout notice;
    private TextView noticeText;
    private TextView restore;
    private TextView dismiss;
    private TextView undoText;
    private int tab;
    private boolean night;
    private int opacity;
    private float createDensity;
    private int createDensityDpi;
    private float builtDensity;
    private float builtFont;
    private boolean closed;
    /** The screen is in front: set by onResume and onPause. */
    private boolean resumed;
    /** What the screen before a recreate had: the tab, the map view and the selected record (S89a); read again when the map is loaded. */
    private double[] kept;
    /** The record of the stretch the editor shows, -1 for none. */
    private int selectedRecord = -1;
    /** Sorted record numbers the edits draw, whatever the zoom: those roads are always tappable (M14). */
    private int[] editedRecords = new int[0];
    /** The stretch the editor shows, kept by stretch (not by record number) while the page is made again for a new day or night. */
    private Corrections.Stretch selectedStretch;
    private String loadNote = "Loading the map…";

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        createDensity = dm.density;
        createDensityDpi = dm.densityDpi;
        prefs = new AppPrefs(this);
        applyTheme();
        here = new LocationFreshness(new LocationFreshness.Listener() {
            @Override
            public void moved() {
                showMe();
            }
        });
        here.setApprox(ApproxLocation.cached(this));
        kept = saved == null ? null : saved.getDoubleArray(STATE);
        undoShow.keepOver(saved != null && saved.getBoolean(UNDO_OVER));
        tab = Recreate.tab(kept, TABS.length);
        if (saved == null && pendingTab >= 0 && pendingTab < TABS.length) {
            tab = pendingTab;
        }
        pendingTab = -1;
        edits = EditStore.open(getFilesDir());
        edits.load();
        installedPacks = MapCache.choosable(this);
        viewingPackId = MapCache.activeId(this);
        cameraFile = CameraData.load(this);
        build();
        showTab(tab);
        loadRegion(viewingPackId);
        MapCache.addListener(mapListener);
    }

    /** A map was installed, updated, removed, switched off or switched to (R24). */
    private void mapsChanged() {
        if (closed) {
            return;
        }
        installedPacks = MapCache.choosable(this);
        updateRegionButton();
        health.invalidate();
        if (installedPacks.isEmpty() && corrections != null) {
            loadRegion(null);
            return;
        }
        String to = EditHealth.toShow(corrections != null, reading, viewingPackId, shownStamp, installedPacks, MapCache.activeId(this));
        if (to != null) {
            loadRegion(to);
        } else if (corrections != null) {
            checkEdits();
            list.refresh();
        }
    }

    private void checkEdits() {
        final String shownId = viewingPackId;
        final Context app = this;
        final PackStore store = PackStore.open(getFilesDir());
        final PackMeta bundled = MapCache.bundledMeta(this);
        health.check(map, String.valueOf(shownId), edits.all(), new EditHealth.Others() {
            @Override
            public List<EditHealth.Source> list() {
                return EditHealth.sources(store, shownId, bundled, new EditHealth.Maps() {
                    @Override
                    public OsmLimits held(String id) {
                        return MapCache.held(id);
                    }

                    @Override
                    public long limitsBytes(String id) throws IOException {
                        return MapCache.limitsBytes(app, id);
                    }

                    @Override
                    public boolean roomFor(long bytes) {
                        return PackStore.roomFor(((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryClass(),
                                Debug.getRuntimeStat("art.gc.bytes-allocated"), Debug.getRuntimeStat("art.gc.bytes-freed"), bytes);
                    }

                    @Override
                    public OsmLimits load(String id) throws IOException {
                        return MapCache.limitsOf(app, id);
                    }
                });
            }
        }, new Runnable() {
            @Override
            public void run() {
                if (!closed && list != null) {
                    list.refresh();
                }
            }
        });
    }

    @Override
    public EditHealth.Answer health(EditStore.Edit e) {
        return health.answer(e, String.valueOf(viewingPackId));
    }

    private void loadRegion(final String packId) {
        viewingPackId = packId;
        final int turn = ++loadTurn;
        shownStamp = EditHealth.stamp(findInstalledPack(packId));
        health.invalidate();
        map = null;
        geometry = null;
        corrections = null;
        backdrop = null;
        mapTab = null;
        loadNote = MapLayout.loading(installedPacks, packId);
        outOfMemory = false;
        reading = true;
        updateRegionButton();
        showTab(tab);
        final boolean listed = MapLayout.opens(installedPacks, packId);
        MapGeometry.loadAsync(new MapGeometry.Source() {
            @Override
            public OsmLimits open() {
                MapCache.LoadedPack loaded = listed ? MapCache.loadPack(CorrectionsActivity.this, packId) : null;
                cameraFile = loaded == null ? null : loaded.cameras;
                return loaded == null ? null : loaded.limits;
            }
        }, new MapGeometry.Outcome() {
            @Override
            public void ready(final OsmLimits loaded, final MapGeometry built, final int status) {
                outOfMemory = status == MapGeometry.MEMORY;
                BackgroundPaths made = null;
                if (built != null) {
                    try {
                        MapBackground bg = MapFile.loadBackground(CorrectionsActivity.this, packId, built);
                        made = bg == null ? null : new BackgroundPaths(bg);
                    } catch (OutOfMemoryError e) {
                        made = null;
                    }
                }
                final BackgroundPaths paths = made;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!closed && turn == loadTurn) {
                            reading = false;
                            backdrop = paths;
                            loaded(loaded, built);
                        }
                    }
                });
            }
        });
    }

    private void updateRegionButton() {
        if (regionButton == null) {
            return;
        }
        if (installedPacks.size() <= 1) {
            regionButton.setVisibility(View.GONE);
            return;
        }
        String label = "Map";
        for (PackMeta p : installedPacks) {
            if (p.id.equals(viewingPackId)) {
                label = p.name;
                break;
            }
        }
        regionButton.setText(label + " ▾");
        regionButton.setVisibility(View.VISIBLE);
    }

    private void toggleRegionMenu() {
        installedPacks = MapCache.choosable(this);
        if (installedPacks.size() <= 1 || regionMenu == null) {
            return;
        }
        if (regionMenu.isOpen()) {
            regionMenu.close();
            return;
        }
        regionMenu.open(regionButton, installedPacks, viewingPackId, new RegionDropMenu.Pick() {
            @Override
            public void onPick(PackMeta p) {
                if (!p.id.equals(viewingPackId)) {
                    loadRegion(p.id);
                }
            }
        });
    }

    private void applyTheme() {
        Options o = prefs.options();
        night = Theme.nightFor(o.theme, getResources().getConfiguration().uiMode);
        opacity = o.opacity;
        Theme.apply(night, o.opacity);
    }

    /** The map file and its geometry are ready (or could not be read). */
    private void loaded(OsmLimits m, MapGeometry g) {
        if (g == null) {
            loadNote = outOfMemory ? "Not enough memory to open the map." : "The map could not be read.";
        } else {
            map = m;
            geometry = g;
            corrections = new Corrections(m, edits);
            assemble();
            checkEdits();
            putBack();
            showMe();
        }
        showTab(tab);
    }

    private PackMeta findInstalledPack(String id) {
        if (id == null) {
            return null;
        }
        for (PackMeta p : installedPacks) {
            if (id.equals(p.id)) {
                return p;
            }
        }
        return null;
    }

    /** The dot and the Centre on me button follow the live GPS fix, or fall back to the approximate car location with a glowing estimate circle when underground. */
    private void showMe() {
        CarInputs.Fix live = here.fix();
        CarInputs.Fix f = here.displayFix();
        if (mapView != null && geometry != null) {
            if (f == null) {
                mapView.clearMe();
            } else {
                double mx = geometry.xOf(f.lon);
                double my = geometry.yOf(f.lat);
                if (live != null) {
                    mapView.setMe(mx, my);
                } else {
                    mapView.setMeApprox(mx, my, f.accuracyM);
                }
                PackMeta viewing = findInstalledPack(viewingPackId);
                if (viewing == null || viewing.inBounds(f.lat, f.lon)) {
                    mapView.focusMeOnce(mx, my);
                }
            }
        }
        if (centre != null) {
            centre.setVisibility(LocationFreshness.meVisibility(f));
        }
    }

    /** Pans to the fix (live or approximate) and keeps the zoom; once, and the map does not follow. */
    private void centreOnMe() {
        CarInputs.Fix f = here.displayFix();
        if (f != null && mapView != null && geometry != null) {
            mapView.centreOn(geometry.xOf(f.lon), geometry.yOf(f.lat));
        }
    }

    /** The legend card shows what the map draws now: the limit groups (no tag only while the grey lines are drawn), or Tagged and No tag in the Coverage view. */
    private void refreshLegend() {
        if (legend != null && mapView != null) {
            legend.show(MapView.legendLabels(coverage, mapView.greyShown()), MapView.legendColours(coverage, mapView.greyShown()));
        }
    }

    /** The Limits / Coverage switch: the same roads in the other colours; nothing is read again. */
    private void chooseCoverage(boolean on) {
        coverage = on;
        mapView.setCoverage(on);
        MapUi.mark(this, limitsSwitch, !on, Theme.MAP_VISUAL_DP);
        MapUi.mark(this, coverageSwitch, on, Theme.MAP_VISUAL_DP);
        refreshLegend();
    }

    /** The legend's room follows the sheet: it ends at the sheet's left edge while the sheet is shown, else at the pill. */
    private void syncSheet() {
        if (legendAt != null) {
            legendAt.rightMargin = Ui.dp(this, MapLayout.legendRightMargin(editor.open()));
            if (cameraEditor != null && cameraEditor.open()) {
                legendAt.rightMargin = Ui.dp(this, MapLayout.legendRightMargin(true));
            }
            legend.requestLayout();
        }
    }

    /** The map view and the selected stretch of the screen before a recreate, once, now that the map is loaded. */
    private void putBack() {
        if (Recreate.hasView(kept)) {
            mapView.viewport().restore(Recreate.centreX(kept), Recreate.centreY(kept), Recreate.scale(kept));
            mapView.viewChanged();
        }
        int record = Recreate.selected(kept);
        if (record >= 0 && record < map.recordCount()) {
            editor.show(Collections.singletonList(corrections.stretchOf(record)), "");
        }
        kept = null;
    }

    /** The map page, the editor sheet, the list and the search box, for the Theme of the moment, from what is loaded. */
    private void assemble() {
        mapView = new MapView(this, geometry, backdrop, this);
        mapView.setCoverage(coverage);
        mapView.setCamerasShown(camerasShown);
        editor = new EditorPanel(this, corrections, this);
        cameraEditor = new CameraMapPanel(this, prefs, this);
        list = new EditsList(this, corrections, this);
        camEdits = new CameraEditsList(this, prefs, map, geometry, this);
        editsSplit = Ui.row(this);
        LinearLayout leftCol = Ui.column(this);
        leftCol.addView(Ui.text(this, "Speed limit edits", true, false));
        leftCol.addView(list.view(), new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout rightCol = Ui.column(this);
        rightCol.addView(Ui.text(this, "Speed camera edits", true, false));
        rightCol.addView(camEdits.view(), new LinearLayout.LayoutParams(-1, 0, 1));
        editsSplit.addView(leftCol, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams rightAt = new LinearLayout.LayoutParams(0, -1, 1);
        rightAt.leftMargin = Ui.dp(this, Theme.COLUMN_GUTTER_DP);
        editsSplit.addView(rightCol, rightAt);
        search = new SearchPanel(this, corrections, this);
        FrameLayout frame = new FrameLayout(this);
        frame.addView(mapView, new FrameLayout.LayoutParams(-1, -1));
        // The legend card, bottom left; its room ends at the pill, or at the sheet while the sheet is shown
        legend = new LegendView(this, getResources().getConfiguration().fontScale);
        legendAt = new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.GRAVITY_LEFT_BOTTOM);
        legendAt.leftMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        legendAt.bottomMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        legendAt.rightMargin = Ui.dp(this, MapLayout.legendRightMargin(false));
        // The card: a Limits / Coverage switch on top (48 dp to touch), the entries under it
        legendCard = Ui.column(this);
        legendCard.setBackground(Ui.edged(this, Theme.mapLegendBg));
        int notePad = Ui.dp(this, Theme.TARGET_GAP_DP);
        LinearLayout choose = Ui.row(this);
        choose.setPadding(notePad, notePad, notePad, 0);
        limitsSwitch = MapUi.button(this, "Limits", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                chooseCoverage(false);
            }
        });
        coverageSwitch = MapUi.button(this, "Coverage", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                chooseCoverage(true);
            }
        });
        choose.addView(limitsSwitch, Ui.wrap(this, false));
        choose.addView(coverageSwitch, Ui.wrap(this, false));
        legendCard.addView(choose);
        legendCard.addView(legend);
        camLegendNote = Ui.text(this, "→ Arrow = direction of travel", false, true);
        camLegendNote.setPadding(notePad, 0, notePad, notePad);
        camLegendNote.setVisibility(camerasShown ? View.VISIBLE : View.GONE);
        legendCard.addView(camLegendNote);
        MapUi.mark(this, limitsSwitch, !coverage, Theme.MAP_VISUAL_DP);
        MapUi.mark(this, coverageSwitch, coverage, Theme.MAP_VISUAL_DP);
        frame.addView(legendCard, legendAt);
        // The zoom pill, top right: larger tap-friendly +, -, All, and GPS arrow my-location button (only with a fresh fix)
        LinearLayout pill = Ui.column(this);
        pill.setBackground(MapUi.shape(this, Theme.surface, Theme.MAP_VISUAL_DP));
        pill.addView(MapUi.zoomCell(this, "+", new Runnable() {
            @Override
            public void run() {
                mapView.zoomBy(Theme.MAP_ZOOM_STEP);
            }
        }));
        pill.addView(MapUi.zoomCell(this, "−", new Runnable() {
            @Override
            public void run() {
                mapView.zoomBy(1 / Theme.MAP_ZOOM_STEP);
            }
        }));
        pill.addView(MapUi.cell(this, "All", new Runnable() {
            @Override
            public void run() {
                mapView.fit();
            }
        }));
        centre = MapUi.gpsCell(this, new Runnable() {
            @Override
            public void run() {
                centreOnMe();
            }
        });
        centre.setVisibility(View.GONE);
        pill.addView(centre);
        FrameLayout.LayoutParams pillAt = new FrameLayout.LayoutParams(Ui.dp(this, Theme.MAP_PILL_W_DP), Theme.WINDOW_WRAP, Theme.GRAVITY_RIGHT_TOP);
        pillAt.topMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP - MapLayout.pad());
        pillAt.rightMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP - MapLayout.pad() - Theme.MAP_PILL_ICON_DP / Theme.HALF_DIV / Theme.HALF_DIV);
        frame.addView(pill, pillAt);
        // Top-left camera controls: show/hide speed cameras and enter add-camera placement mode (48 dp MapUi targets)
        LinearLayout camBar = Ui.row(this);
        camBar.setBackground(Ui.edged(this, Theme.mapLegendBg));
        camerasSwitch = MapUi.button(this, "Cameras", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                toggleCamerasShown();
            }
        });
        addCamButton = MapUi.button(this, "+ Camera", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                toggleAddCamera();
            }
        });
        camBar.addView(camerasSwitch, Ui.wrap(this, false));
        camBar.addView(addCamButton, Ui.wrap(this, false));
        MapUi.mark(this, camerasSwitch, camerasShown, Theme.MAP_VISUAL_DP);
        MapUi.mark(this, addCamButton, addingCamera, Theme.MAP_VISUAL_DP);
        FrameLayout.LayoutParams camBarAt = new FrameLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP, Theme.WINDOW_GRAVITY_LEFT);
        camBarAt.leftMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        camBarAt.topMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        frame.addView(camBar, camBarAt);
        // The editor sheet, top right, left of the pill; as tall as its content, never past the map less a gap above and below
        FrameLayout.LayoutParams sheetAt = new FrameLayout.LayoutParams(Ui.dp(this, Theme.MAP_SHEET_W_DP), Theme.WINDOW_WRAP, Theme.GRAVITY_RIGHT_TOP);
        sheetAt.topMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        sheetAt.bottomMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        sheetAt.rightMargin = Ui.dp(this, MapLayout.sheetRightMargin());
        frame.addView(editor.view(), sheetAt);
        FrameLayout.LayoutParams camSheetAt = new FrameLayout.LayoutParams(Ui.dp(this, Theme.MAP_SHEET_W_DP), Theme.WINDOW_WRAP, Theme.GRAVITY_RIGHT_TOP);
        camSheetAt.topMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        camSheetAt.bottomMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
        camSheetAt.rightMargin = Ui.dp(this, MapLayout.sheetRightMargin());
        frame.addView(cameraEditor.view(), camSheetAt);
        mapTab = Ui.column(this);
        mapTab.addView(frame, new LinearLayout.LayoutParams(-1, -1));
        refreshLegend();
        refreshEdited();
        refreshCameras();
    }

    /** The whole screen for the Theme of the moment. */
    private void build() {
        builtDensity = getResources().getDisplayMetrics().density;
        builtFont = getResources().getConfiguration().fontScale;
        RailWindow.paintBars(this);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Theme.pageBg);
        int pad = Ui.dp(this, Theme.PAGE_PAD_DP);
        root.setPadding(pad, pad, pad, pad);

        // One 48 dp row: Back, the title, and Map / Edits / Search on the right (Option A)
        LinearLayout top = Ui.row(this);
        top.setMinimumHeight(Ui.dp(this, Theme.MAP_TOP_ROW_DP));
        top.addView(MapUi.button(this, "‹ Back", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        }));
        TextView title = Ui.title(this, "Map and corrections");
        title.setPadding(Ui.dp(this, Theme.TARGET_GAP_DP), 0, 0, 0);
        top.addView(title, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        regionButton = MapUi.button(this, "", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                toggleRegionMenu();
            }
        });
        top.addView(regionButton, Ui.wrap(this, false));
        updateRegionButton();
        TextView mapSettingsBtn = MapUi.button(this, "Settings", false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
            @Override
            public void run() {
                prefs.setSettingsPage(SettingsPages.MAPS);
                startActivity(new Intent(CorrectionsActivity.this, SettingsActivity.class));
            }
        });
        LinearLayout.LayoutParams msAt = Ui.wrap(this, false);
        msAt.leftMargin = Ui.dp(this, Theme.TARGET_GAP_DP);
        top.addView(mapSettingsBtn, msAt);
        tabs = Ui.row(this);
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            tabs.addView(MapUi.button(this, TABS[i], false, Theme.MAP_SEGMENT_MIN_W_DP, Theme.MAP_VISUAL_DP, new Runnable() {
                @Override
                public void run() {
                    showTab(t);
                }
            }), Ui.wrap(this, false));
        }
        tabs.setPadding(Ui.dp(this, Theme.TARGET_GAP_DP), 0, 0, 0);
        top.addView(tabs);
        root.addView(top);

        notice = Ui.row(this);
        noticeText = Ui.text(this, "", false, true);
        notice.addView(noticeText, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        restore = Ui.button(this, "Restore backup", false, new Runnable() {
            @Override
            public void run() {
                if (edits.restoreBackup()) {
                    changed();
                }
            }
        });
        notice.addView(restore);
        dismiss = Ui.button(this, "Dismiss", false, new Runnable() {
            @Override
            public void run() {
                edits.dismissBackup();
                refreshNotice();
            }
        });
        LinearLayout.LayoutParams apart = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
        apart.leftMargin = Ui.dp(this, Theme.TARGET_GAP_DP);
        notice.addView(dismiss, apart);
        root.addView(notice, Ui.below(this, -1));

        content = Ui.column(this);
        root.addView(content, Ui.bodyAt(this));

        undoBar = Ui.row(this);
        undoBar.setBackground(Ui.box(this, Theme.surface));
        int gap = Ui.dp(this, Theme.GAP_DP);
        undoBar.setPadding(gap + gap, gap, gap, gap);
        undoText = Ui.text(this, "", false, false);
        undoBar.addView(undoText, new LinearLayout.LayoutParams(0, Theme.WINDOW_WRAP, 1));
        undoBar.addView(Ui.button(this, "Undo", true, new Runnable() {
            @Override
            public void run() {
                if (edits.undo()) {
                    changed();
                }
            }
        }));
        root.addView(undoBar, Ui.below(this, -1));
        FrameLayout outer = new FrameLayout(this);
        outer.addView(root, new FrameLayout.LayoutParams(-1, -1));
        regionMenu = new RegionDropMenu(this);
        outer.addView(regionMenu.view(), new FrameLayout.LayoutParams(-1, -1));
        setContentView(outer);
        refreshNotice();
        refreshUndo();
    }

    private void showTab(int t) {
        tab = t;
        for (int i = 0; i < tabs.getChildCount(); i++) {
            MapUi.mark(this, (TextView) tabs.getChildAt(i), i == tab, Theme.MAP_VISUAL_DP);
        }
        detach(mapTab);
        if (editsSplit != null) {
            detach(editsSplit);
            detach(search.view());
        }
        content.removeAllViews();
        if (corrections == null) {
            // At the top of the map area, centred (R64)
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(Theme.WINDOW_WRAP, Theme.WINDOW_WRAP);
            at.gravity = Theme.GRAVITY_CENTER_HORIZONTAL;
            at.topMargin = Ui.dp(this, Theme.MAP_OVERLAY_GAP_DP);
            content.addView(Ui.text(this, loadNote, false, true), at);
        } else if (tab == MAP) {
            content.addView(mapTab, new LinearLayout.LayoutParams(-1, -1));
        } else if (tab == EDITS) {
            list.opened();
            camEdits.refresh();
            content.addView(editsSplit, new LinearLayout.LayoutParams(-1, -1));
        } else {
            content.addView(search.view(), new LinearLayout.LayoutParams(-1, -1));
        }
        syncPosition();
        if (mapView != null) {
            syncSheet();
        }
    }

    /** The position is read, and its age checked, only while the screen is in front and the Map tab is shown; this is the one place that starts or stops them. */
    private void syncPosition() {
        boolean want = LocationFreshness.wanted(resumed, tab == MAP);
        if (want && gps == null) {
            gps = new GpsInputs(this);
            gps.start(here);
            approx = new ApproxLocation(this);
            approx.start(new ApproxLocation.Listener() {
                @Override
                public void onApprox(CarInputs.Fix fix) {
                    here.setApprox(fix);
                }
            });
            here.start();
        } else if (!want && gps != null) {
            here.stop();
            gps.stop();
            gps = null;
            if (approx != null) {
                approx.stop();
                approx = null;
            }
        }
    }

    private static void detach(View v) {
        if (v != null && v.getParent() instanceof LinearLayout) {
            ((LinearLayout) v.getParent()).removeView(v);
        }
    }

    private void refreshNotice() {
        // The backup choice stays until the owner restores it or dismisses it, however many edits are made meanwhile
        boolean unresolved = edits.unresolved();
        boolean failed = edits.saveFailed();
        notice.setVisibility(unresolved || failed ? View.VISIBLE : View.GONE);
        String text = unresolved ? "The corrections file was damaged, so the list started empty. The damaged file is kept, and so is the backup." : "";
        if (failed) {
            text += (text.isEmpty() ? "" : " ") + "Could not write the corrections file. The change is kept until the app closes; the drive keeps the saved edits.";
        }
        noticeText.setText(Ui.label(text));
        restore.setVisibility(unresolved && edits.backupAvailable() ? View.VISIBLE : View.GONE);
        dismiss.setVisibility(unresolved ? View.VISIBLE : View.GONE);
    }

    private void refreshUndo() {
        if (regionMenu != null) {
            regionMenu.close();
        }
        boolean show = undoShow.show(edits.canUndo());
        undoBar.setVisibility(show ? View.VISIBLE : View.GONE);
        undoText.setText(Ui.label(edits.undoText()));
    }

    /** The lines of every edit, drawn over the map. */
    private void refreshEdited() {
        int[] records = corrections.recordsOf(edits.all());
        editedRecords = records.clone();
        Arrays.sort(editedRecords);
        mapView.setEdited(geometry.segmentsOf(records));
    }

    /** Reloads built-in + user cameras into the map layer and edits list. */
    private void refreshCameras() {
        if (geometry != null && mapView != null) {
            mapCameras = MapCameraPlacement.collect(cameraFile, prefs.camUsers(), prefs.camMuted(), geometry);
            mapView.setCameras(mapCameras);
        }
        if (camEdits != null) {
            camEdits.refresh();
        }
    }

    private void toggleCamerasShown() {
        camerasShown = !camerasShown;
        if (mapView != null) {
            mapView.setCamerasShown(camerasShown);
        }
        if (camerasSwitch != null) {
            MapUi.mark(this, camerasSwitch, camerasShown, Theme.MAP_VISUAL_DP);
        }
        if (camLegendNote != null) {
            camLegendNote.setVisibility(camerasShown ? View.VISIBLE : View.GONE);
        }
        if (!camerasShown) {
            addingCamera = false;
            if (addCamButton != null) {
                MapUi.mark(this, addCamButton, false, Theme.MAP_VISUAL_DP);
            }
            if (cameraEditor != null) {
                cameraEditor.close();
            }
        }
    }

    private void toggleAddCamera() {
        addingCamera = !addingCamera;
        if (addingCamera && !camerasShown) {
            camerasShown = true;
            if (mapView != null) {
                mapView.setCamerasShown(true);
            }
            if (camerasSwitch != null) {
                MapUi.mark(this, camerasSwitch, true, Theme.MAP_VISUAL_DP);
            }
        }
        if (addingCamera && editor != null) {
            editor.show(new ArrayList<Corrections.Stretch>(), "");
        }
        if (addingCamera && cameraEditor != null) {
            cameraEditor.close();
        }
        if (addCamButton != null) {
            MapUi.mark(this, addCamButton, addingCamera, Theme.MAP_VISUAL_DP);
            addCamButton.setText(addingCamera ? "Tap road…" : "+ Camera");
        }
    }

    @Override
    public void tapped(double lat, double lon, double radiusM) {
        if (addingCamera) {
            addingCamera = false;
            if (addCamButton != null) {
                MapUi.mark(this, addCamButton, false, Theme.MAP_VISUAL_DP);
                addCamButton.setText("+ Camera");
            }
            MapCameraPlacement.Placement p = MapCameraPlacement.resolve(map, geometry, lat, lon, radiusM);
            editor.show(new ArrayList<Corrections.Stretch>(), "");
            cameraEditor.showNew(p);
            syncSheet();
            return;
        }
        if (cameraEditor != null && cameraEditor.moving()) {
            MapCameraPlacement.Placement p = MapCameraPlacement.resolve(map, geometry, lat, lon, radiusM);
            cameraEditor.placeAt(p);
            return;
        }
        if (camerasShown && !mapCameras.isEmpty()) {
            MapCameraPlacement.MapCamera hit = MapCameraPlacement.hitTest(mapCameras, geometry.xOf(lon), geometry.yOf(lat), mapView.cameraHitRadiusM());
            if (hit != null) {
                editor.show(new ArrayList<Corrections.Stretch>(), "");
                String road = MapCameraPlacement.nearestRoad(map, geometry, hit.latE6 / Theme.MAP_CAM_MICRO, hit.lonE6 / Theme.MAP_CAM_MICRO);
                cameraEditor.showExisting(hit, road);
                syncSheet();
                return;
            }
        }
        if (cameraEditor != null && cameraEditor.open()) {
            cameraEditor.close();
        }
        // Only drawn roads are candidates, chosen before the cap (M13, M14)
        List<Corrections.Stretch> found = corrections.at(lat, lon, radiusM, Theme.MAP_CANDIDATES, mapView.greyShown(), editedRecords);
        editor.show(found, found.isEmpty() ? "No road here. Tap closer to a road." : "");
    }

    @Override
    public void camerasChanged() {
        refreshCameras();
        if (camEdits != null) {
            camEdits.refresh();
        }
    }

    @Override
    public void showCameraOnMap(CameraStore.UserCamera u) {
        if (u == null || geometry == null || mapView == null) {
            return;
        }
        showTab(MAP);
        if (!camerasShown) {
            toggleCamerasShown();
        }
        double x = geometry.xOf(u.lonE6 / Theme.MAP_CAM_MICRO);
        double y = geometry.yOf(u.latE6 / Theme.MAP_CAM_MICRO);
        mapView.showPoint(x, y, Theme.MAP_OPEN_ME_RADIUS_M);
        editor.show(new ArrayList<Corrections.Stretch>(), "");
        java.util.Set<Long> muted = prefs.camMuted();
        MapCameraPlacement.MapCamera mc = new MapCameraPlacement.MapCamera(u.id, true, u.latE6, u.lonE6, (float) x, (float) y,
                u.type, u.type == CameraFile.TYPE_RED_LIGHT, u.bearing, muted.contains(u.id));
        String road = MapCameraPlacement.nearestRoad(map, geometry, u.latE6 / Theme.MAP_CAM_MICRO, u.lonE6 / Theme.MAP_CAM_MICRO);
        cameraEditor.showExisting(mc, road);
        syncSheet();
    }

    @Override
    public void cameraPreview(int latE6, int lonE6, int bearing, int type) {
        if (mapView != null && geometry != null) {
            double x = geometry.xOf(lonE6 / Theme.MAP_CAM_MICRO);
            double y = geometry.yOf(latE6 / Theme.MAP_CAM_MICRO);
            mapView.setSelectedCamera(x, y, bearing, type);
            mapView.keepClear(new double[] {x, y, x, y}, true);
        }
        syncSheet();
    }

    @Override
    public void cameraClosed() {
        if (mapView != null) {
            mapView.clearSelectedCamera();
        }
        syncSheet();
    }

    @Override
    public void selected(Corrections.Stretch s) {
        selectedRecord = s == null ? -1 : s.records[0];
        selectedStretch = s;
        mapView.setSelected(s == null ? NO_LINES : geometry.segmentsOf(s.records));
        syncSheet();
        if (s != null) {
            // The sheet covers the right of the map: a road picked there is moved clear of it, once (M4 C2)
            mapView.keepClear(MapGeometry.bounds(geometry.segmentsOf(s.records)), true);
        }
    }

    @Override
    public void greyChanged(boolean shown) {
        refreshLegend();
    }

    /** An edit was made, changed, removed or undone: tell the drive, and redraw everything that shows edits. */
    @Override
    public void changed() {
        // A save that failed leaves the file as it was, so the drive is not told and keeps the edits it has
        if (!edits.saveFailed()) {
            prefs.editsChanged();
        }
        refreshNotice();
        undoShow.changed();
        refreshUndo();
        if (corrections != null) {
            refreshEdited();
            editor.refresh();
            checkEdits();
            list.refresh();
            search.refresh();
        }
    }

    @Override
    public void open(Corrections.Stretch s) {
        showTab(MAP);
        mapView.showBox(MapGeometry.bounds(geometry.segmentsOf(s.records)));
        editor.show(Collections.singletonList(s), "");
    }

    @Override
    public void showOnMap(EditStore.Edit e) {
        int record = Corrections.recordOf(map, e);
        if (record >= 0) {
            open(corrections.stretchOf(record));
        }
    }

    @Override
    public void searchFor(String road) {
        showTab(SEARCH);
        search.setQuery(road);
    }

    private boolean builtMetricsDiffer() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        return MetricsLog.scaleDiffers(builtDensity, builtFont, m.density, getResources().getConfiguration().fontScale);
    }

    /** The appearance was changed in Settings, over this screen: no configuration change says so. */
    private boolean appearanceDiffers() {
        Options o = prefs.options();
        return Theme.nightFor(o.theme, getResources().getConfiguration().uiMode) != night || o.opacity != opacity;
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        RailWindow.restoreDensity(getResources(), createDensity, createDensityDpi);
        Options o = prefs.options();
        boolean nightNow = Theme.nightFor(o.theme, getResources().getConfiguration().uiMode);
        if (nightNow != night || builtMetricsDiffer()) {
            retheme();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && builtMetricsDiffer()) {
            retheme();
        }
    }

    /**
     * Day or night changed (M5): no recreate and no reading again. The colours are set, the views are made again from the map, the
     * geometry and the background that are already loaded, and what the owner had is put back: the view, the stretch picked (by
     * stretch, not by record number), the limit chosen but not saved, the camera sheet, the search text, the Coverage view and the tab.
     */
    private void retheme() {
        MapViewport v = mapView == null ? null : mapView.viewport();
        double[] view = v == null ? null : new double[] {v.centreX(), v.centreY(), v.scale()};
        Corrections.Stretch pick = selectedStretch;
        int chosen = editor == null ? 0 : editor.pendingValue();
        CameraMapPanel sheet = cameraEditor;
        String query = search == null ? "" : search.query();
        if (mapView != null) {
            mapView.stopMotion();
        }
        applyTheme();
        build();
        if (corrections != null) {
            assemble();
            if (view != null) {
                mapView.restoreView(view[0], view[1], view[2]);
            }
            if (pick != null) {
                editor.show(Collections.singletonList(pick), "");
                editor.restorePending(chosen);
            }
            cameraEditor.takeOver(sheet);
            if (addingCamera) {
                addCamButton.setText("Tap road…");
            }
            if (!query.isEmpty()) {
                search.setQuery(query);
            }
            showMe();
        }
        showTab(tab);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean(UNDO_OVER, undoShow.over());
        if (mapView == null) {
            // Recreated again before the map was loaded: what was kept stays kept
            out.putDoubleArray(STATE, kept != null ? kept : Recreate.map(tab, 0, 0, 0, -1));
            return;
        }
        MapViewport v = mapView.viewport();
        out.putDoubleArray(STATE, Recreate.map(tab, v.centreX(), v.centreY(), v.scale(), selectedRecord));
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppStart.started();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AppStart.resumed(this, null);
        resumed = true;
        undoShow.resume();
        refreshUndo();
        if (appearanceDiffers() || builtMetricsDiffer()) {
            retheme();
        }
        if (camPrefsListener == null) {
            camPrefsListener = new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override
                public void onSharedPreferenceChanged(SharedPreferences sp, String key) {
                    if (SettingsCodec.CAM_USER_LIST.equals(key) || SettingsCodec.CAM_MUTED.equals(key)) {
                        refreshCameras();
                    }
                }
            };
        }
        prefs.listen(camPrefsListener);
        installedPacks = MapCache.choosable(this);
        updateRegionButton();
        refreshCameras();
        syncPosition();
    }

    @Override
    protected void onPause() {
        resumed = false;
        if (camPrefsListener != null) {
            prefs.unlisten(camPrefsListener);
        }
        undoShow.pause();
        if (regionMenu != null) {
            regionMenu.close();
        }
        if (mapView != null) {
            mapView.stopMotion();
        }
        syncPosition();
        super.onPause();
    }

    @Override
    protected void onStop() {
        AppStart.stopped(this);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        closed = true;
        MapCache.removeListener(mapListener);
        health.invalidate();
        undoShow.pause();
        if (regionMenu != null) {
            regionMenu.close();
        }
        super.onDestroy();
    }
}
