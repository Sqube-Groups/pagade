package app.pagade.offline;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.security.SecureRandom;
import java.util.List;

/** The table: board, message line, tray and the turn loop. */
final class GameScreen extends ViewGroup {
    interface Ended { void show(Engine result); }

    private final Engine game;
    private final Store store;
    private final Sfx sfx;
    private final Ended ended;
    private final SecureRandom random = new SecureRandom();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String[] names;
    private final BoardView board;
    private final ThrowView tray;
    private final TextView status;
    private final LinearLayout options;
    private boolean resumed;

    GameScreen(Context c, Engine game, String[] names, Store store, Sfx sfx, Ended ended) {
        super(c);
        this.game = game;
        this.names = names;
        this.store = store;
        this.sfx = sfx;
        this.ended = ended;
        setClipChildren(false);
        board = new BoardView(c, true);
        board.setContentDescription(Lang.get("g" + game.rules.id));
        board.sync(game, names);
        addView(board);
        status = Ui.text(c, "", 20, Ui.TEXT, true);
        status.setGravity(Gravity.CENTER);
        Ui.fit(status, 12, 20);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(status);
        options = Ui.row(c);
        options.setGravity(Gravity.CENTER);
        addView(options);
        tray = new ThrowView(c);
        tray.setGame(game.rules);
        tray.setOnClickListener(v -> {
            if (resumed && tray.isEnabled()) roll();
        });
        addView(tray);
    }

    private int dp(float v) {
        return Ui.dp(getContext(), v);
    }

    private static int exactly(int size) {
        return MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
    }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h), line = dp(58), least = dp(104);
        board.measure(w, MeasureSpec.makeMeasureSpec(Math.max(1, height - line - least - dp(20)), MeasureSpec.AT_MOST));
        int left = height - board.getMeasuredHeight() - line - dp(20);
        tray.measure(exactly(Math.min(width - dp(24), dp(440))), exactly(Math.max(1, Math.min(left, dp(180)))));
        status.measure(exactly(width - dp(24)), exactly(line));
        options.measure(exactly(width), exactly(line));
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l, bw = board.getMeasuredWidth(), bh = board.getMeasuredHeight(), line = status.getMeasuredHeight();
        int spare = b - t - bh - line - tray.getMeasuredHeight() - dp(12);
        int y = Math.max(0, spare / 2);
        board.layout((width - bw) / 2, y, (width + bw) / 2, y + bh);
        y += bh + dp(4);
        status.layout(dp(12), y, width - dp(12), y + line);
        options.layout(0, y, width, y + line);
        y += line + dp(4);
        int tw = tray.getMeasuredWidth();
        tray.layout((width - tw) / 2, y, (width + tw) / 2, y + tray.getMeasuredHeight());
    }

    // ---- Turn loop ----

    void resume() {
        if (resumed) return;
        resumed = true;
        board.sync(game, names);
        tray.setReady(false);
        if (game.over) {
            ended.show(game);
        } else if (!game.waiting()) {
            // The throw was saved before the app closed, so it cannot be thrown again.
            refresh();
            tray.show(game.dice[0], game.dice[1]);
            choose();
        } else {
            next();
        }
    }

    void pause() {
        resumed = false;
        handler.removeCallbacksAndMessages(null);
        board.cancel();
        tray.cancel();
        hideOptions();
    }

    private void later(long delay, Runnable r) {
        handler.postDelayed(r, store.fast ? delay / 2 : delay);
    }

    private boolean isBot() {
        return game.kind[game.turn] == Engine.BOT;
    }

    private void say(String key) {
        status.setText(key.isEmpty() ? " " : Lang.get(key));
    }

    private void refresh() {
        board.setActive(game.over ? -1 : game.turn);
        tray.setPlayer(game.turn);
    }

    private void next() {
        refresh();
        if (game.over) {
            sound(Sfx.WIN);
            later(900, () -> ended.show(game));
        } else if (isBot()) {
            status.setText(Store.shown(names, game.turn));
            later(450, this::roll);
        } else {
            say("tap_throw");
            tray.setReady(true);
        }
    }

    private void roll() {
        int[][] all = game.rules.throwsList();
        int[] t = all[random.nextInt(all.length)];
        Engine.Result result = game.roll(t[0], t[1]);
        store.saveGame(game);
        sound(Sfx.DICE);
        buzz(HapticFeedbackConstants.VIRTUAL_KEY);
        say("");
        tray.roll(t[0], t[1], store.fast, () -> {
            board.setCount(t[1] > 0 ? t[0] + "+" + t[1] : String.valueOf(t[0]));
            if (result == Engine.Result.CHOOSE) {
                later(350, this::choose);
                return;
            }
            say(result == Engine.Result.TURN_LOST ? "turn_lost" : result == Engine.Result.NEED_DOUBLE ? "need_double" : "no_move");
            later(1100, () -> {
                board.setCount("");
                next();
            });
        });
    }

    private void showDice() {
        int a = game.dice[0], b = game.dice[1];
        board.setCount(a > 0 && b > 0 ? a + "+" + b : String.valueOf(Math.max(a, b)));
        if (game.rules.sticks) tray.setUsed(a == 0, b == 0);
    }

    private void choose() {
        showDice();
        List<Engine.Move> moves = game.moves();
        if (isBot()) {
            later(300, () -> move(Bot.choose(game, random)));
            return;
        }
        if (moves.size() == 1 && store.autoMove) {
            later(250, () -> move(moves.get(0)));
            return;
        }
        int from = moves.get(0).from;
        boolean same = true;
        for (Engine.Move m : moves) same &= m.from == from;
        pick(moves, same ? moves.get(0).token : -1);
    }

    /** Shows the pawns that can move or, once one is chosen, where it can go. */
    private void pick(List<Engine.Move> moves, int chosen) {
        BoardView.Tap tap = new BoardView.Tap() {
            @Override public void pawn(int token) {
                Engine.Move only = null;
                int found = 0;
                for (Engine.Move m : moves) {
                    if (m.from != game.pos[game.turn][token]) continue;
                    only = m;
                    found++;
                }
                if (found == 1) move(only); else if (found > 1) pick(moves, token);
            }

            @Override public void move(Engine.Move move) {
                GameScreen.this.move(move);
            }
        };
        board.choose(moves, chosen, tap);
        hideOptions();
        if (chosen < 0) {
            say("choose_pawn");
            return;
        }
        // The same choices as buttons, which also tell a pair from a single pawn.
        say("");
        for (Engine.Move m : moves) {
            if (m.from != game.pos[game.turn][chosen]) continue;
            String label = (m.partner >= 0 ? Lang.get("pair") + " " : "") + "+" + m.count;
            TextView b = Ui.text(getContext(), label, 20, Ui.INK, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.box(getContext(), Ui.GOLD, 14));
            b.setPadding(dp(14), 0, dp(14), 0);
            b.setMinWidth(dp(66));
            Ui.fit(b, 12, 20);
            Ui.click(b, () -> move(m));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(48));
            p.setMargins(dp(5), 0, dp(5), 0);
            options.addView(b, p);
        }
    }

    private void hideOptions() {
        options.removeAllViews();
    }

    private void move(Engine.Move m) {
        hideOptions();
        int who = game.turn;
        game.play(m);
        store.saveGame(game);
        say("");
        board.animate(m, store.fast, () -> sound(Sfx.STEP), () -> {
            sound(Sfx.CAPTURE);
            buzz(HapticFeedbackConstants.LONG_PRESS);
            say("cut");
        }, () -> {
            long wait = m.cut.isEmpty() ? 150 : 700;
            if (m.to == game.rules.home && !game.over) {
                sound(Sfx.HOME);
                say("home_in");
                wait = 800;
            }
            later(wait, () -> {
                if (!game.over && !game.waiting()) {
                    choose();
                } else if (!game.over && game.turn == who) {
                    say("throw_again");
                    later(500, this::next);
                } else {
                    next();
                }
            });
        });
    }

    private void sound(int id) {
        if (store.sound) sfx.play(id);
    }

    private void buzz(int kind) {
        if (store.vibrate) performHapticFeedback(kind);
    }
}
