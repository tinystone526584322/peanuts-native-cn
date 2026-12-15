package dev.nxnative.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int PICK_GAME = 1, PICK_PACK = 2, PICK_DLL = 3, PICK_DRIVER = 4, PICK_NUP = 5, PICK_NUP_HERE = 6;

    private final List<Game> games = new ArrayList<>();
    private LinearLayout gameBox;
    private BananaBackgroundView bananas;
    private TextView poppedText;
    private Ui.Setting overlayRow, resRow, capRow, upsRow, sharpRow, drsRow, lsfgRow, gpuRow, updateRow, timeRow;
    private boolean resumed, settingsPage;
    private boolean advancedOpen;
    private String advancedTitleId, advancedName;
    private Game settingsGame;
    private dev.peanuts.ui.PagePlace libraryPlace;
    private String libraryCover;
    private boolean merged;
    private File pendingGame;
    private String pendingId;
    private File pendingPackPick;

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(dev.peanuts.ui.LocaleHelper.wrap(base));
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Prefs.dropXboxSwap(this);
        if (saved != null) settingsPage = saved.getBoolean("settings");
        if (saved != null && saved.getString("game_settings") != null)
            for (Game g : Game.load(this)) if (g.gameDir.equals(saved.getString("game_settings")) && !GameList.otherProgram(g.titleId, saved.getString("game_settings_id"), g.gameDir)) { settingsGame = g; break; }
        FrameLayout frame = new FrameLayout(this);
        bananas = new BananaBackgroundView(this);
        bananas.stopWhenIdle();
        frame.addView(bananas, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        bananas.setOnPop(() -> {
            long n = Prefs.addBananaPopped(this);
            bananas.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            if (poppedText != null) poppedText.setText(poppedLine(n));
        });
        dev.peanuts.ui.BottomScreen.onPop(this, () -> { long n = Prefs.addBananaPopped(this); if (poppedText != null) poppedText.setText(poppedLine(n)); });
        setContentView(frame);
        PadFocus.watch(getWindow());
        build();
        if (!onHome()) dev.peanuts.ui.PagePlace.restore(saved, pageScroll());
        if (saved == null) { setIntent(gated(getIntent())); fromIntent(getIntent()); if (!dev.peanuts.GameReturn.back(this, getIntent())) dev.peanuts.users.WhoPlaysActivity.appOpened(this, getIntent()); }
        GpuGl.probe(this, () -> { if (!isFinishing() && settingsGame != null) gameSettingsAgain(); });
        Updater.onStart(this);
        dev.peanuts.ctl.Ctl.attach(this);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("settings", settingsPage);
        if (settingsGame != null) { out.putString("game_settings", settingsGame.gameDir); out.putString("game_settings_id", settingsGame.titleId); }
        if (!onHome()) dev.peanuts.ui.PagePlace.save(out, pageScroll(), advancedOpen);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        libraryPlace = null;
        int y = settingsGame != null ? scrollY() : 0;
        dev.peanuts.ui.PagePlace place = onHome() ? null : dev.peanuts.ui.PagePlace.of(pageScroll());
        build();
        if (settingsGame != null) scrollTo(y);
        if (place != null) place.restore(pageScroll());
        if (resumed) { onResumeViews(); if (onHome()) Ondevice.resume(this); }
    }

    private boolean onHome() { return !settingsPage && settingsGame == null; }

    void openAdvanced(String titleId, String name) {
        advancedOpen = true;
        advancedTitleId = titleId;
        advancedName = name;
        dev.peanuts.ui.PagePlace.cover(pageScroll());
        build();
    }

    private void closeAdvanced() {
        advancedOpen = false;
        build();
        dev.peanuts.ui.PagePlace.uncover(pageScroll());
        if (resumed) onResumeViews();
    }

    private void page(boolean settings) {
        advancedOpen = false;
        if (settingsPage == settings && settingsGame == null) return;
        boolean backFromGame = !settings && settingsGame != null;
        settingsPage = settings;
        settingsGame = null;
        if (settings) Ondevice.pause(this);
        if (backFromGame && libraryCover != null) dev.peanuts.ui.Library.restoreCover(this, libraryCover);
        build();
        if (backFromGame) {
            if (libraryPlace != null && pageScroll() != null && pageScroll().isInTouchMode()) libraryPlace.restore(pageScroll());
            libraryPlace = null;
            libraryCover = null;
        }
        if (resumed) { onResumeViews(); if (!settings) Ondevice.resume(this); }
    }

    void gameSettings(Game g) {
        if (onHome() && gameBox != null) {
            if (gameBox.isInTouchMode()) libraryPlace = dev.peanuts.ui.PagePlace.of(pageScroll());
            libraryCover = g.titleId;
        }
        advancedOpen = false;
        settingsGame = g;
        settingsPage = false;
        Ondevice.pause(this);
        build();
        dev.peanuts.ui.Feel.page(pageRoot(), 0);
        if (resumed) onResumeViews();
    }

    void gameSettingsAgainFor(String titleId) {
        if (!isFinishing() && settingsGame != null && settingsGame.titleId.equals(titleId)) gameSettingsAgain();
    }

    private void gameSettingsAgain() {
        if (settingsGame == null) return;
        int y = scrollY();
        View f = getCurrentFocus();
        int at = f == null ? -1 : PadFocus.focusables(pageRoot()).indexOf(f);
        build();
        scrollTo(y);
        if (at >= 0 && !pageRoot().isInTouchMode()) pageRoot().post(() -> { java.util.ArrayList<View> l = PadFocus.focusables(pageRoot()); if (at < l.size()) l.get(at).requestFocus(); });
    }

    private View pageRoot() { return bananas.getParent() instanceof View ? (View) bananas.getParent() : bananas; }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        awake();
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BUTTON_X && !settingsPage && settingsGame == null && !advancedOpen) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) page(true);
            return true;
        }
        if (PadFocus.isBack(k) && (settingsPage || settingsGame != null || advancedOpen)) {
            if (e.getAction() == KeyEvent.ACTION_UP) onBackPressed();
            return true;
        }
        int step = PadFocus.tabStep(k);
        if (step != 0 && settingsGame != null) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && GameSettings.stepTab(settingsGame, step)) gameSettingsTop();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { awake(); return super.dispatchTouchEvent(e); }
    @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent e) { awake(); return super.dispatchGenericMotionEvent(e); }
    private static void awake() { dev.peanuts.ui.Ambient.poke(android.os.SystemClock.uptimeMillis()); }

    void gameSettingsTop() { if (settingsGame != null) dev.peanuts.ui.Feel.tab(pageRoot(), 2, this::build); }

    private android.widget.ScrollView pageScroll() {
        FrameLayout frame = (FrameLayout) bananas.getParent();
        return frame.getChildCount() > 1 && frame.getChildAt(1) instanceof android.widget.ScrollView ? (android.widget.ScrollView) frame.getChildAt(1) : null;
    }
    private int scrollY() { android.widget.ScrollView s = pageScroll(); return s == null ? 0 : s.getScrollY(); }
    private void scrollTo(int y) { android.widget.ScrollView s = pageScroll(); if (s != null && y > 0) s.post(() -> s.scrollTo(0, y)); }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (ReleasePage.back(this)) return;
        if (dev.peanuts.ui.SettingsPage.onBack(this)) return;
        if (advancedOpen) closeAdvanced();
        else if (settingsPage || settingsGame != null) page(false);
        else super.onBackPressed();
    }

    private void build() {
        FrameLayout frame = (FrameLayout) bananas.getParent();
        while (frame.getChildCount() > 1) frame.removeViewAt(1);
        boolean wide = getResources().getConfiguration().screenWidthDp >= 600;
        LinearLayout content = Ui.page(this, frame, settingsGame != null && !advancedOpen && wide ? 1040 : 900);
        poppedText = null;
        if (settingsGame != null) for (Game x : Game.load(this)) if (x.gameDir.equals(settingsGame.gameDir) && !GameList.otherProgram(x.titleId, settingsGame.titleId, x.gameDir)) { settingsGame = x; break; }
        if (advancedOpen) { gameBox = null; overlayRow = null; AdvancedPage.build(this, content, advancedTitleId, advancedName, this::closeAdvanced); }
        else if (settingsGame != null) { gameBox = null; overlayRow = null; GameSettings.build(this, content, settingsGame, this::gameSettingsAgain, () -> page(false)); }
        else if (settingsPage) buildSettings(content);
        else if (dev.peanuts.ui.BuildsPage.lay(this, content)) { gameBox = null; overlayRow = null; }
        else buildHome(content);
        bananaTaps(frame);
        if (settingsGame != null || settingsPage || advancedOpen) frame.post(() -> {
            if (frame.isInTouchMode() || getCurrentFocus() != null && frame.hasFocus()) return;
            View v = PadFocus.first(PadFocus.focusables(frame));
            if (v != null) v.requestFocus();
        });
        dev.peanuts.ctl.Ctl.screen();
    }

    private void bananaTaps(FrameLayout frame) {
        android.widget.ScrollView scroll = pageScroll();
        if (scroll == null) return;
        final float slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
        final float[] down = new float[3];
        scroll.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    down[0] = e.getX(); down[1] = e.getY(); down[2] = emptyAt(scroll, e.getX(), e.getY()) ? 1 : 0;
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (Math.abs(e.getX() - down[0]) > slop || Math.abs(e.getY() - down[1]) > slop) down[2] = 0;
                    break;
                case android.view.MotionEvent.ACTION_UP:
                    if (down[2] == 1 && e.getEventTime() - e.getDownTime() < android.view.ViewConfiguration.getLongPressTimeout()) bananas.popAt(e.getX(), e.getY());
                    down[2] = 0;
                    break;
                default:
                    down[2] = 0;
            }
            return false;
        });
    }

    private static boolean emptyAt(ViewGroup root, float x, float y) {
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            View c = root.getChildAt(i);
            float cx = x + root.getScrollX() - c.getLeft(), cy = y + root.getScrollY() - c.getTop();
            if (cx < 0 || cy < 0 || cx >= c.getWidth() || cy >= c.getHeight() || c.getVisibility() != View.VISIBLE) continue;
            if (c.getBackground() != null) return false;
            if (c instanceof ViewGroup && !emptyAt((ViewGroup) c, cx, cy)) return false;
        }
        return true;
    }

    private String poppedLine(long n) { return getString(R.string.about_cracked, java.text.NumberFormat.getIntegerInstance().format(dev.peanuts.ui.Cracked.total(this))); }

    static final String WIKI_URL = "https://github.com/igawa6/peanuts-native/tree/main/peanuts-docs/players/faq";

    private void headerButtons(LinearLayout bar) {
        bar.addView(dev.peanuts.ui.HomeBar.item(this, R.drawable.ic_wiki, getString(R.string.home_faq),
                getString(R.string.home_faq_desc), null, v -> openLink(WIKI_URL)));
        bar.addView(dev.peanuts.ui.HomeBar.item(this, R.drawable.ic_settings, getString(R.string.home_settings),
                getString(R.string.home_settings_shortcut), dev.peanuts.ui.BottomScreen.settingsGlyph(this, 14), v -> page(true)));
        bar.addView(dev.peanuts.users.ProfileButton.make(this, () -> page(true)));
    }

    private void buildHome(LinearLayout content) {
        overlayRow = null;
        LinearLayout trailing = dev.peanuts.ui.Library.headerTools(this);
        headerButtons(trailing);
        content.addView(dev.peanuts.ui.Library.homeHeader(Ui.header(this, Ui.badge(this, 44), "Peanuts Native", Prefs.buildId(), trailing)));
        dev.peanuts.ui.BottomScreen.home(this, () -> page(true));
        Ondevice.attach(this, content, content.getChildCount());
        fixGap(content, Ui.GAP);
        gameBox = new LinearLayout(this);
        gameBox.setOrientation(LinearLayout.VERTICAL);
        Ui.add(content, gameBox, 16);
        refresh();
    }

    private void fixGap(LinearLayout col, int gapDp) {
        for (int k = 1; k < col.getChildCount(); k++) {
            View v = col.getChildAt(k);
            ViewGroup.LayoutParams p = v.getLayoutParams();
            if (p instanceof LinearLayout.LayoutParams && ((LinearLayout.LayoutParams) p).topMargin == 0) ((LinearLayout.LayoutParams) p).topMargin = dp(gapDp);
        }
    }

    // ---- Settings page ----

    private void buildSettings(LinearLayout content) {
        gameBox = null;
        content.addView(Ui.header(this, Ui.back(this, v -> page(false)), "Settings", null));

        dev.peanuts.ui.LibrarySettings.add(this, content);
        Ui.add(content, Ui.section(this, "Updates"), 16);
        LinearLayout upd = settingsCard(content);
        updateRow = new Ui.Setting(this, "🔄", "Check for updates", v -> Updater.checkNow(this)).chevron(this);
        upd.addView(updateRow.view);
        upd.addView(new Ui.Setting(this, "📖", "Questions and answers", v -> openLink(WIKI_URL)).chevron(this)
                .value("Building, playing, updating and what to try when something fails (opens the browser)").view);

        Ui.add(content, Ui.section(this, "Display"), Ui.SECTION_GAP);
        LinearLayout play = settingsCard(content);
        Ui.add(content, Ui.section(this, "Controls"), Ui.SECTION_GAP);
        LinearLayout ctl = settingsCard(content);
        Ui.add(content, Ui.section(this, "Performance and picture"), Ui.SECTION_GAP);
        LinearLayout perf = settingsCard(content);
        overlayRow = new Ui.Setting(this, "👀", "Overlay", v -> overlayItems())
                .toggle(this, Prefs.overlay(this), (b, on) -> { Prefs.overlay(this, on); refreshSettings(); });
        play.addView(overlayRow.view);
        Ui.Setting pads = new Ui.Setting(this, "", "Controllers", v -> dev.peanuts.controllers.ControllersActivity.open(this)).chevron(this)
                .value(dev.peanuts.controllers.ControllersActivity.summary(this));
        pads.view.removeViewAt(0);
        pads.view.addView(dev.peanuts.controllers.ControllersActivity.picture(this), 0, new LinearLayout.LayoutParams(Ui.dp(this, 104), Ui.dp(this, 80)));
        dev.peanuts.controllers.ControllersActivity.follow(this, pads.view, pads.value);
        ctl.addView(pads.view);
        ctl.addView(new Ui.Setting(this, "🎮", "On-screen controller", v -> TouchPage.open(this)).chevron(this)
                .value("Layout, when it shows, size, opacity and vibration").view);
        Ui.Setting rot = new Ui.Setting(this, "🔄", "Screen rotation", null).chevron(this);
        rot.view.setOnClickListener(v -> new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "Screen rotation"))
                .setSingleChoiceItems(dev.peanuts.ui.CnText.arr(this, Prefs.ROTATION_NAMES), Prefs.rotation(this), (d, w) -> { Prefs.rotation(this, w); rot.value(rotationLabel(w)); d.dismiss(); })
                .setNegativeButton(dev.peanuts.ui.CnText.tr(this, "Cancel"), null).show());
        rot.value(rotationLabel(Prefs.rotation(this)));
        play.addView(rot.view);
        Ui.Setting padPanel = new Ui.Setting(this, "🎛️", "Controller: in-game panel", null).chevron(this);
        padPanel.view.setOnClickListener(v -> new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "Open the in-game panel with a controller"))
                .setSingleChoiceItems(dev.peanuts.ui.CnText.arr(this, PadPanel.OPEN_NAMES), Prefs.panelPad(this), (d, w) -> { Prefs.panelPad(this, w); padPanel.value(padPanelLabel(w)); d.dismiss(); })
                .setNegativeButton(dev.peanuts.ui.CnText.tr(this, "Cancel"), null).show());
        padPanel.value(padPanelLabel(Prefs.panelPad(this)));
        ctl.addView(padPanel.view);
        resRow = new Ui.Setting(this, "🖼️", "Resolution", v -> gameRes()).chevron(this);
        perf.addView(resRow.view);
        if (!Profile.anyResolution()) resRow.view.setVisibility(View.GONE);
        capRow = new Ui.Setting(this, "⏱️", "Frame rate cap", v -> fpsCap()).chevron(this);
        perf.addView(capRow.view);
        perf.addView(ScreenMode.defaultRow(this).view);
        perf.addView(ResScale.defaultRow(this).view);
        perf.addView(new Ui.Setting(this, "🚀", "Use fast cores", null).toggle(this, Prefs.pinThreads(this), (b, on) -> Prefs.pinThreadsDefault(this, on))
                .value("Keeps the busiest threads off the small cores").view);
        upsRow = new Ui.Setting(this, "🔍", "Upscaler", v -> pick(dev.peanuts.ui.CnText.tr(this, "Upscaler"), dev.peanuts.ui.CnText.arr(this, GameUpscaler.MODES), GameUpscaler.mode(this), w -> GameUpscaler.modeDefault(this, w))).chevron(this);
        perf.addView(upsRow.view);
        sharpRow = new Ui.Setting(this, "✨", "FSR sharpness", v -> pick(dev.peanuts.ui.CnText.tr(this, "FSR sharpness"), dev.peanuts.ui.CnText.arr(this, GameUpscaler.SHARP_NAMES), GameUpscaler.sharpIndex(GameUpscaler.sharp(this)),
                w -> GameUpscaler.sharpDefault(this, GameUpscaler.SHARPS[w]))).chevron(this);
        perf.addView(sharpRow.view);
        Ui.Setting crt = new Ui.Setting(this, "📼", "CRT filter", null).chevron(this);
        crt.view.setOnClickListener(v -> new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "CRT filter"))
                .setSingleChoiceItems(dev.peanuts.ui.CnText.arr(this, CrtFilter.MODES), CrtFilter.mode(this), (d, w) -> { CrtFilter.modeDefault(this, w); crt.value(CrtFilter.label(w)); d.dismiss(); })
                .setNegativeButton(dev.peanuts.ui.CnText.tr(this, "Cancel"), null).show());
        crt.value(CrtFilter.label(CrtFilter.mode(this)));
        perf.addView(crt.view);
        if (dev.peanuts.CompanionCrt.supported())
            perf.addView(new Ui.Setting(this, "🖥️", "CRT filter on the bottom screen", null).toggle(this, CrtFilter.bottom(this), (b, on) -> CrtFilter.bottom(this, on))
                    .value("The same look on a game's companion screen").view);
        drsRow = new Ui.Setting(this, "📐", "Dynamic resolution", v -> DrsSlider.dialog(this, "", Prefs.drs(this), null, true, w -> Prefs.drsDefault(this, w),
                this::refreshSettings)).chevron(this);
        perf.addView(drsRow.view);
        lsfgRow = new Ui.Setting(this, "✨", "Frame generation", v -> frameGen()).chevron(this);
        perf.addView(lsfgRow.view);
        TextView hint = Ui.small(this, "A game's own settings (tap its tile) override these.");
        hint.setPadding(dp(4), 0, dp(4), 0);
        Ui.add(content, hint, 8);

        Ui.add(content, Ui.section(this, "System"), Ui.SECTION_GAP);
        LinearLayout sys = settingsCard(content);
        gpuRow = new Ui.Setting(this, "🎮", "GPU driver", v -> dev.peanuts.ui.DriverActivity.open(this)).chevron(this);
        sys.addView(gpuRow.view);
        Ui.Setting langRow = new Ui.Setting(this, "🌐", "Language", v -> pickLanguage()).chevron(this);
        langRow.value(languageLabel(dev.peanuts.ui.LocaleHelper.getLanguage(this)));
        sys.addView(langRow.view);
        timeRow = new Ui.Setting(this, "🕒", "Time of day", v -> TimeOfDay.dialog(this, this::refreshSettings)).chevron(this);
        sys.addView(timeRow.view);
        Ui.Setting usersRow = new Ui.Setting(this, "👤", "Users", null).chevron(this);
        usersRow.view.setOnClickListener(v -> UsersUi.dialog(this, () -> usersRow.value(UsersUi.summary(this))));
        usersRow.value(UsersUi.summary(this));
        sys.addView(usersRow.view);
        Ui.Setting advRow = new Ui.Setting(this, "🛠️", "Advanced", null).chevron(this);
        advRow.view.setOnClickListener(v -> AdvancedPage.show(this, null, null, () -> advRow.value(AdvancedSettings.count(this, null) == 0 ? "Search every switch; each starts at Auto" : AdvancedSettings.count(this, null) + " set")));
        advRow.value(AdvancedSettings.count(this, null) == 0 ? "Search every switch; each starts at Auto" : AdvancedSettings.count(this, null) + " set");
        sys.addView(advRow.view);
        sys.addView(new Ui.Setting(this, "📁", "Folders", v -> Folders.dialog(this)).value("Game, pack and save folders").chevron(this).view);
        sys.addView(new Ui.Setting(this, "🧹", "Storage", v -> StorageUi.dialog(this)).value("Remove leftovers and old files; never saves").chevron(this).view);
        sys.addView(new Ui.Setting(this, "🔆", "Keep the screen on while preparing", null).toggle(this, Prefs.keepScreenPreparing(this), (b, on) -> Prefs.keepScreenPreparing(this, on))
                .value("While Home shows a game being prepared").view);

        Ui.add(content, Ui.section(this, "Help"), Ui.SECTION_GAP);
        LinearLayout help = settingsCard(content);
        help.addView(new Ui.Setting(this, "📋", "Readiness check", v -> startActivityForResult(new Intent(this, ReadinessActivity.class), ReadinessActivity.REQUEST))
                .value("Can this phone run your games?").chevron(this).view);
        help.addView(new Ui.Setting(this, "🧪", "Graphics self-test", v -> startActivity(new Intent(this, SelftestActivity.class))).value("Needs no game").chevron(this).view);
        help.addView(new Ui.Setting(this, "📨", "Share log", v -> dev.peanuts.ui.BuildLogUi.shareLog(this, this::shareLog)).value("The newest log").chevron(this).view);
        help.addView(new Ui.Setting(this, "🧰", "Tester settings", null).toggle(this, Prefs.testerRows(this), (b, on) -> Prefs.testerRows(this, on))
                .says("Showing the rows made for testing: Advanced resolution, Upscaler and Dynamic resolution", "Hidden: a game with Resolution choices shows just those").view);
        if (BuildConfig.NX_RELEASE) {
            Ui.Setting adb = new Ui.Setting(this, "🛠", "ADB control (debug)", null)
                    .value("Lets adb commands add games, start Prepare and install GPU drivers. Off: only you, in the app");
            adb.toggle(this, Prefs.adbControl(this), (b, on) -> {
                if (on == Prefs.adbControl(this)) return;
                if (!on) { Prefs.adbControl(this, false); return; }
                b.setChecked(false);
                Ui.confirmDanger(this, getString(R.string.set_adb_confirm_title), getString(R.string.set_adb_confirm_msg),
                        getString(R.string.btn_turn_on), () -> { Prefs.adbControl(this, true); b.setChecked(true); });
            });
            help.addView(adb.view);
        }

        Ui.add(content, Ui.section(this, "About"), Ui.SECTION_GAP);
        LinearLayout about = Ui.add(content, Ui.card(this), 8);
        TextView tag = Ui.chip(this, Prefs.buildTag(this));
        tag.setTextIsSelectable(true);
        about.addView(tag, Ui.wrap());
        poppedText = Ui.small(this, poppedLine(Prefs.bananasPopped(this)));
        Ui.add(about, poppedText, 10);
        StringBuilder ids = new StringBuilder();
        for (Profile p : Profile.all()) ids.append("\n· ").append(p.name).append(" (").append(p.titleId).append(")");
        String basedOn = !BuildConfig.NX_PEANUTS_ID.isEmpty()
                ? "Peanuts Native is a fork of Banana Native by moceure (GPL-3.0), which is based on nxnative by seedds. Companions run on the Eden Duo runtime. LSFG from Eden (GPL-3.0)."
                : "Based on nxnative by seedds. LSFG from Eden (GPL-3.0).";
        TextView t = Ui.small(this, getString(R.string.about_games_in_app) + ids + "\n\n" + basedOn + (BuildConfig.NX_LSFG ? "" : " Built without LSFG."));
        t.setTextIsSelectable(true);
        Ui.add(about, t, 10);
        refreshSettings();
        dev.peanuts.ui.SettingsPage.lay(this, content);
    }

    private LinearLayout settingsCard(LinearLayout content) { return Ui.add(content, Ui.listCard(this), 8); }

    private void refreshSettings() {
        if (overlayRow == null) return;
        updateRow.value("Peanuts Native " + Updater.version(this) + (Updater.available(this) ? "" : " · release app only"));
        boolean ov = Prefs.overlay(this);
        if (overlayRow.toggle.isChecked() != ov) overlayRow.toggle.setChecked(ov);
        int n = 0;
        for (String[] it : Overlay.ITEMS) if (Prefs.overlayItem(this, it[0])) n++;
        overlayRow.value(ov ? "On · " + n + " of " + Overlay.ITEMS.length + " items" : "Off");
        resRow.value(resLabel());
        capRow.value(capLabel(Prefs.fpsCap(this)));
        upsRow.value(GameUpscaler.MODES[GameUpscaler.mode(this)]);
        sharpRow.value(GameUpscaler.sharpName(GameUpscaler.sharp(this)));
        sharpRow.view.setVisibility(GameUpscaler.mode(this) == GameUpscaler.MODE_FSR ? View.VISIBLE : View.GONE);
        drsRow.value(Prefs.DRS_NAMES[Prefs.drs(this)]);
        lsfgRow.value(!BuildConfig.NX_LSFG ? "Not in this build" : Lsfg.on(this) ? "On · " + Lsfg.multiplier(this) + "x" + (Lsfg.find(this) == null ? " · Lossless.dll missing" : "") : "Off");
        GpuDriver.Info d = GpuDriver.selected(this);
        gpuRow.value(d == null ? "System" : d.label());
        timeRow.value(TimeOfDay.label(this));
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        awake();
        if (focus) refreshSettings();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (dev.peanuts.GameReturn.back(this, i)) return;
        fromIntent(i);
        dev.peanuts.ctl.Ctl.attach(this);
    }

    private void fromIntent(Intent i) {
        i = gated(i);
        ProgramSwitchActivity.Handoff switched = ProgramSwitchActivity.take(i);
        if (switched != null) { startWithDriver(switched.game, switched); return; }
        if ((settingsPage || settingsGame != null) && (i.hasExtra("game") || i.hasExtra("add_game") || i.hasExtra("ondevice_dump") || i.hasExtra("ondevice_pause"))) page(false);
        Ondevice.fromIntent(this, i);
        dev.peanuts.ui.BuildsPage.fromIntent(this, i);
        GpuDriver.fromIntent(this, i);
        if (!BuildConfig.NX_RELEASE && i.getBooleanExtra("release_page_sample", false)) Updater.popup(this, ReleasePage.sample(this));
        PackUi.fromIntent(this, i);
        String fg = i.getStringExtra("frontend_game");
        if (fg != null) { fromFrontend(new File(fg)); return; }
        String ag = i.getStringExtra("add_game");
        if (ag != null) { if (!needAccess(new File(ag))) gamePicked(new File(ag)); return; }
        String game = i.getStringExtra("game");
        if (game == null) return;
        File dir = new File(game);
        String id;
        try { id = Pack.playableIdOf(dir); } catch (IOException e) { error(e.getMessage()); return; }
        String p = i.getStringExtra("pack");
        File pack = p != null ? new File(p) : Folders.packFor(this, dir, id);
        if (pack == null) { error("No pack found for " + id + " next to " + game + "."); return; }
        if (!addWithPack(dir, id, pack)) return;
        String save = i.getStringExtra("save");
        if (save != null) Prefs.folder(this, "save_" + id, new File(save).getPath());
        if (i.getBooleanExtra("run", false)) for (Game g : games) if (GameList.samePath(g.gameDir, dir.getPath())) { launch(g); break; }
    }

    private Intent gated(Intent i) {
        if (i == null || Prefs.adbControl(this)) return i;
        List<String> asked = AdbControl.asked(i::hasExtra);
        if (asked.isEmpty()) return i;
        android.util.Log.w("nxnative", "launcher intent from " + getReferrer() + " with " + asked + " ignored: ADB control is off (Settings › Help › ADB control)");
        if (!dev.peanuts.smooth.DevView.plain(this)) dev.peanuts.ui.Toasts.makeText(this, "A command from another app was ignored (Settings › ADB control is off)", Toast.LENGTH_LONG).show();
        Intent out = new Intent(i);
        for (String k : asked) out.removeExtra(k);
        return out;
    }

    private void fromFrontend(File game) {
        if (!onHome()) page(false);
        refresh();
        if (needAccess(game)) return;
        for (Game g : games) if (GameList.samePath(g.gameDir, game.getPath())) { launch(g); return; }
        gamePicked(game);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if (gameBox != null && Game.load(this).size() != games.size()) refresh();
        onResumeViews();
        Ondevice.resume(this);
        Updater.resume(this);
        dev.peanuts.ui.LibrarySettings.resume(this);
        ExitWatch.resume(this);
        dev.peanuts.play.PlayMode.renew(this);
        updateTick();
    }

    private void onResumeViews() {
        if (gameBox != null) dev.peanuts.ui.Library.accessNeeded(this, !Environment.isExternalStorageManager() && listNeedsAccess());
        awake();
        bananas.setRunning(true);
        refreshSettings();
        dev.peanuts.ui.SettingsPage.glancesNow();
    }

    @Override protected void onPause() {
        resumed = false;
        bananas.setRunning(false);
        Ondevice.pause(this);
        ExitWatch.pause();
        updateUi.removeCallbacks(updateRun);
        super.onPause();
    }

    private final java.util.Map<TextView, Game> updating = new java.util.HashMap<>();
    private final android.os.Handler updateUi = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable updateRun = this::updateTick;
    private String updateDone;

    private void updateTick() {
        updateUi.removeCallbacks(updateRun);
        if (!resumed || updating.isEmpty()) return;
        boolean done = false;
        for (java.util.Map.Entry<TextView, Game> e : updating.entrySet()) {
            if (e.getKey().getParent() == null) continue;
            Game g = e.getValue();
            Job j = Ondevice.cardJob(this, g);
            if (j == null) {
                String why = Ondevice.busy(this) ? "Ready · shader update waits for the other game's preparing"
                        : Ondevice.deltaShaders(new File(g.packDir), g.titleId) < 0 ? "Ready · update" : "Ready · shader update starting";
                Ui.status(e.getKey(), why, R.color.bn_leaf);
                continue;
            }
            String s = j.state();
            if (s.equals("done")) {
                String key = j.file.getPath() + ":" + j.file.lastModified();
                if (!key.equals(updateDone)) { updateDone = key; done = true; }
                continue;
            }
            if (j.currentStep().equals("rewrite")) { Ui.status(e.getKey(), s.equals("running") ? "Ready · updating game code" : "Ready · game code update paused", R.color.bn_leaf); continue; }
            Ui.status(e.getKey(), ShaderLibs.updatingText(java.util.Locale.getDefault(), j.shadersDone(), j.shadersTotal(), Job.etaText(j.shadersEta()), !s.equals("running")), R.color.bn_leaf);
        }
        if (done) { refresh(); return; }
        updateUi.postDelayed(updateRun, 2000);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    void refresh() {
        updating.clear();
        games.clear();
        games.addAll(Game.load(this));
        if (gameBox == null) return;
        if (!merged && games.size() > 1) {
            merged = true;
            new Thread(() -> { if (Game.collapse(this)) runOnUiThread(() -> { if (!isFinishing()) refresh(); }); }, "nx-list-merge").start();
        }
        gameBox.removeAllViews();
        dev.peanuts.ui.Library.fill(this, gameBox, games, Ondevice.cardView(), Ondevice::shows, this::gameCard, this::manage, this::refresh);
    }

    private View emptyCard() {
        LinearLayout c = Ui.card(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(20), dp(28), dp(20), dp(20));
        ImageView im = new ImageView(this);
        im.setImageResource(R.drawable.ic_banana_happy);
        im.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        c.addView(im, new LinearLayout.LayoutParams(dp(80), dp(80)));
        TextView h = Ui.heading(this, getString(R.string.empty_title));
        h.setGravity(Gravity.CENTER);
        Ui.add(c, h, 12, Ui.wrap());
        TextView t = Ui.small(this, getString(R.string.empty_desc));
        t.setGravity(Gravity.CENTER);
        Ui.add(c, t, 6, Ui.wrap());
        LinearLayout steps = Ui.row(this);
        steps.setGravity(Gravity.CENTER);
        String[] s = {getString(R.string.empty_step1), getString(R.string.empty_step2), getString(R.string.empty_step3)};
        for (int k = 0; k < s.length; k++) {
            LinearLayout.LayoutParams lp = Ui.wrap();
            if (k > 0) lp.leftMargin = dp(6);
            TextView chip = Ui.chip(this, s[k]);
            chip.setSingleLine(true);
            steps.addView(chip, lp);
        }
        Ui.add(c, steps, 16, Ui.wrap());
        Ui.add(c, Ui.action(this, R.drawable.ic_add, getString(R.string.btn_add_game), Ui.Kind.PRIMARY, v -> addGame()), 20);
        return c;
    }

    private View gameCard(Game g) {
        LinearLayout c = Ui.card(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(10), dp(14), dp(10), dp(12));
        TextView tile = Ui.tile(this, g.name, 56);
        c.addView(tile);
        TextView name = Ui.text(this, g.name, 15, R.color.bn_text, 700);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = Ui.fill();
        np.topMargin = dp(8);
        c.addView(name, np);
        GameMeta.loadControl(new File(g.gameDir), Edition.control(this, g), m -> { if (m.icon != null) Ui.tileIcon(tile, m.icon); });
        boolean other = Profile.of(g.titleId) == null;
        TextView st = other ? Ui.status(this, getString(R.string.not_supported_yet), R.color.bn_danger) : Ui.status(this, getString(R.string.status_checking), R.color.bn_text_2);
        st.setTextSize(12);
        st.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = Ui.wrap();
        sp.topMargin = dp(8);
        c.addView(Ui.pill(st), sp);
        Ui.focusCard(this, c, v -> manage(g));
        c.setForeground(Ui.ripple(this, Ui.round(0, dp(20), 0, 0)));
        c.setOnLongClickListener(v -> { manage(g); return true; });
        if (other) {
            TextView n = Ui.warnChip(this, getString(R.string.btn_why), getString(R.string.not_supported_yet), Profile.missing(g.titleId, g.name));
            LinearLayout.LayoutParams wl = Ui.wrap();
            wl.topMargin = dp(8);
            c.addView(n, wl);
            return c;
        }
        Ui.Action act = Ui.action(this, 0, "", Ui.Kind.PRIMARY, v -> launch(g));
        check(g, st, act, c);
        return c;
    }

    private static final class Problem {
        final String label;
        final boolean prepare;
        boolean shadersOnly;
        boolean playable;
        boolean legacy;
        boolean anyway;
        boolean resume;
        boolean repick;
        File saveGone;
        String savesFolder;
        String reason = "";
        String detail = "";

        Problem(String label, boolean prepare) { this.label = label; this.prepare = prepare; }
    }

    private Problem problem(Game g) {
        File pd = new File(g.packDir), gd = new File(g.gameDir);
        File saveGone = Folders.goneSave(this, g);
        if (saveGone != null) {
            Problem s = new Problem("Save folder gone", false);
            s.saveGone = saveGone;
            s.reason = GameFile.saveGoneText(saveGone.getName());
            s.detail = saveGone.getPath();
            return s;
        }
        String sf = Folders.savesFolderProblem(this, g);
        if (sf != null) {
            Problem s = new Problem(DefaultSaves.unreachable(this, dev.peanuts.PeanutsPrefs.saveDir(this)) != null ? "Saves folder out of reach" : "Game's save folder gone", false);
            s.savesFolder = sf;
            s.reason = sf;
            s.detail = String.valueOf(dev.peanuts.PeanutsPrefs.saveDir(this));
            return s;
        }
        String gone = gone(g);
        if (gone != null) {
            Problem s = new Problem("Game file gone", false);
            s.repick = true;
            s.reason = GameFile.goneText(gd.getName());
            s.detail = gone;
            return s;
        }
        boolean dump = Ondevice.isDump(gd);
        Pack p;
        String readError = null;
        try { p = Pack.read(pd); } catch (IOException e) { p = null; readError = e.getMessage(); }
        String unfinished = p == null ? null : p.unfinishedModule();
        if (p == null || unfinished != null) {
            Job j = stoppedJob(gd, g.titleId);
            Problem s = new Problem(j != null ? "Build not finished" : dump ? "Not built yet" : p == null ? "No build" : "Build unfinished", dump || j != null);
            s.resume = j != null;
            s.reason = dump || j != null ? PrepareText.needsPreparing(pd.isDirectory() && readError != null && new File(pd, "pack.tsv").isFile(), unfinished != null, j != null)
                    : "This game has no build that fits, and these game files cannot be built from here. Pick a build on the game page under Folders.";
            s.detail = (j != null ? j.statusText(false) + "\n\n" : "") + (readError != null ? readError : unfinished + ".android.key is missing: the rewrite of " + unfinished + " did not finish.")
                    + "\nPack: " + pd + (j != null ? "\n" + j.errorDetail() : "");
            return s;
        }
        if (PackCheck.rewriting(this, pd, gd, p.titleId) != null) return new Problem("Preparing…", false);
        BuildCheck.Result b = BuildCheck.build(p, gd);
        if (!b.ok()) {
            android.util.Log.w("nxnative", g.titleId + " " + g.gameDir + " with pack " + g.packDir + ": " + b.label() + ": " + b.detail);
            Problem s = new Problem(b.label(), dump && (b.kind == BuildCheck.Kind.OTHER_BUILD || b.kind == BuildCheck.Kind.MISSING));
            s.anyway = b.kind == BuildCheck.Kind.UNSUPPORTED || b.kind == BuildCheck.Kind.ROMFS;
            s.reason = s.anyway ? "Untested: it may not start or may crash. Play asks first." : s.prepare ? "The pack is for another update of this game. Prepare again rewrites the game's code (a few minutes; shaders are kept)." : "";
            s.detail = b.message + "\n\n" + b.detail + "\nPack: " + pd;
            return s;
        }
        if (Pack.libraryProblem(pd, g.titleId) != null) {
            Problem s = new Problem("Shaders needed", dump);
            s.shadersOnly = true;
            s.playable = Pack.playableLibrary(pd, g.titleId) != null;
            s.legacy = !s.playable && Pack.legacyLibrary(pd, g.titleId) != null;
            if (!s.playable && !s.legacy) {
                int delta = Ondevice.deltaShaders(pd, g.titleId);
                Profile prof = Profile.of(g.titleId);
                if (dump && delta == 0) {
                    s.reason = "Shaders up to date: nothing to translate.";
                } else if (dump && delta > 0 && prof != null) {
                    s.reason = String.format(Locale.getDefault(), "Translating %,d new shaders (the other %,d are reused; code is kept).", delta, prof.shaderTotal - delta);
                } else {
                    s.reason = dump ? "This app version needs new shaders. Prepare shaders translates them from your dump (the game's code is kept)." : "The pack has no shaders for this app version.";
                }
                s.detail = Pack.libraryProblem(pd, g.titleId);
            }
            return s;
        }
        return null;
    }

    String gone(Game g) {
        File gd = new File(g.gameDir);
        if (PickedNup.is(this, g.gameDir)) return PickedNup.problem(this, gd);
        boolean readable = Environment.isExternalStorageManager() || CopyPlan.inApp(AppStorage.root(this), g.gameDir);
        return GameFile.gone(gd.exists(), readable) ? gd.getPath() + " is not there." : null;
    }

    private static Job stoppedJob(File dump, String titleId) {
        File f = Job.fileOf(DumpCheck.workOf(dump, titleId));
        try {
            Job j = f.isFile() ? Job.read(f) : null;
            return j != null && !"done".equals(j.state()) && !j.state().isEmpty() ? j : null;
        } catch (IOException e) {
            return null;
        }
    }

    private void check(Game card, TextView st, Ui.Action play, LinearLayout info) {
        new Thread(() -> {
            Game g = Folders.repack(this, card);
            dev.peanuts.build.ShaderUpgrade.cleanStale(new File(g.packDir), BuildConfig.NX_DMSH_VK_CHAIN, System.currentTimeMillis());
            String restamped = Pack.restamp(new File(g.packDir), g.titleId);
            if (restamped != null) android.util.Log.i("nxnative", g.titleId + ": shader library v-" + restamped + " taken over as v-" + BuildConfig.NX_DMSH_VK_CHAIN + " (restamp)");
            Problem problem = problem(g);
            Boolean ok = null;
            if (problem == null) try { ok = PackCheck.code(this, Pack.read(new File(g.packDir)), new File(g.gameDir)); } catch (IOException e) { ok = null; }
            Boolean code = ok;
            boolean variant = dev.peanuts.build.ModdedBuild.isVariantPack(new File(g.packDir));
            boolean own = !variant && Boolean.FALSE.equals(ok) && Ondevice.ownPack(new File(g.gameDir), new File(g.packDir), g.titleId);
            runOnUiThread(() -> {
                if (info.getParent() == null) return;
                if (!variant && problem != null && problem.shadersOnly && problem.prepare) Ondevice.autoUpdate(this, new File(g.gameDir), new File(g.packDir), g.titleId);
                if (problem == null) Ui.status(st, getString(R.string.status_ready), R.color.bn_leaf);
                else if (problem.playable && Pack.deltaShaders(new File(g.packDir), g.titleId) < 0) Ui.status(st, "Ready · update", R.color.bn_accent);
                else if (problem.playable) { Ui.status(st, "Ready · updating shaders", R.color.bn_leaf); updating.put(st, g); updateTick(); }
                else if (problem.legacy) Ui.status(st, "Ready · shaders need one update", R.color.bn_accent);
                else Ui.status(st, problem.label, problem.prepare || problem.anyway ? R.color.bn_accent : R.color.bn_danger);
                if (problem != null && !problem.playable && !problem.legacy && (!problem.reason.isEmpty() || !problem.detail.isEmpty())) {
                    TextView why = Ui.warnChip(this, getString(R.string.btn_why), problem.label, problem.reason);
                    why.setOnClickListener(v -> Ui.explain(this, problem.label, problem.reason.isEmpty() ? problem.label : problem.reason, problem.detail).setPositiveButton(getString(R.string.btn_ok), null).show());
                    LinearLayout.LayoutParams wl = Ui.wrap();
                    wl.topMargin = dp(6);
                    info.addView(why, wl);
                }
                if (problem != null && problem.saveGone != null) {
                    play.setText("Fix the save folder");
                    play.setOnClickListener(v -> Folders.saveGoneDialog(this, g, problem.saveGone));
                    st.setOnClickListener(v -> play.performClick());
                    st.setContentDescription(play.label.getText() + ": " + st.getText());
                }
                if (problem != null && problem.savesFolder != null) {
                    play.setText("Fix the saves folder");
                    play.setOnClickListener(v -> Folders.savesFolderDialog(this, g, problem.savesFolder));
                    st.setOnClickListener(v -> play.performClick());
                    st.setContentDescription(play.label.getText() + ": " + st.getText());
                }
                if (problem != null && problem.repick) {
                    play.setText("Pick it again");
                    play.setIcon(R.drawable.ic_add);
                    play.setOnClickListener(v -> relink(g));
                    st.setOnClickListener(v -> play.performClick());
                    st.setContentDescription(play.label.getText() + ": " + st.getText());
                }
                if (problem != null && problem.legacy) {
                    TextView n = Ui.warnChip(this, "Shaders need one update", "Shaders need one update", ShaderLibs.LEGACY_WARNING);
                    LinearLayout.LayoutParams wl = Ui.wrap();
                    wl.topMargin = dp(6);
                    info.addView(n, wl);
                }
                if (problem != null && problem.prepare && !problem.playable && !problem.legacy) {
                    play.setText(problem.resume ? "Continue preparing" : problem.shadersOnly ? "Prepare shaders" : "Prepare");
                    play.setIcon(R.drawable.ic_build);
                    play.setOnClickListener(v -> { if (!needAccess(new File(g.gameDir))) Ondevice.prepare(this, new File(g.gameDir), false); });
                    st.setOnClickListener(v -> play.performClick());
                    st.setContentDescription(play.label.getText() + ": " + st.getText());
                }
                if (!Boolean.FALSE.equals(code)) return;
                if (own) {
                    if (Ondevice.autoCodeUpdate(this, new File(g.gameDir), new File(g.packDir))) {
                        Ui.status(st, "Ready · updating game code", R.color.bn_leaf);
                        updating.put(st, g); updateTick();
                    } else Ui.status(st, "Ready · game code update waits", R.color.bn_leaf);
                    return;
                }
            });
        }, "nx-pack-check").start();
    }

    void manageGame(Game g) { manage(g); }

    void updateShaders(Game g) {
        Runnable sheet = () -> { if (isFinishing() || isDestroyed()) return; page(false); dev.peanuts.ui.GameSheet.open(this, g.titleId); };
        if (dev.peanuts.build.ShaderUpgradeUi.before(this, g.titleId, new File(g.packDir), shaderInputs(g.titleId), false, sheet)) return;
        sheet.run();
    }

    private void manage(Game g) { GameSettings.open(this, g); }

    void gameTab(LinearLayout content, Game g, boolean savesTab) {
        String noProfile = Profile.missing(g.titleId, g.name);
        if (savesTab) {
            UserSaves.picker(this, content, g);
            LinearLayout saves = Ui.add(content, Ui.listCard(this), 16);
            saves.addView(new Ui.Setting(this, "💾", getString(R.string.tab_backup_saves), v -> SaveUi.backup(this, g)).value(SaveUi.backupLine(this, g)).chevron(this).view);
            saves.addView(new Ui.Setting(this, "♻️", getString(R.string.tab_restore_saves), v -> SaveUi.restoreList(this, g)).value(getString(R.string.tab_restore_saves_desc)).chevron(this).view);
            saves.addView(new Ui.Setting(this, "📥", getString(R.string.tab_import_save), v -> SaveUi.importPick(this, g)).value(getString(R.string.tab_import_save_desc)).chevron(this).view);
            UserSaves.copyRow(this, saves, g);
            saves.addView(new Ui.Setting(this, "🗑", getString(R.string.tab_delete_save), v -> SaveUi.delete(this, g)).value(getString(R.string.tab_delete_save_desc)).chevron(this).view);
            File save = UserSaves.save(this, g);
            TextView where = Ui.add(content, Ui.small(this, getString(R.string.tab_save_where, save != null ? save.getPath() : getString(R.string.tab_not_set))), 6);
            UserSaves.where(where, g);
            where.setTextSize(12);
            where.setTextIsSelectable(true);
            where.setPadding(dp(4), 0, dp(4), 0);
            return;
        }
        Ui.add(content, Ui.section(this, getString(R.string.tab_sec_game_files)), 16);
        LinearLayout files = Ui.add(content, Ui.listCard(this), 6);
        TextView reading = Ui.small(this, getString(R.string.tab_reading_files));
        reading.setPadding(dp(10), dp(10), dp(10), dp(10));
        files.addView(reading);
        new Thread(() -> {
            List<DumpLayout.Item> items = DumpLayout.contents(new File(g.gameDir), Profile.of(g.titleId));
            runOnUiThread(() -> {
                if (isFinishing()) return;
                files.removeAllViews();
                for (DumpLayout.Item it : items) {
                    String emoji = it.kind.equals("base") ? "🎮" : it.kind.equals("update") ? "⬆️" : it.kind.equals("dlc") ? "🧩" : "⚠️";
                    Ui.Setting s = new Ui.Setting(this, emoji, it.title, null).value(it.detail);
                    if (it.kind.equals("problem")) s.status(it.title);
                    s.view.setClickable(false);
                    s.view.setFocusable(false);
                    files.addView(s.view);
                }
                dev.peanuts.ui.Feel.added(files);
            });
        }, "nx-game-files").start();
        Ui.add(content, Ui.section(this, getString(R.string.tab_sec_pack)), 16);
        LinearLayout pack = Ui.add(content, Ui.listCard(this), 6);
        if (Ondevice.isDump(new File(g.gameDir)) && noProfile == null)
            pack.addView(new Ui.Setting(this, "🔁", getString(R.string.tab_prepare_again), v -> { page(false); Ondevice.prepare(this, new File(g.gameDir), true); }).value(getString(R.string.tab_prepare_again_desc)).chevron(this).view);
        if (Ondevice.shows(g))
            pack.addView(new Ui.Setting(this, "⏳", getString(R.string.tab_preparing), v -> { page(false); Ondevice.manageJob(this); }).value(getString(R.string.tab_preparing_desc)).chevron(this).view);
        pack.addView(new Ui.Setting(this, "📦", getString(R.string.tab_export_pack), v -> PackUi.exportPick(this, g)).value(getString(R.string.tab_export_pack_desc)).chevron(this).view);
        if (noProfile == null)
            pack.addView(new Ui.Setting(this, "📲", getString(R.string.tab_import_pack), v -> PackUi.importPick(this, g)).value(getString(R.string.tab_import_pack_desc)).chevron(this).view);
        pack.addView(new Ui.Setting(this, "📁", getString(R.string.set_folders), v -> Folders.dialog(this, g)).value(getString(R.string.set_folders_desc)).chevron(this).view);
        Ui.add(content, Ui.section(this, getString(R.string.tab_sec_more)), 16);
        LinearLayout more = Ui.add(content, Ui.listCard(this), 6);
        CharSequence played = dev.peanuts.launch.PlayTime.line(this, g.titleId); if (played != null) more.addView(new Ui.Setting(this, "⏱️", getString(R.string.tab_played), null).value(played).view);
        if (noProfile == null && Shortcuts.supported(this))
            more.addView(new Ui.Setting(this, "🏠", getString(R.string.tab_add_shortcut), v -> Shortcuts.pin(this, g)).value(getString(R.string.tab_add_shortcut_desc)).chevron(this).view);
        more.addView(new Ui.Setting(this, "📨", getString(R.string.tab_share_log), v -> dev.peanuts.ui.BuildLogUi.shareLog(this, g.titleId, g.name, null, () -> shareLog(g.titleId))).value(getString(R.string.tab_share_log_desc)).chevron(this).view);
        String lp = Pack.libraryProblem(new File(g.packDir), g.titleId);
        File save = Folders.save(this, g);
        Ui.Details info = Ui.details(this, "Title ID: " + g.titleId + "\nGame: " + (PickedNup.is(this, g.gameDir) ? new File(g.gameDir).getName() + " (.nup used where it is, picked with the file picker)"
                : g.gameDir + (Nup.isNup(new File(g.gameDir)) ? " (.nup)" : "")) + "\nPack: " + g.packDir
                + "\nShaders: " + (lp == null ? "present (" + BuildConfig.NX_DMSH_VK_CHAIN + ")" : lp) + "\nSaves: " + (save != null ? save.getPath() : getString(R.string.tab_not_set)));
        info.text.setTextSize(12);
        Ui.add(content, info, 8);
        Ui.add(content, Ui.divider(this), 12, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        Ui.add(content, Ui.button(this, getString(R.string.tab_remove_from_list), Ui.Kind.DANGER, v -> { page(false); confirmRemove(g); }), 12, Ui.wrap());
    }

    private void openAccessSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        }
    }

    boolean needAccess(File game) { return (game == null || !CopyPlan.inApp(AppStorage.root(this), game.getPath())) && needAccess(); }

    private boolean listNeedsAccess() {
        List<Game> l = Game.load(this);
        if (l.isEmpty()) return true;
        for (Game g : l) if (!CopyPlan.inApp(AppStorage.root(this), g.gameDir)) return true;
        return false;
    }

    void copied(File game) {
        dev.peanuts.ui.Toasts.makeText(this, "Copied into the app: " + game.getName(), Toast.LENGTH_LONG).show();
        gamePicked(game);
    }

    boolean needAccess() {
        if (Environment.isExternalStorageManager()) return false;
        new dev.peanuts.ui.Sheet(this).setTitle(getString(R.string.access_title)).setMessage(getString(R.string.access_msg))
                .setPositiveButton(getString(R.string.btn_open_settings), (d, w) -> openAccessSettings()).setNegativeButton(getString(R.string.btn_cancel), null).show();
        return true;
    }

    void pickFolder(int request, String title) {
        dev.peanuts.ui.Toasts.makeText(this, title, Toast.LENGTH_LONG).show();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.android.externalstorage.documents/document/primary%3A"));
        startActivityForResult(i, request);
    }

    void addGame() {
        if (!Environment.isExternalStorageManager()) { addWithoutAccess(); return; }
        new dev.peanuts.ui.Sheet(this).setTitle(getString(R.string.add_game_title))
                .setItems(new String[] {getString(R.string.add_game_folder), getString(R.string.add_game_nup)}, (d, w) -> {
                    if (w == 0) pickFolder(PICK_GAME, "Pick your dump folder (with base/, and updates/ if any)");
                    else pickNup();
                })
                .setNegativeButton(getString(R.string.btn_cancel), null).show();
    }

    private void addWithoutAccess() {
        new dev.peanuts.ui.Sheet(this).setTitle(getString(R.string.add_game_title))
                .setItems(new String[] {getString(R.string.add_game_nup_here), getString(R.string.add_game_folder_copy),
                        getString(R.string.add_game_allow_access)}, (d, w) -> {
                    if (w == 0) pickNupHere();
                    else if (w == 1) { dev.peanuts.ui.Toasts.makeText(this, "Pick your dump folder (with base/, and updates/ if any)", Toast.LENGTH_LONG).show(); GameCopy.pickTree(this); }
                    else openAccessSettings();
                })
                .setNegativeButton(getString(R.string.btn_cancel), null).show();
    }

    void pickNupHere() {
        dev.peanuts.ui.Toasts.makeText(this, "Pick your game's .nup or .nsp file", Toast.LENGTH_LONG).show();
        startActivityForResult(PickedNup.pickIntent(), PICK_NUP_HERE);
    }

    private Game relinkFor;

    void relink(Game g) {
        boolean nup = Nup.extOf(g.gameDir) != null;
        if (!nup && needAccess()) return;
        relinkFor = g;
        if (!nup) pickFolder(PICK_GAME, "Pick " + g.name + "'s dump folder again");
        else if (Environment.isExternalStorageManager()) pickNup();
        else pickNupHere();
    }

    private void relinkTo(Game g, File game) {
        new Thread(() -> {
            String id = null, err;
            try { id = Pack.playableIdOf(game); err = GameFile.relinkProblem(g.titleId, g.name, id, game.getName()); } catch (IOException e) { err = e.getMessage(); }
            if (err == null) {
                synchronized (Game.class) {
                    List<Game> list = Game.load(this);
                    int i = GameFile.index(list, g.gameDir);
                    if (i >= 0) list.set(i, new Game(g.titleId, g.name, game.getPath(), g.packDir, list.get(i).used));
                    else list.add(new Game(g.titleId, g.name, game.getPath(), g.packDir, g.used));
                    Game.save(this, list);
                }
                if (!game.getPath().equals(g.gameDir)) PickedNup.forget(this, new File(g.gameDir));
            } else if (!game.getPath().equals(g.gameDir)) PickedNup.forget(this, game);
            String fe = err;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (fe != null) { error(fe); return; }
                dev.peanuts.ui.Toasts.makeText(this, g.name + " now uses " + game.getName() + ".", Toast.LENGTH_LONG).show();
                refresh();
            });
        }, "nx-relink").start();
    }

    private void nupHere(Uri u) {
        new Thread(() -> {
            File f = null;
            String err = null;
            boolean streamed = false;
            try { f = PickedNup.picked(this, u); } catch (PickedNup.Streamed e) { err = e.getMessage(); streamed = true; } catch (IOException e) { err = e.getMessage(); }
            File ff = f;
            String fe = err;
            boolean fs = streamed;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (ff == null) {
                    relinkFor = null;
                    AlertDialog.Builder b = Ui.explain(this, dev.peanuts.ui.CnText.tr(this, "Cannot use this file"), fe, u.toString()).setNegativeButton(getString(R.string.btn_ok), null);
                    if (fs) b.setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Copy into the app"), (d, w) -> GameCopy.copyNup(this, u));
                    b.show();
                    return;
                }
                if (relinkFor != null) { Game g = relinkFor; relinkFor = null; relinkTo(g, ff); return; }
                addAll(List.of(ff), true);
            });
        }, "nx-pick-nup").start();
    }

    private void pickNup() {
        dev.peanuts.ui.Toasts.makeText(this, "Pick your game's .nup or .nsp file", Toast.LENGTH_LONG).show();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.android.externalstorage.documents/document/primary%3A"));
        startActivityForResult(i, PICK_NUP);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (dev.peanuts.ui.LibrarySettings.result(this, request, result, data)) return;
        if (Ondevice.activityResult(this, request, result, data)) return;
        if (request == ReadinessActivity.REQUEST) { if (result == ReadinessActivity.FIX_DRIVER) dev.peanuts.ui.DriverActivity.open(this); return; }
        if (request == dev.peanuts.ui.DriverActivity.REQUEST_GAME) {
            if (settingsGame != null) gameSettingsAgain();
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK_DRIVER) { GpuDriver.picked(this, data.getData()); return; }
        if (GameCopy.activityResult(this, request, data)) return;
        if (PackUi.documentResult(this, request, data.getData())) return;
        if (SaveUi.documentResult(this, request, data.getData())) return;
        if (CheatsUi.documentResult(this, request, data.getData())) return;
        if (request == PICK_NUP_HERE) { nupHere(data.getData()); return; }
        if (request == PICK_NUP) {
            String p = PathUtil.documentToPath(data.getData());
            if (p == null) { nupHere(data.getData()); return; }
            gamePicked(new File(p));
            return;
        }
        if (request == PICK_DLL) {
            String err = Lsfg.install(this, data.getData());
            dev.peanuts.ui.Toasts.makeText(this, err == null ? "Lossless.dll installed" : "Lossless.dll not installed: " + err, Toast.LENGTH_LONG).show();
            return;
        }
        String path = PathUtil.treeToPath(data.getData());
        if (path == null) { error("That folder is not on this phone's storage (" + data.getData() + ")."); return; }
        File dir = new File(path);
        if (Folders.activityResult(this, request, dir)) return;
        if (PackUi.activityResult(this, request, dir)) return;
        if (request == PICK_GAME) gamePicked(dir);
        else if (request == PICK_PACK && pendingGame != null) { pendingPackPick = dir; addWithPack(pendingGame, pendingId, dir); }
    }

    private void gamePicked(File game) {
        if (relinkFor != null) { Game g = relinkFor; relinkFor = null; relinkTo(g, game); return; }
        if (Nup.isNup(game) || Nup.wrongCase(game)) { nupPicked(game); return; }
        if (Pack.npdmOf(game) != null) { addAll(List.of(game), true); return; }
        List<File> found = PackFind.gamesIn(game);
        if (found.size() == 1) { gamePicked(found.get(0)); return; }
        if (found.isEmpty()) {
            error(game + " has no main.npdm (base/exefs/, updates/<version>/exefs/ or exefs/), no .nup file and no game folder in it. Pick the game's own folder, its .nup file, or the folder that holds your games.");
            return;
        }
        addAll(found, false);
    }

    private void nupPicked(File nup) {
        if (Nup.wrongCase(nup)) { error(nup.getName() + ": rename it so that its name ends in \".nup\" or \".nsp\" (lower case); the game and the tools read only that name."); return; }
        if (!Nup.picked(nup) && !nup.canRead()) { error(nup + " cannot be read. Check that All files access is on."); return; }
        addAll(List.of(nup), true);
    }

    private static final class Pick {
        final File game;
        String id, name, error;
        String plain;
        boolean unsupported;
        boolean dump;
        PackFind.Found pack;
        DumpLayout.Found found;
        String key;
        final List<Game> others = new ArrayList<>();

        Pick(File game) { this.game = game; name = game.getName(); }
    }

    private void fill(Pick k, boolean single) {
        File g = k.game;
        String why = Profile.missing(k.id, single ? null : g.getName());
        if (why != null) { k.unsupported = true; k.error = why; return; }
        k.name = Profile.of(k.id).name;
        k.dump = Pack.isDump(g);
        String pp = Folders.pickedPack(this, k.id);
        File pd = pp == null ? null : new File(pp);
        try { if (pd != null && !Pack.read(pd).titleId.equals(k.id)) pd = null; } catch (IOException e) { pd = null; }
        k.pack = Folders.find(this, pd, g, k.id);
        if (k.pack == null) k.found = DumpLayout.find(g);
        else if (!k.pack.pack.gameVersion(g).equals(k.pack.pack.version))
            android.util.Log.i("nxnative", "Add game: " + g.getName() + " keeps the pack's build (version " + k.pack.pack.version + ") as version " + k.pack.pack.gameVersion(g) + ": same build IDs, same code");
        k.key = Game.key(g.getPath(), k.id);
        List<Game> list = Game.load(this);
        for (int i : GameList.others(list, k.id, g.getPath(), k.key, Game::key)) k.others.add(list.get(i));
        android.util.Log.i("nxnative", "Add game: " + g + " (" + k.id + ", " + k.key + "): " + (k.pack == null ? "no usable pack" : "pack " + k.pack.dir + (k.pack.tier == PackFind.READY ? " (ready)" : " (shader update)"))
                + (k.others.isEmpty() ? "" : "; " + k.others.size() + " other dump(s) of it on the list"));
    }

    private void addAll(List<File> picked, boolean single) {
        dev.peanuts.ui.Toasts.makeText(this, single ? "Checking " + picked.get(0).getName() + "…" : "Checking " + picked.size() + " games…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            List<Pick> out = new ArrayList<>();
            for (File g : picked) {
                Pick k = new Pick(g);
                out.add(k);
                if (Nup.wrongCase(g)) { k.error = g.getName() + ": rename it so that its name ends in \".nup\" or \".nsp\" (lower case)."; continue; }
                try { k.id = Pack.playableIdOf(g); } catch (IOException e) {
                    k.error = e.getMessage();
                    if (e instanceof Nsp.Refused) k.plain = ((Nsp.Refused) e).plain;
                    android.util.Log.w("nxnative", "[RED] Add game: " + g.getName() + ": " + e);
                    continue;
                }
                List<String> members = Pack.nupMembers(g);
                fill(k, single && members.size() < 2);
                for (int m = 1; m < members.size(); m++) {
                    Pick o = new Pick(g);
                    o.id = members.get(m);
                    out.add(o);
                    fill(o, false);
                }
            }
            boolean one = single && out.size() == 1;
            runOnUiThread(() -> { if (!isFinishing()) added(out, one); });
        }, "nx-add-game").start();
    }

    private void added(List<Pick> picks, boolean single) {
        if (single) {
            Pick k = picks.get(0);
            if (k.error != null) {
                if (k.plain != null) Ui.explain(this, dev.peanuts.ui.CnText.tr(this, "Cannot use this NSP"), k.plain, k.error).setPositiveButton(getString(R.string.btn_ok), null).show();
                else error(k.error);
                return;
            }
            askReplace(k.name, k.game, k.others, replace -> {
                if (k.pack != null) { addWithPack(k.game, k.id, k.pack.dir, replace); return; }
                if (replace != null) removeEntries(replace);
                if (k.found != null && k.found.error == null) {
                    if (k.found.build >= 0 && k.found.build != k.found.version)
                        android.util.Log.i("nxnative", "Add game: " + k.game.getName() + " " + DumpLayout.name(k.found.version) + " is " + Profile.of(k.id).buildName(k.found.build) + " by its build IDs");
                    Ondevice.prepare(this, k.game, false);
                    return;
                }
                if (k.found != null && k.found.otherBuild) { Ondevice.prepare(this, k.game, false); return; }
                pendingGame = k.game;
                pendingId = k.id;
                String what = Nup.isNup(k.game) ? ".nup" : "folder";
                String why = k.found != null && k.found.error != null ? k.found.error
                        : "No pack found for this " + what + ", and it is not a dump Prepare can start from.";
                Ui.explain(this, "No pack for this " + what, why + "\n\nIf you have a pack folder made for exactly this " + what + " (with pack.tsv), you can pick it.",
                                k.found != null ? k.found.detail : "")
                        .setPositiveButton(getString(R.string.btn_ok), null)
                        .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Pick a pack folder"), (d, w) -> pickFolder(PICK_PACK, "Pick the pack folder (android-pack, with pack.tsv)")).show();
            });
            return;
        }
        List<String> ok = new ArrayList<>(), unsupported = new ArrayList<>(), prepare = new ArrayList<>(), noPack = new ArrayList<>(), failed = new ArrayList<>(), twice = new ArrayList<>();
        for (Pick k : picks) {
            if (k.unsupported) { unsupported.add(k.game.getName() + " (" + k.id + ")"); continue; }
            if (k.error != null) { failed.add(k.plain != null ? k.game.getName() + ": " + k.plain : k.error); continue; }
            if (k.pack != null) {
                String err = add(k.game, k.id, k.pack.dir, null);
                if (err == null) ok.add(k.pack.pack.name.isEmpty() ? k.name : k.pack.pack.name);
                else failed.add(k.game.getName() + ": " + err);
            } else if (k.dump) {
                cardFor(k.game, k.id);
                prepare.add(k.name);
            } else noPack.add(k.game.getName());
            if (!k.others.isEmpty() && (k.pack != null || k.dump)) twice.add(k.game.getName());
        }
        refresh();
        StringBuilder m = new StringBuilder();
        if (!ok.isEmpty()) m.append("Added: ").append(TextUtils.join(", ", ok)).append(".");
        if (!prepare.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("Needs Prepare: ").append(TextUtils.join(", ", prepare))
                .append(". No pack that fits was found: its card's Prepare makes one on this phone (one game at a time).");
        if (!unsupported.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append(getString(R.string.not_supported_yet)).append(": ").append(TextUtils.join(", ", unsupported))
                .append(". Install a build that includes them (Settings › About lists the games this one has).");
        if (!noPack.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("No pack found: ").append(TextUtils.join(", ", noPack))
                .append(". Add it on its own to pick its pack folder.");
        if (!failed.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("Not added: ").append(TextUtils.join(" ", failed));
        if (!twice.isEmpty()) m.append(m.length() > 0 ? "\n\n" : "").append("Another dump of the same game was on the list already, so both cards are kept: ")
                .append(TextUtils.join(", ", twice)).append(". the game page › Remove from list takes one away (nothing is deleted).");
        android.util.Log.i("nxnative", "Add game: " + m.toString().replace("\n\n", " | "));
        new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, ok.isEmpty() && prepare.isEmpty() ? "No game added" : "Games added")).setMessage(m).setPositiveButton(getString(R.string.btn_ok), null).show();
    }

    private void askReplace(String name, File game, List<Game> others, java.util.function.Consumer<List<String>> then) {
        if (others.isEmpty()) { then.accept(null); return; }
        List<String> dirs = new ArrayList<>();
        StringBuilder s = new StringBuilder();
        for (Game o : others) { dirs.add(o.gameDir); s.append("\n• ").append(o.gameDir); }
        new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.isZh(this) ? "替换 " + name + "？" : "Replace " + name + "?")
                .setMessage("Another dump of " + name + " is on your list:" + s + "\n\nUse " + game.getName() + " instead? Only the list entry changes: no dump, pack or save is deleted.")
                .setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Replace"), (d, w) -> then.accept(dirs))
                .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Keep both"), (d, w) -> then.accept(null))
                .setNegativeButton(getString(R.string.btn_cancel), null).show();
    }

    private void removeEntries(List<String> gameDirs) {
        synchronized (Game.class) {
            List<Game> list = Game.load(this);
            list.removeIf(x -> gameDirs.contains(x.gameDir));
            Game.save(this, list);
        }
        refresh();
    }

    Game cardFor(File game, String id) {
        List<Game> list = Game.load(this);
        List<Integer> same = GameList.matches(list, id, game.getPath(), Game.key(game.getPath(), id), Game::key);
        if (!same.isEmpty()) return list.get(same.get(0));
        Profile p = Profile.of(id);
        Game g = Game.put(this, new Game(id, p == null ? id : p.name, game.getPath(), AppStorage.pack(this, id).getPath()));
        refresh();
        return g;
    }

    void pickPackFor(File game, String id) {
        pendingGame = game;
        pendingId = id;
        pickFolder(PICK_PACK, "Pick the pack folder (the one with pack.tsv and shaders/)");
    }

    private boolean addWithPack(File game, String id, File packDir) { return addWithPack(game, id, packDir, null); }

    private boolean addWithPack(File game, String id, File packDir, List<String> replace) {
        String err = add(game, id, packDir, replace);
        if (err != null) { error(err); return false; }
        refresh();
        if (packDir.equals(pendingPackPick)) Folders.pickedPack(this, id, packDir.getPath());
        String note = "";
        String lp = Pack.libraryProblem(packDir, id);
        if (lp != null) { note += " " + Pack.libraryText(packDir, id); android.util.Log.i("nxnative", id + ": added with " + packDir + ": " + lp); }
        String name;
        try { name = Pack.read(packDir).name; } catch (IOException e) { name = id; }
        dev.peanuts.ui.Toasts.makeText(this, "Added " + (name.isEmpty() ? id : name) + "." + note, Toast.LENGTH_LONG).show();
        return true;
    }

    private String add(File game, String id, File packDir, List<String> replace) {
        Pack pack;
        try { pack = Pack.read(packDir); } catch (IOException e) { return e.getMessage(); }
        if (!pack.titleId.equals(id)) return "The pack is for " + pack.titleId + ", the game " + (Nup.isNup(game) ? ".nup" : "folder") + " holds " + id + ".";
        String why = Profile.missing(id, pack.name.isEmpty() ? null : pack.name);
        if (why != null) return why;
        if (Nup.isNup(game) || DumpLayout.Direct.is(game)) {
            String romfs;
            try { romfs = pack.romfsPath(game); } catch (IOException e) { return game.getName() + " cannot be used: " + e.getMessage(); }
            if (romfs == null) return game.getName() + " has no " + pack.romfsSelector() + " with a RomFS (the pack is for version " + pack.version + ").";
        } else if (pack.romfs(game) == null) return "No RomFS in " + game + " (looked for " + pack.romfsRel + ", romfs/ and updates/<version>/romfs).";
        Game.put(this, new Game(id, pack.name.isEmpty() ? id : pack.name, game.getPath(), packDir.getPath()), replace);
        return null;
    }

    private void confirmRemove(Game g) {
        File save = Folders.save(this, g);
        if (CopyPlan.isCopy(AppStorage.root(this), g.gameDir)) { confirmRemoveCopy(g, save); return; }
        Ui.confirmDanger(this, dev.peanuts.ui.CnText.isZh(this) ? "移除 " + g.name + "？" : "Remove " + g.name + "?",
                "Only the list entry goes. Your dump, its pack and your saves" + (save != null ? " (" + save.getPath() + ")" : "") + " stay on the phone; Add game brings it back.",
                getString(R.string.btn_remove), () -> {
                    List<Game> list = Game.load(this);
                    list.removeIf(x -> x.gameDir.equals(g.gameDir) && !GameList.otherProgram(x.titleId, g.titleId, g.gameDir));
                    Game.save(this, list);
                    PickedNup.forget(this, new File(g.gameDir));
                    refresh();
                });
    }

    private void confirmRemoveCopy(Game g, File save) {
        Runnable drop = () -> { List<Game> list = Game.load(this); list.removeIf(x -> x.gameDir.equals(g.gameDir) && !GameList.otherProgram(x.titleId, g.titleId, g.gameDir)); Game.save(this, list); refresh(); };
        new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.isZh(this) ? "移除 " + g.name + "？" : "Remove " + g.name + "?")
                .setMessage("This game is a copy in the app's storage (" + g.gameDir + "). Remove the list entry only, or delete the copy as well (it cannot be undone; "
                        + "your original dump, the pack and your saves" + (save != null ? " (" + save.getPath() + ")" : "") + " stay).")
                .setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Remove only"), (d, w) -> drop.run())
                .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Delete the copy"), (d, w) -> Ui.confirmDanger(this, dev.peanuts.ui.CnText.tr(this, "Delete the copy?"), "Deleted: " + g.gameDir + ". This cannot be undone.", getString(R.string.btn_delete), () -> {
                    List<Game> list = Game.load(this); list.removeIf(x -> x.gameDir.equals(g.gameDir)); Game.save(this, list); refresh();
                    if (!GameCopy.deleteCopy(this, new File(g.gameDir))) error("Not all of " + g.gameDir + " could be deleted.");
                }))
                .setNegativeButton(getString(R.string.btn_cancel), null).show();
    }

    void launch(Game card) {
        final Game asked = card;
        dev.peanuts.play.PlayMode.launching(this, card.titleId);
        if (needAccess(new File(card.gameDir))) return;
        if (Edition.on(this, card.titleId) && Edition.offered(card)) {
            Game e = Edition.forPlay(this, card);
            if (e == null) {
                Ui.explain(this, "No pack for the Switch 2 Edition yet", Edition.name(card) + " needs its own pack (its own code and shaders). Prepare it on a computer with "
                        + "scripts/pack_android.py --program 1 and put it in the app's packs/" + Edition.program1(new File(card.gameDir)) + ", or switch the edition back on the game's page.",
                        "Game: " + card.gameDir).setPositiveButton(getString(R.string.btn_ok), null).show();
                return;
            }
            card = e;
        }
        Game g0 = Folders.repack(this, card);
        boolean plain = withoutMods.remove(g0.gameDir), notBuilt[] = {false};
        String modPack = dev.peanuts.settings.ModsSection.packToPlay(this, g0.titleId, g0.gameDir, g0.packDir, plain ? null : () -> notBuilt[0] = true);
        Game gm = modPack == null || modPack.equals(g0.packDir) ? g0 : new Game(g0.titleId, g0.name, g0.gameDir, modPack, g0.used);
        boolean stale = false;
        if (gm != g0) {
            boolean refuse;
            boolean toVariant = dev.peanuts.build.ModdedBuild.isVariantPack(new File(gm.packDir));
            try { refuse = PackCheck.blocking(this, Pack.read(new File(gm.packDir)), new File(gm.gameDir)) != null; } catch (IOException e) { refuse = true; }
            if (!refuse && toVariant && Pack.libraryProblem(new File(gm.packDir), gm.titleId) != null) refuse = true;
            if (refuse && toVariant) {
                gm = g0;
                stale = !plain;
            }
        }
        if (notBuilt[0] || stale) { modsNotReady(asked, gm, stale); return; }
        final Game g = gm;
        File saveGone = Folders.goneSave(this, g);
        if (saveGone != null) { Folders.saveGoneDialog(this, g, saveGone); return; }
        String savesFolder = Folders.savesFolderProblem(this, g);
        if (savesFolder != null) { Folders.savesFolderDialog(this, g, savesFolder); return; }
        String gone = gone(g);
        if (gone != null) {
            Ui.explain(this, dev.peanuts.ui.CnText.tr(this, "Game file gone"), GameFile.goneText(new File(g.gameDir).getName()), gone)
                    .setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Pick it again"), (d, w) -> relink(g)).setNeutralButton(getString(R.string.btn_remove), (d, w) -> confirmRemove(g)).setNegativeButton(getString(R.string.btn_cancel), null).show();
            return;
        }
        String why = Profile.missing(g.titleId, g.name);
        if (why != null) { error(why); return; }
        if (SaveUi.busy(g.titleId)) { error("A save backup or restore of " + g.name + " is still working: Play waits for it."); return; }
        if (PackUi.busy(g.titleId)) { error("An export or import of " + g.name + "'s pack is still working: Play waits for it."); return; }
        File gd = new File(g.gameDir);
        boolean dump = Ondevice.isDump(gd);
        Runnable pickPack = () -> { pendingGame = gd; pendingId = g.titleId; pickFolder(PICK_PACK, "Pick the pack folder (the one with pack.tsv and shaders/)"); };
        Pack p;
        try {
            p = Pack.read(new File(g.packDir));
        } catch (IOException e) {
            if (dump) packProblem(g, "This game has no pack that can be used yet.", e.getMessage(), pickPack);
            else Ui.explain(this, dev.peanuts.ui.CnText.tr(this, "No pack for this game"), "This game has no pack that can be used. the game page › Folders picks one.", e.getMessage() + "\nPack: " + g.packDir)
                    .setPositiveButton(getString(R.string.btn_ok), null).show();
            return;
        }
        String bad = PackCheck.blocking(this, p, gd);
        if (bad != null) {
            BuildCheck.Result b = BuildCheck.build(p, gd);
            boolean untested = p.unfinishedModule() == null && PackCheck.rewriting(this, p.dir, gd, p.titleId) == null
                    && (b.kind == BuildCheck.Kind.UNSUPPORTED || b.kind == BuildCheck.Kind.ROMFS);
            if (!untested) {
                int cut = bad.indexOf("\n\n");
                packProblem(g, cut > 0 ? bad.substring(0, cut) : bad, cut > 0 ? bad.substring(cut + 2) : "", pickPack);
                return;
            }
            if (!playAnyway.contains(g.gameDir)) {
                Ui.explain(this, dev.peanuts.ui.CnText.tr(this, "Untested game version"), b.message + "\n\n" + PrepareText.ANYWAY_WARNING, b.detail + "\nPack: " + g.packDir)
                        .setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Play anyway"), (d, w) -> { playAnyway.add(g.gameDir); launch(g); })
                        .setNegativeButton(getString(R.string.btn_cancel), null).show();
                return;
            }
            android.util.Log.w("nxnative", g.titleId + ": Play anyway: " + b.kind + ": " + b.detail);
        }
        if (dev.peanuts.build.ShaderUpgradeUi.before(this, g.titleId, new File(g.packDir), shaderInputs(g.titleId), true, () -> launchModShaders(g, gd, dump, pickPack))) return;
        launchModShaders(g, gd, dump, pickPack);
    }

    private void launchModShaders(Game g, File gd, boolean dump, Runnable pickPack) {
        if (isFinishing() || isDestroyed()) return;
        if (dev.peanuts.build.ModShadersUi.before(this, g.titleId, new File(g.packDir), dev.peanuts.build.NspDirect.gameHome(gd), true, () -> launchShaders(g, gd, dump, pickPack))) return;
        launchShaders(g, gd, dump, pickPack);
    }

    private static String shaderInputs(String titleId) { Profile p = Profile.of(titleId); return p == null ? null : p.shaderInputs; }

    private void launchShaders(Game g, File gd, boolean dump, Runnable pickPack) {
        if (isFinishing() || isDestroyed()) return;
        String lp = Pack.libraryProblem(new File(g.packDir), g.titleId);
        if (lp != null && Pack.playableLibrary(new File(g.packDir), g.titleId) != null) {
            if (dump) Ondevice.autoUpdate(this, gd, new File(g.packDir), g.titleId);
            start(g);
            return;
        }
        if (lp != null && Pack.legacyLibrary(new File(g.packDir), g.titleId) != null) {
            if (dump) Ondevice.autoUpdate(this, gd, new File(g.packDir), g.titleId);
            dev.peanuts.ui.Toasts.makeText(this, ShaderLibs.LEGACY_WARNING, Toast.LENGTH_LONG).show();
            start(g);
            return;
        }
        if (lp != null) {
            AlertDialog.Builder b = new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "Shaders missing"))
                    .setMessage((dump ? Ondevice.shadersText(new File(g.packDir), g.titleId) : "Without them the game draws nothing.")
                            + "\n\n" + lp)
                    .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Pick pack folder"), (d, w) -> pickPack.run()).setNegativeButton(getString(R.string.btn_cancel), null);
            if (dump) b.setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Prepare"), (d, w) -> Ondevice.prepare(this, gd, false));
            else b.setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Start anyway"), (d, w) -> start(g));
            b.show();
            return;
        }
        start(g);
    }

    private static final java.util.Set<String> playAnyway = new java.util.HashSet<>();
    private static final java.util.Set<String> withoutMods = new java.util.HashSet<>();

    private void modsNotReady(Game card, Game g, boolean stale) {
        dev.peanuts.settings.ModsSection.due(this, g.titleId, g.name, g.gameDir, g.packDir);
        Runnable plain = () -> Ui.confirmDanger(this, dev.peanuts.ui.CnText.tr(this, "Play without mods?"), dev.peanuts.build.ModdedBuild.withoutModsWarning(g.name),
                dev.peanuts.ui.CnText.tr(this, "Play without mods"), () -> { withoutMods.add(g.gameDir); launch(card); withoutMods.remove(g.gameDir); });
        if (dev.peanuts.settings.ModsSection.convertAsk(this, g.titleId, g.name, g.gameDir, g.packDir, plain)) return;
        new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "The build with mods is not ready"))
                .setMessage(dev.peanuts.settings.ModsSection.waitText(g.titleId, g.name, stale))
                .setPositiveButton(getString(R.string.btn_ok), null)
                .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Play without mods"), (d, w) -> plain.run())
                .show();
    }

    private void packProblem(Game g, String why, String detail, Runnable pickPack) {
        File gd = new File(g.gameDir);
        boolean dump = Ondevice.isDump(gd);
        AlertDialog.Builder b = Ui.explain(this, dev.peanuts.ui.CnText.tr(this, "The pack cannot start this game"), why + (dump ? "\n\nPrepare again rewrites the game's code from your dump (a few minutes; shaders are kept)." : ""),
                        (detail.isEmpty() ? "" : detail + "\n") + "Pack: " + g.packDir)
                .setNegativeButton(getString(R.string.btn_cancel), null).setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Pick pack folder"), (d, w) -> pickPack.run());
        if (dump) b.setPositiveButton(getString(R.string.tab_prepare_again), (d, w) -> Ondevice.prepare(this, gd, false));
        b.show();
    }

    private void start(Game g) {
        if (GpuDriver.launchesSystem(this, g.titleId) && Readiness.customDriversFit(Prefs.facts(this, Recommend.SYSTEM))) {
            new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "Turnip recommended"))
                    .setMessage("You're about to play with the system GPU driver. We recommend Turnip for better game compatibility and stability."
                            + (GpuDriver.selected(this, g.titleId) != null ? "\n\nAn extra driver setting is forcing the system driver. Change that setting to use your selected driver." : ""))
                    .setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Choose driver"), (d, w) -> {
                        gameSettings(g);
                        dev.peanuts.ui.DriverActivity.openForGame(this, g.titleId, g.name);
                    })
                    .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Play anyway"), (d, w) -> startWithDriver(g))
                    .setNegativeButton(getString(R.string.btn_cancel), null).show();
            return;
        }
        KnownDrivers.Bad bad = GpuDriver.launchesSystem(this, g.titleId) ? null : GpuDriver.problem(this, GpuDriver.selected(this, g.titleId));
        if (bad != null) {
            new dev.peanuts.ui.Sheet(this).setTitle(KnownDrivers.NOTICE_TITLE)
                    .setMessage(KnownDrivers.notice(bad))
                    .setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Change driver"), (d, w) -> {
                        gameSettings(g);
                        dev.peanuts.ui.DriverActivity.openForGame(this, g.titleId, g.name);
                    })
                    .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Play anyway"), (d, w) -> startWithDriver(g))
                    .setNegativeButton(getString(R.string.btn_cancel), null).show();
            return;
        }
        startWithDriver(g);
    }

    private void startWithDriver(Game g) {
        startWithDriver(g, null);
    }

    private void startWithDriver(Game g, ProgramSwitchActivity.Handoff switched) {
        Game.touch(this, g);
        Intent intent = new Intent(this, GameActivity.class).putExtra("title_id", g.titleId).putExtra("name", g.name).putExtra("game", g.gameDir).putExtra("pack", g.packDir);
        if (getIntent().getBooleanExtra("no_pause", false) || switched != null && switched.noPause) intent.putExtra("no_pause", true);
        if (getIntent().getBooleanExtra("show_when_locked", false) || switched != null && switched.showWhenLocked) intent.putExtra("show_when_locked", true);
        if (switched != null) {
            intent.putExtra("oe_launch_param", switched.paramFile);
            if (switched.fromProgram >= 0) intent.putExtra("oe_prev_program", switched.fromProgram);
            if (switched.who != null) intent.putExtra(dev.peanuts.users.WhoPlays.EXTRA, switched.who);
        }
        String listId = g.titleId;
        { boolean held = false; String byDir = null;
          for (Game x : Game.load(this)) { if (x.titleId.equalsIgnoreCase(g.titleId)) held = true; else if (x.gameDir.equals(g.gameDir) && byDir == null) byDir = x.titleId; }
          if (!held && byDir != null) listId = byDir; }
        if (!listId.equals(g.titleId)) intent.putExtra("peanuts_list_id", listId);
        dev.peanuts.ctl.Ctl.started(listId, g.gameDir, g.packDir);
        dev.peanuts.GameReturn.remember(this, listId, g.name, g.gameDir, g.packDir);
        if (switched != null) {
            int display = switched.display;
            if (display == android.view.Display.INVALID_DISPLAY || display == android.view.Display.DEFAULT_DISPLAY || !dev.peanuts.Screens.startOn(this, intent, display)) startActivity(intent);
            return;
        }
        dev.peanuts.Screens.startGame(this, intent);
    }

    private void overlayItems() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        Overlay.rows(this, box, null);
        dev.peanuts.overlay.HudSettings.rows(this, box);
        Ui.sheet(this, dev.peanuts.ui.CnText.tr(this, "Overlay"), box).setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Done"), null).setOnDismissListener(d -> refreshSettings()).show();
    }

    private String resLabel() { return Prefs.windowName(Prefs.window(this), true); }

    private void gameRes() {
        int i = Math.max(0, java.util.Arrays.asList(Prefs.WINDOWS).indexOf(Prefs.window(this)));
        new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "Game resolution"))
                .setSingleChoiceItems(dev.peanuts.ui.CnText.arr(this, Prefs.WINDOW_NAMES), i, (d, w) -> { Prefs.window(this, Prefs.WINDOWS[w]); refreshSettings(); d.dismiss(); })
                .setNegativeButton(dev.peanuts.ui.CnText.tr(this, "Cancel"), null).show();
    }

    static String capLabel(int v) { return v < 0 ? "Default" : v == 0 ? "The game's own" : v + " fps"; }

    private String capLabelLocal(int v) { return v < 0 ? getString(R.string.status_default) : v == 0 ? getString(R.string.status_game_own) : v + " fps"; }

    private void fpsCap() {
        int cur = Prefs.fpsCap(this), n = Prefs.FPS_CAPS.length;
        String[] labels = new String[n + 1];
        labels[0] = capLabelLocal(-1);
        int checked = 0;
        for (int k = 0; k < n; k++) {
            int v = Prefs.FPS_CAPS[k];
            labels[k + 1] = capLabelLocal(v);
            if (v == cur) checked = k + 1;
        }
        new dev.peanuts.ui.Sheet(this).setTitle(dev.peanuts.ui.CnText.tr(this, "Frame rate cap"))
                .setSingleChoiceItems(labels, checked, (d, w) -> { Prefs.fpsCap(this, w == 0 ? -1 : Prefs.FPS_CAPS[w - 1]); refreshSettings(); d.dismiss(); })
                .setNegativeButton(dev.peanuts.ui.CnText.tr(this, "Cancel"), null).show();
    }

    private void frameGen() {
        dev.peanuts.ui.Sheet.Body box = new dev.peanuts.ui.Sheet.Body(this);
        File dll = Lsfg.find(this);
        Lsfg.rows(this, box, Lsfg.note + (dll != null ? "" : ". Put it in Documents/Emulation/bios or Switch2, or pick it."), null, () -> {});
        box.group(Ui.small(this, "Ported from Eden (GPL-3.0-or-later). Lossless.dll is yours; it is never part of the app."));
        Ui.sheet(this, dev.peanuts.ui.CnText.tr(this, "Frame generation"), box).setPositiveButton(dev.peanuts.ui.CnText.tr(this, "Done"), null).setOnDismissListener(d -> refreshSettings())
                .setNeutralButton(dev.peanuts.ui.CnText.tr(this, "Pick Lossless.dll"), (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                    startActivityForResult(i, PICK_DLL);
                }).show();
    }

    private void shareLog() { shareLog((String) null); }

    private void shareLog(String titleId) {
        File log = LogProvider.newest(this, titleId);
        if (log == null) { error(titleId == null ? "No log yet." : "No log of this game yet."); return; }
        shareLog(log);
    }

    void shareLog(File log) { shareLog(log, null); }

    void shareLog(File log, File digest) {
        Uri uri = LogProvider.uri(log);
        Intent send;
        if (digest == null) send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri);
        else {
            Uri du = LogProvider.uri(digest);
            send = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("text/plain").putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(List.of(uri, du)));
        }
        send.putExtra(Intent.EXTRA_SUBJECT, "nxnative log " + log.getName());
        ClipData clip = ClipData.newRawUri(log.getName(), uri);
        if (digest != null) clip.addItem(new ClipData.Item(LogProvider.uri(digest)));
        send.setClipData(clip);
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "Share " + log.getName()));
    }

    void openLink(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException e) { error("No app can open " + url); }
    }

    void error(String msg) { new dev.peanuts.ui.Sheet(this).setMessage(msg).setPositiveButton(getString(R.string.btn_ok), null).show(); }

    private static String padPanelLabel(int v) {
        return PadPanel.OPEN_NAMES[v] + ". By touch: swipe in from the left edge, or the right edge for the quick menu, or Back";
    }

    private static String rotationLabel(int r) {
        return new String[] {"Landscape: the game window stays horizontal on a phone", "Landscape (fixed): the game window keeps one landscape side and never flips",
                "Reverse landscape (fixed): the game window keeps the other landscape side and never flips", "Automatic: the game follows the phone's rotation, portrait too"}[r];
    }

    private void pick(String title, String[] items, int cur, java.util.function.IntConsumer set) {
        new dev.peanuts.ui.Sheet(this).setTitle(title).setSingleChoiceItems(items, cur, (d, w) -> { set.accept(w); refreshSettings(); d.dismiss(); }).setNegativeButton(dev.peanuts.ui.CnText.tr(this, "Cancel"), null).show();
    }

    private String languageLabel(String tag) {
        if (dev.peanuts.ui.LocaleHelper.LANG_ZH_CN.equals(tag)) return getString(R.string.lang_zh_cn);
        if (dev.peanuts.ui.LocaleHelper.LANG_EN.equals(tag)) return getString(R.string.lang_en);
        return getString(R.string.lang_system);
    }

    private void pickLanguage() {
        String[] tags = { dev.peanuts.ui.LocaleHelper.LANG_SYSTEM, dev.peanuts.ui.LocaleHelper.LANG_ZH_CN, dev.peanuts.ui.LocaleHelper.LANG_EN };
        String[] labels = { getString(R.string.lang_system), getString(R.string.lang_zh_cn), getString(R.string.lang_en) };
        String cur = dev.peanuts.ui.LocaleHelper.getLanguage(this);
        int checked = dev.peanuts.ui.LocaleHelper.LANG_ZH_CN.equals(cur) ? 1 : dev.peanuts.ui.LocaleHelper.LANG_EN.equals(cur) ? 2 : 0;
        new dev.peanuts.ui.Sheet(this).setTitle(getString(R.string.pref_language))
                .setSingleChoiceItems(labels, checked, (d, w) -> {
                    dev.peanuts.ui.LocaleHelper.setLanguage(this, tags[w]);
                    d.dismiss();
                    recreate();
                })
                .setNegativeButton(getString(R.string.btn_cancel), null).show();
    }
}
