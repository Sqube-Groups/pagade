package com.sqube.pagade;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Language, home, setup, results, settings and rules. The game itself is in GameScreen. */
public final class MainActivity extends Activity {
    private static final int[][] SEATS = {{0, 2}, {0, 1, 2}, {0, 1, 2, 3}};
    private FrameLayout root;
    private Store store;
    private Sfx sfx;
    private GameScreen table;
    private Dialog dialog;
    private boolean atHome, foreground;
    private Object back; // the callback Android 13 and later use instead of onBackPressed
    private Support earlier, current;

    // Choices on the setup screen, kept so "Play again" can reuse them.
    private boolean againstBots;
    private boolean teams;
    private int players = 2, level = Bot.NORMAL, gameId;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new Store(this);
        sfx = new Sfx(this);
        root = new FrameLayout(this);
        root.setBackground(new Backdrop(this));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams p = getWindow().getAttributes();
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(p);
        }
        gameId = store.lastGame;
        Lang.use(this, store.language >= 0 ? store.language : Lang.fromPhone());
        if (store.language < 0) showLanguages(); else showHome();
        finishPayment();
    }

    /** A payment that finished after the app was closed. */
    private void finishPayment() {
        earlier = Support.finishEarlier(this, new Support.Listener() {
            @Override public void onChanged() {}
            @Override public void onEvent(Support.Event e) {
                if (e != Support.Event.THANKS) return;
                Toast.makeText(MainActivity.this, Lang.get("s_thanks"), Toast.LENGTH_LONG).show();
                if (atHome) showHome();
            }
        });
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) fullScreen(getWindow());
    }

    /** Hides the status and navigation bars. A swipe from the edge shows them briefly. */
    @SuppressWarnings("deprecation")
    private static void fullScreen(Window w) {
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController c = w.getDecorView().getWindowInsetsController();
            if (c == null) return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsets.Type.systemBars());
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        foreground = true;
        if (table != null && dialog == null) table.resume();
    }

    @Override protected void onPause() {
        foreground = false;
        if (table != null) table.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (dialog != null) dialog.dismiss();
        if (earlier != null) earlier.close();
        if (current != null) current.close();
        sfx.release();
        super.onDestroy();
    }

    /** Up to Android 12. Newer versions use catchBack. */
    @android.annotation.SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (atHome) super.onBackPressed();
        else showHome(); // A running game is already saved.
    }

    /** Leaves the Back button to Android on the home page, so it can close the app with its own animation. */
    private void catchBack(boolean wanted) {
        if (Build.VERSION.SDK_INT < 33 || wanted == (back != null)) return;
        if (wanted) {
            OnBackInvokedCallback c = this::showHome;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, c);
            back = c;
        } else {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) back);
            back = null;
        }
    }

    private void show(View screen, boolean home) {
        if (current != null) current.close();
        current = null;
        if (table != null) table.pause();
        table = null;
        atHome = home;
        catchBack(!home);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        View focus = getCurrentFocus();
        if (focus != null) {
            ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
        root.requestApplyInsets();
        root.removeAllViews();
        root.addView(screen, new FrameLayout.LayoutParams(-1, -1));
        screen.setAlpha(0);
        screen.animate().alpha(1).setDuration(160);
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    /** A scrolling page whose content stays a comfortable width on tablets. */
    private View page(LinearLayout content) {
        content.setPadding(dp(20), dp(12), dp(20), dp(20));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        FrameLayout frame = new FrameLayout(this);
        int width = Math.min(getResources().getDisplayMetrics().widthPixels, dp(480));
        frame.addView(content, new FrameLayout.LayoutParams(width, -1, Gravity.CENTER_HORIZONTAL));
        scroll.addView(frame);
        return scroll;
    }

    private View bar(String title, boolean settings) {
        LinearLayout bar = Ui.row(this);
        bar.addView(new IconView(this, IconView.BACK, Lang.get("back"), this::showHome), dp(48), dp(48));
        TextView t = Ui.text(this, title, 24, Ui.TEXT, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        Ui.fit(t, 14, 24);
        t.setPadding(dp(14), 0, dp(14), 0);
        bar.addView(t, new LinearLayout.LayoutParams(0, dp(48), 1));
        if (settings) bar.addView(new IconView(this, IconView.SETTINGS, Lang.get("settings"), this::showSettings), dp(48), dp(48));
        return bar;
    }

    // ---- Language ----

    private void showLanguages() {
        LinearLayout c = Ui.column(this);
        TextView title = Ui.text(this, Lang.get("language"), 30, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        c.addView(Ui.space(this, 1));
        c.addView(title);
        LinearLayout row = null;
        int chosen = store.language >= 0 ? store.language : Lang.current;
        for (int i = 0; i < Lang.CODES.length; i++) {
            if (i % 2 == 0) {
                row = Ui.row(this);
                c.addView(row, Ui.wide(this, 10));
            }
            int index = i;
            boolean on = i == chosen;
            TextView t = Ui.text(this, Lang.NAMES[i], 22, on ? Ui.INK : Ui.TEXT, true);
            t.setTypeface(Ui.font(this, true, i));
            t.setGravity(Gravity.CENTER);
            t.setSelected(on);
            t.setBackground(Ui.box(this, on ? Ui.GOLD : Ui.PANEL, 16));
            Ui.click(t, () -> {
                store.language = index;
                store.saveSettings();
                Lang.use(this, index);
                showHome();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(62), 1);
            if (i % 2 == 1) p.leftMargin = dp(10);
            row.addView(t, p);
        }
        if (Lang.CODES.length % 2 == 1) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(62), 1);
            p.leftMargin = dp(10);
            row.addView(new View(this), p);
        }
        c.addView(Ui.space(this, 1));
        show(page(c), false);
    }

    // ---- Home ----

    private void showHome() {
        LinearLayout c = Ui.column(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setClipChildren(false);
        c.addView(Ui.space(this, 1));
        TextView title = Ui.text(this, Lang.get("app"), 60, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        c.addView(title);
        BoardView board = new BoardView(this, false);
        board.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        Engine scene = new Engine(Rules.MYSURU, new int[] {1, 1, 1, 1}, false, 0, 0);
        int[][] places = {{3, 20, 20, 60}, {5, 12, 30, 47}, {2, 9, 9, 66}, {6, 14, 38, 55}};
        for (int i = 0; i < 4; i++) scene.pos[i] = places[i];
        board.sync(scene, new String[] {"", "", "", ""});
        // Everything else on this page needs about 530dp of height.
        int side = Math.min(getResources().getDisplayMetrics().widthPixels - dp(40),
            getResources().getDisplayMetrics().heightPixels - dp(550));
        side = Math.max(dp(180), Math.min(side, dp(440)));
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(side, side);
        at.setMargins(0, dp(6), 0, dp(20));
        c.addView(board, at);
        Engine saved = store.loadGame();
        if (saved != null) {
            c.addView(Ui.button(this, Lang.get("continue"), Ui.GOLD, () -> play(saved)), Ui.wide(this, 0));
        }
        c.addView(Ui.button(this, Lang.get("vs_computer"), Ui.COLORS[0], () -> showSetup(true)), Ui.wide(this, 10));
        c.addView(Ui.button(this, Lang.get("with_friends"), Ui.COLORS[1], () -> showSetup(false)), Ui.wide(this, 10));
        LinearLayout links = Ui.row(this);
        links.addView(link(Lang.get("how_to_play"), () -> showRules(gameId)), new LinearLayout.LayoutParams(0, dp(52), 1));
        links.addView(link(Lang.NAMES[Lang.current], this::showLanguages), new LinearLayout.LayoutParams(0, dp(52), 1));
        links.addView(link(Lang.get("settings"), this::showSettings), new LinearLayout.LayoutParams(0, dp(52), 1));
        c.addView(links, Ui.wide(this, 10));
        credits(c, String.format(Lang.get("developed_by"), "Sqube Groups"), String.format(Lang.get("contributor"), "Shreenidhi H D"));
        c.addView(Ui.space(this, 1));
        show(page(c), true);
    }

    /** Who made the game, shown at the bottom of the home page. */
    private void credits(LinearLayout c, String developer, String contributor) {
        if (Support.isSupporter(this)) {
            TextView star = Ui.text(this, "★ " + Lang.get("supporter"), 15, Ui.GOLD, false);
            star.setGravity(Gravity.CENTER);
            c.addView(star, Ui.wide(this, 8));
        }
        TextView made = Ui.text(this, developer, 15, Ui.GOLD, true);
        made.setGravity(Gravity.CENTER);
        c.addView(made, Ui.wide(this, 8));
        TextView by = Ui.text(this, contributor, 14, Ui.SOFT, false);
        by.setGravity(Gravity.CENTER);
        c.addView(by, Ui.wide(this, 0));
    }

    private TextView link(String label, Runnable action) {
        TextView t = Ui.text(this, label, 17, Ui.SOFT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4), 0, dp(4), 0);
        Ui.fit(t, 9, 17);
        t.setMaxLines(label.contains(" ") ? 2 : 1);
        Ui.click(t, action);
        return t;
    }

    // ---- Setup ----

    private void showSetup(boolean bots) {
        againstBots = bots;
        LinearLayout c = Ui.column(this);
        c.addView(bar(Lang.get(bots ? "vs_computer" : "with_friends"), false));
        LinearLayout games = Ui.column(this);
        fillGames(games);
        c.addView(games, Ui.wide(this, 6));
        LinearLayout people = Ui.column(this);
        String[] names = store.loadNames();
        heading(c, Lang.get("players"));
        c.addView(Ui.choice(this, new String[] {"2", "3", "4", "2 vs 2"}, teams ? 3 : players - 2, i -> {
            teams = i == 3;
            players = teams ? 4 : i + 2;
            if (!bots) fillNames(people, names);
        }), Ui.wide(this, 6));
        if (bots) {
            heading(c, Lang.get("level"));
            c.addView(Ui.choice(this, new String[] {Lang.get("easy"), Lang.get("normal"), Lang.get("hard")}, level, i -> level = i), Ui.wide(this, 6));
        } else {
            heading(c, Lang.get("names"));
            fillNames(people, names);
            c.addView(people);
        }
        View gap = Ui.space(this, 1);
        gap.setMinimumHeight(dp(16));
        c.addView(gap);
        if (store.loadGame() != null) {
            TextView warn = Ui.text(this, Lang.get("replaces"), 15, Ui.SOFT, false);
            warn.setGravity(Gravity.CENTER);
            c.addView(warn, Ui.wide(this, 14));
        }
        c.addView(Ui.button(this, Lang.get("start"), Ui.GOLD, () -> {
            if (!bots) {
                for (int i = 0; i < 4; i++) names[i] = Store.clean(names[i]);
                store.saveNames(names);
            }
            start();
        }), Ui.wide(this, 10));
        show(page(c), false);
    }

    /** The four games, each with a one-line description. */
    private void fillGames(LinearLayout list) {
        list.removeAllViews();
        for (int i = 0; i < Rules.COUNT; i++) {
            int index = i;
            boolean on = i == gameId;
            LinearLayout card = Ui.column(this);
            card.setBackground(Ui.box(this, on ? Ui.GOLD : Ui.PANEL, 16));
            card.setPadding(dp(16), dp(9), dp(16), dp(9));
            card.addView(Ui.text(this, Lang.get("g" + i), 19, on ? Ui.INK : Ui.TEXT, true));
            card.addView(Ui.text(this, Lang.get("d" + i), 14, on ? Ui.INK : Ui.SOFT, false));
            card.setSelected(on);
            Ui.click(card, () -> {
                gameId = index;
                store.lastGame = index;
                store.saveSettings();
                fillGames(list);
            });
            list.addView(card, Ui.wide(this, 8));
        }
    }

    private void heading(LinearLayout c, String s) {
        c.addView(Ui.text(this, s, 17, Ui.SOFT, true), Ui.wide(this, 16));
    }

    private void fillNames(LinearLayout people, String[] names) {
        people.removeAllViews();
        for (int color : SEATS[players - 2]) {
            EditText e = new EditText(this);
            e.setText(names[color]);
            e.setHint(Lang.get(Ui.NAME_KEYS[color]));
            e.setHintTextColor(Ui.SOFT);
            e.setTextColor(Ui.TEXT);
            e.setTextSize(18);
            e.setTypeface(Ui.font(this, true));
            e.setSingleLine();
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(Store.NAME_LIMIT)});
            e.setBackground(Ui.box(this, Ui.PANEL, 14));
            e.setPadding(dp(16), dp(10), dp(16), dp(10));
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) {
                    names[color] = s.toString();
                }
            });
            LinearLayout row = Ui.row(this);
            row.addView(dot(color, 28), dp(28), dp(28));
            LinearLayout.LayoutParams p = Ui.share(1);
            p.leftMargin = dp(12);
            row.addView(e, p);
            people.addView(row, Ui.wide(this, 8));
        }
    }

    private View dot(int color, int size) {
        View dot = new View(this);
        android.graphics.drawable.GradientDrawable d = Ui.box(this, Ui.COLORS[color], size / 2f);
        d.setStroke(dp(2), Ui.TEXT);
        dot.setBackground(d);
        return dot;
    }

    private void start() {
        int[] kinds = new int[4];
        for (int seat : SEATS[players - 2]) kinds[seat] = againstBots && seat != 0 ? Engine.BOT : Engine.HUMAN;
        SecureRandom random = new SecureRandom();
        int first;
        do first = random.nextInt(4); while (kinds[first] == Engine.OFF);
        Engine e = new Engine(gameId, kinds, teams, level, first);
        store.saveGame(e);
        play(e);
    }

    // ---- Game and results ----

    private void play(Engine e) {
        // "Play again" after "Continue" should repeat the same kind of game.
        againstBots = false;
        for (int k : e.kind) if (k == Engine.BOT) againstBots = true;
        players = e.players();
        teams = e.teams;
        level = e.level;
        gameId = e.rules.id;
        String[] names = againstBots ? new String[] {Lang.get("you"), "", "", ""} : store.loadNames();
        LinearLayout c = Ui.column(this);
        c.setClipChildren(false);
        View bar = bar(Lang.get("g" + e.rules.id), true);
        bar.setPadding(dp(10), dp(6), dp(10), dp(6));
        c.addView(bar);
        GameScreen game = new GameScreen(this, e, names, store, sfx, result -> showResults(result, names));
        c.addView(game, new LinearLayout.LayoutParams(-1, 0, 1));
        show(c, false);
        table = game;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (foreground) game.resume();
    }

    private void showResults(Engine e, String[] names) {
        LinearLayout c = Ui.column(this);
        c.addView(Ui.space(this, 1));
        int winner = e.order[0];
        boolean me = againstBots && (winner == 0 || (e.teams && winner == 2));
        String who = Store.shown(names, winner) + (e.teams ? " + " + Store.shown(names, e.order[1]) : "");
        TextView title = Ui.text(this, me ? Lang.get("you_win") : String.format(Lang.get("winner"), who), 36, Ui.GOLD, true);
        title.setGravity(Gravity.CENTER);
        c.addView(title, Ui.wide(this, 0));
        c.addView(new View(this), 0, dp(20));
        for (int i = 0; i < 4 && e.order[i] >= 0; i++) {
            int color = e.order[i], place = e.teams ? i / 2 + 1 : i + 1;
            LinearLayout row = Ui.row(this);
            row.setPadding(dp(18), dp(14), dp(18), dp(14));
            row.setBackground(Ui.box(this, place == 1 ? Ui.darker(Ui.COLORS[1], .7f) : Ui.PANEL, 18));
            row.addView(Ui.text(this, String.valueOf(place), 24, Ui.TEXT, true), dp(34), -2);
            row.addView(dot(color, 20), dp(20), dp(20));
            TextView name = Ui.text(this, Store.shown(names, color), 20, Ui.TEXT, true);
            name.setPadding(dp(12), 0, dp(12), 0);
            row.addView(name, Ui.share(1));
            row.addView(Ui.text(this, e.homeCount(color) + "/4", 18, Ui.SOFT, true));
            c.addView(row, Ui.wide(this, 8));
        }
        c.addView(Ui.space(this, 1));
        c.addView(Ui.button(this, Lang.get("play_again"), Ui.GOLD, this::start), Ui.wide(this, 28));
        c.addView(link(Lang.get("home_page"), this::showHome), new LinearLayout.LayoutParams(-1, dp(52)));
        FrameLayout party = new FrameLayout(this);
        party.addView(new ConfettiView(this));
        party.addView(page(c));
        show(party, false);
    }

    // ---- Dialogs ----

    private void open(String title, LinearLayout body, String close) {
        if (dialog != null) return;
        if (table != null) table.pause();
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.box(this, Ui.PANEL, 24));
        box.setPadding(dp(22), dp(22), dp(22), dp(22));
        box.addView(Ui.text(this, title, 26, Ui.TEXT, true));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        LinearLayout.LayoutParams fit = new LinearLayout.LayoutParams(-1, -2, 1);
        fit.topMargin = dp(10);
        box.addView(scroll, fit);
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        box.addView(Ui.button(this, close, Ui.GOLD, d::dismiss), Ui.wide(this, 18));
        d.setContentView(box);
        d.setOnDismissListener(x -> {
            dialog = null;
            if (table != null && foreground) table.resume();
        });
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        dialog = d;
        d.show();
        fullScreen(w);
        w.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(440)), -2);
    }

    private interface Change { void to(boolean on); }

    private void showSettings() {
        LinearLayout b = Ui.column(this);
        b.addView(toggle(Lang.get("sound"), store.sound, v -> store.sound = v));
        b.addView(toggle(Lang.get("vibration"), store.vibrate, v -> store.vibrate = v));
        b.addView(toggle(Lang.get("fast"), store.fast, v -> store.fast = v));
        b.addView(toggle(Lang.get("auto"), store.autoMove, v -> store.autoMove = v));
        if (table == null) { // these leave the page, so not in the middle of a game
            if (Support.ON) b.addView(leave(Lang.get("support"), this::showSupport), Ui.wide(this, 10));
            b.addView(leave(Lang.get("privacy"), this::showPrivacy), Ui.wide(this, 10));
        }
        open(Lang.get("settings"), b, Lang.get("done"));
    }

    /** A row in Settings that closes it and opens something else. */
    private View leave(String label, Runnable to) {
        TextView t = Ui.text(this, label, 18, Ui.TEXT, true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(54));
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        t.setBackground(Ui.box(this, Ui.BACK, 14));
        Ui.click(t, () -> {
            dialog.dismiss();
            root.post(to);
        });
        return t;
    }

    private void showSupport() {
        LinearLayout c = Ui.column(this);
        c.addView(bar(Lang.get("support"), false));
        SupportScreen s = new SupportScreen(this, Lang::get);
        c.addView(s);
        show(page(c), false);
        current = s.support;
    }

    private void showPrivacy() {
        LinearLayout b = Ui.column(this);
        try (InputStream in = getAssets().open("privacy.txt")) {
            byte[] all = new byte[in.available()];
            int n = 0;
            for (int k; n < all.length && (k = in.read(all, n, all.length - n)) > 0; ) n += k;
            b.addView(Ui.text(this, new String(all, 0, n, StandardCharsets.UTF_8), 16, Ui.TEXT, false));
        } catch (IOException e) {
            throw new IllegalStateException("missing privacy text", e);
        }
        open(Lang.get("privacy"), b, Lang.get("done"));
    }

    private View toggle(String label, boolean start, Change change) {
        LinearLayout row = Ui.row(this);
        row.setMinimumHeight(dp(60));
        row.addView(Ui.text(this, label, 19, Ui.TEXT, false), Ui.share(1));
        FrameLayout track = new FrameLayout(this);
        track.setPadding(dp(4), dp(4), dp(4), dp(4));
        View knob = new View(this);
        knob.setBackground(Ui.box(this, Ui.TEXT, 12));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(24), dp(24));
        track.addView(knob, at);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(54), dp(32));
        size.leftMargin = dp(12);
        row.addView(track, size);
        boolean[] on = {start};
        Runnable paint = () -> {
            track.setBackground(Ui.box(this, on[0] ? Ui.COLORS[1] : Ui.LINE, 16));
            at.gravity = on[0] ? Gravity.END : Gravity.START;
            knob.setLayoutParams(at);
        };
        paint.run();
        row.setFocusable(true);
        row.setContentDescription(label);
        row.setOnClickListener(v -> {
            on[0] = !on[0];
            paint.run();
            change.to(on[0]);
            store.saveSettings();
        });
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(on[0]);
            }
        });
        return row;
    }

    private void showRules(int id) {
        LinearLayout b = Ui.column(this);
        Rules r = Rules.of(id);
        java.util.List<String> keys = new java.util.ArrayList<>();
        keys.add("r_goal");
        keys.add(r.sticks ? "r_sticks" : id == Rules.PACHISI ? "r_cowrie6" : "r_cowrie4");
        if (id == Rules.MYSURU) keys.add("r_mysuru");
        if (id == Rules.SAADA) keys.add("r_saada");
        keys.add("r_cut");
        if (r.pairs) keys.add("r_pair");
        if (id != Rules.MYSURU) keys.add("r_safe");
        if (r.extraOnCut) keys.add("r_cut_throw");
        if (r.mustCut) keys.add("r_mustcut");
        keys.add("r_exact");
        keys.add("r_team");
        keys.add("r_history");
        LinearLayout tabs = Ui.column(this);
        for (int i = 0; i < Rules.COUNT; i += 2) {
            LinearLayout row = Ui.row(this);
            for (int k = i; k < i + 2; k++) {
                int index = k;
                TextView t = Ui.text(this, Lang.get("g" + k), 16, k == id ? Ui.INK : Ui.SOFT, true);
                t.setGravity(Gravity.CENTER);
                t.setPadding(dp(6), 0, dp(6), 0);
                t.setBackground(Ui.box(this, k == id ? Ui.GOLD : Ui.BACK, 12));
                t.setSelected(k == id);
                Ui.fit(t, 11, 16);
                Ui.click(t, () -> {
                    if (index == id) return;
                    dialog.dismiss();
                    root.post(() -> showRules(index));
                });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
                if (k > i) p.leftMargin = dp(8);
                row.addView(t, p);
            }
            tabs.addView(row, Ui.wide(this, i == 0 ? 0 : 8));
        }
        b.addView(tabs);
        for (String k : keys) b.addView(Ui.text(this, Lang.get(k), 16, k.equals("r_history") ? Ui.SOFT : Ui.TEXT, false), Ui.wide(this, 12));
        open(Lang.get("how_to_play"), b, Lang.get("done"));
    }
}
