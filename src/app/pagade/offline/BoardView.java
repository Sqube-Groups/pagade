package app.pagade.offline;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.LinearInterpolator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Draws the cloth board, seats and pawns, animates moves and reports taps. */
final class BoardView extends View {
    interface Tap {
        void pawn(int token);
        void move(Engine.Move move);
    }

    private static final int CLOTH = 0xFF8C1C2E, CLOTH_DARK = 0xFF641020, IVORY = 0xFFFFF1D6, SHADE = 0xFFF3DDB4, THREAD = 0xFF9A5B3C;
    private static final int[][] INNER = {{1, 3}, {1, 2}, {1, 1}, {2, 1}, {3, 1}, {3, 2}, {3, 3}, {2, 3}};
    private static final float STRIP = 1.3f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Rect bounds = new Rect();
    private final Path path = new Path(), body = new Path();
    private final int[][] shown = new int[4][4];
    private final float[][] x = new float[4][4], y = new float[4][4], size = new float[4][4];
    private final boolean showSeats;
    private Engine game;
    private Rules rules = Rules.of(0);
    private String[] names = new String[4];
    private List<Engine.Move> moves = new ArrayList<>();
    private int active = -1, chosen = -1, front = -1;
    private String count = "";
    private long countAt, rippleAt;
    private float rippleX, rippleY, unit;
    private int rippleColor;
    private boolean rippleBig;
    private ValueAnimator running;
    /** The cloth never changes during a game, so it is drawn once. */
    private Bitmap cloth;
    private Tap tap;

    BoardView(Context c, boolean showSeats) {
        super(c);
        this.showSeats = showSeats;
        // A turned wooden pawn, one unit wide, standing on the origin.
        body.moveTo(-.36f, 0);
        body.cubicTo(-.4f, -.16f, -.3f, -.2f, -.24f, -.27f);
        body.cubicTo(-.17f, -.4f, -.16f, -.5f, -.13f, -.6f);
        body.lineTo(.13f, -.6f);
        body.cubicTo(.16f, -.5f, .17f, -.4f, .24f, -.27f);
        body.cubicTo(.3f, -.2f, .4f, -.16f, .36f, 0);
        body.cubicTo(.2f, .1f, -.2f, .1f, -.36f, 0);
        body.close();
    }

    void sync(Engine e, String[] names) {
        cancel();
        game = e;
        this.names = names;
        if (rules != e.rules) {
            rules = e.rules;
            cloth = null;
            requestLayout();
        }
        for (int c = 0; c < 4; c++) System.arraycopy(e.pos[c], 0, shown[c], 0, 4);
        settle();
    }

    void setActive(int color) {
        active = color;
        invalidate();
    }

    void setCount(String s) {
        count = s;
        countAt = SystemClock.uptimeMillis();
        invalidate();
    }

    void choose(List<Engine.Move> moves, int chosen, Tap tap) {
        this.moves = moves;
        this.chosen = chosen;
        this.tap = tap;
        invalidate();
    }

    void stopChoosing() {
        moves = new ArrayList<>();
        chosen = -1;
        tap = null;
        invalidate();
    }

    void cancel() {
        stopChoosing();
        count = "";
        front = -1;
        if (running != null) {
            running.removeAllListeners();
            running.cancel();
            running = null;
        }
    }

    // ---- Geometry, in units of one square ----

    private int cells() {
        return rules.cross ? 19 : 5;
    }

    private float offset() {
        return rules.cross || !showSeats ? 0 : STRIP;
    }

    /** Empty edge around the cross, so its border is not cut off. */
    private float margin() {
        return rules.cross ? .22f : .04f;
    }

    private float pawn() {
        return rules.cross ? 1.12f : .56f;
    }

    /** Quarter turns anticlockwise about the middle of the board. */
    private float[] turn(int times, float px, float py) {
        float mid = cells() / 2f, dx = px - mid, dy = py - mid;
        for (int i = 0; i < times; i++) {
            float old = dx;
            dx = dy;
            dy = -old;
        }
        return new float[] {mid + dx, mid + dy + offset()};
    }

    private float[] centre(int square) {
        if (!rules.cross) {
            if (square >= 16) return new float[] {INNER[square - 16][0] + .5f, INNER[square - 16][1] + .5f + offset()};
            int k = square % 4;
            return turn(square / 4, k == 0 ? 2.5f : k == 1 ? 3.5f : 4.5f, k == 3 ? 3.5f : 4.5f);
        }
        if (square >= Rules.PRIVATE) return turn((square - Rules.PRIVATE) / 7, 9.5f, 11.5f + (square - Rules.PRIVATE) % 7);
        int k = square % 17;
        if (k == 0) return turn(square / 17, 9.5f, 18.5f);
        return k < 9 ? turn(square / 17, 10.5f, 19.5f - k) : turn(square / 17, 2.5f + k, 10.5f);
    }

    /** Top left corner of a player's seat. Seats fill the empty corners of the cross. */
    private float[] seat(int c) {
        if (!rules.cross) return new float[] {c * 1.25f + .04f, .06f};
        return new float[] {c == 0 || c == 3 ? .25f : 11.35f, c == 0 || c == 1 ? 11.35f : .25f};
    }

    private float[] place(int c, int p, int token) {
        if (p == Engine.YARD) {
            float[] s = seat(c);
            return new float[] {s[0] + 1.3f + token * 1.6f, s[1] + 6.2f};
        }
        if (p == rules.home) {
            float gap = rules.cross ? .46f : .155f;
            return turn(c, cells() / 2f + (token - 1.5f) * gap, cells() / 2f + (rules.cross ? 1.02f : .33f));
        }
        return centre(rules.square(c, p));
    }

    private void settle() {
        if (game == null) return;
        for (int c = 0; c < 4; c++) {
            for (int t = 0; t < 4; t++) {
                int p = shown[c][t], square = rules.square(c, p);
                float[] at = place(c, p, t);
                float scale = p == rules.home ? .62f : 1, dx = 0, dy = 0;
                if (square >= 0) {
                    int n = 0, index = 0;
                    for (int d = 0; d < 4; d++) {
                        for (int u = 0; u < 4; u++) {
                            if (game.kind[d] == Engine.OFF || rules.square(d, shown[d][u]) != square) continue;
                            if (d == c && u == t) index = n;
                            n++;
                        }
                    }
                    if (n > 1) {
                        int across = n <= 4 ? 2 : n <= 9 ? 3 : 4, down = (n + across - 1) / across;
                        float room = rules.cross ? .95f : .9f;
                        scale = across == 2 ? .74f : across == 3 ? .54f : .42f;
                        dx = (index % across - (across - 1) / 2f) * room / across;
                        dy = (index / across - (down - 1) / 2f) * room * .8f / across;
                    }
                }
                x[c][t] = at[0] + dx;
                y[c][t] = at[1] + dy;
                size[c][t] = scale;
            }
        }
        invalidate();
    }

    // ---- Animation ----

    void animate(Engine.Move m, boolean fast, Runnable onStep, Runnable onCut, Runnable end) {
        stopChoosing();
        front = m.color * 4 + m.token;
        int hops = m.steps.length;
        float sx = x[m.color][m.token], sy = y[m.color][m.token];
        size[m.color][m.token] = 1;
        int[] landed = {0};
        long each = Math.min(fast ? 85 : 150, (fast ? 900 : 1700) / hops);
        play(hops, hops * each, v -> {
            int i = Math.min((int) v, hops - 1);
            float f = v - i;
            float[] a = i == 0 ? new float[] {sx, sy} : place(m.color, m.steps[i - 1], m.token);
            float[] b = place(m.color, m.steps[i], m.token);
            float px = a[0] + (b[0] - a[0]) * f;
            float py = a[1] + (b[1] - a[1]) * f - (float) Math.sin(Math.PI * f) * .4f * pawn();
            x[m.color][m.token] = px;
            y[m.color][m.token] = py;
            if (m.partner >= 0) {
                x[m.color][m.partner] = px + .3f * pawn();
                y[m.color][m.partner] = py + .1f * pawn();
            }
            if ((int) v > landed[0]) {
                landed[0] = (int) v;
                if (hops > 1) setCount(landed[0] == hops ? "" : String.valueOf(hops - landed[0]));
                ripple(m.color, b[0], b[1], false);
                onStep.run();
            }
        }, () -> {
            shown[m.color][m.token] = m.to;
            if (m.partner >= 0) shown[m.color][m.partner] = m.to;
            setCount("");
            if (m.cut.isEmpty()) {
                front = -1;
                settle();
                end.run();
                return;
            }
            ripple(m.color, x[m.color][m.token], y[m.color][m.token], true);
            onCut.run();
            float[][] from = new float[m.cut.size()][];
            for (int i = 0; i < from.length; i++) {
                int[] k = m.cut.get(i);
                from[i] = new float[] {x[k[0]][k[1]], y[k[0]][k[1]]};
            }
            play(1, fast ? 300 : 550, v -> {
                float ease = v * v * (3 - 2 * v);
                for (int i = 0; i < from.length; i++) {
                    int[] k = m.cut.get(i);
                    float[] to = place(k[0], rules.cutTo, k[1]);
                    x[k[0]][k[1]] = from[i][0] + (to[0] - from[i][0]) * ease;
                    y[k[0]][k[1]] = from[i][1] + (to[1] - from[i][1]) * ease - (float) Math.sin(Math.PI * v) * pawn();
                }
            }, () -> {
                for (int[] k : m.cut) shown[k[0]][k[1]] = rules.cutTo;
                front = -1;
                settle();
                end.run();
            });
        });
    }

    private interface Frame { void at(float value); }

    private void play(float to, long duration, Frame frame, Runnable end) {
        ValueAnimator a = ValueAnimator.ofFloat(0, to);
        a.setDuration(duration);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(v -> {
            frame.at((float) v.getAnimatedValue());
            invalidate();
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) {
                running = null;
                end.run();
            }
        });
        running = a;
        a.start();
    }

    private void ripple(int color, float atX, float atY, boolean big) {
        rippleColor = color;
        rippleX = atX;
        rippleY = atY;
        rippleBig = big;
        rippleAt = SystemClock.uptimeMillis();
    }

    // ---- Input ----

    private boolean movable(int token) {
        for (Engine.Move m : moves) if (m.token == token || (m.from == shown[m.color][token] && m.from != rules.home)) return true;
        return false;
    }

    private boolean isChosen(int token) {
        return chosen >= 0 && shown[active][token] == shown[active][chosen];
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (tap == null) return false;
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float ex = e.getX() / unit - margin(), ey = e.getY() / unit - margin(), reach = rules.cross ? 1.7f : .75f;
        Engine.Move target = null;
        int token = -1;
        float nearest = reach;
        for (Engine.Move m : moves) {
            if (chosen < 0 || m.from != shown[active][chosen]) continue;
            float[] at = place(m.color, m.to, m.token);
            float d = (float) Math.hypot(ex - at[0], ey - at[1]);
            if (d < nearest) {
                nearest = d;
                target = m;
            }
        }
        for (int t = 0; t < 4; t++) {
            if (!movable(t)) continue;
            float d = (float) Math.hypot(ex - x[active][t], ey - y[active][t] + .35f * pawn());
            if (d < nearest) {
                nearest = d;
                target = null;
                token = t;
            }
        }
        performClick();
        if (target != null) tap.move(target);
        else if (token >= 0) tap.pawn(token);
        return true;
    }

    @Override public boolean performClick() {
        return super.performClick();
    }

    /** Lets screen readers list and make every legal move. */
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        for (int i = 0; i < moves.size(); i++) {
            Engine.Move m = moves.get(i);
            String label = (m.partner >= 0 ? Lang.get("pair") + " " : "") + (m.token + 1) + ": +" + m.count
                + (m.to == rules.home ? ", " + Lang.get("home_in") : "");
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(0x01000001 + i, label));
        }
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        int i = action - 0x01000001;
        if (tap != null && i >= 0 && i < moves.size()) {
            tap.move(moves.get(i));
            return true;
        }
        return super.performAccessibilityAction(action, args);
    }

    // ---- Drawing ----

    @Override protected void onMeasure(int w, int h) {
        float across = cells() + 2 * margin(), tall = (across + offset()) / across;
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        if (MeasureSpec.getMode(h) != MeasureSpec.UNSPECIFIED) width = Math.min(width, (int) (height / tall));
        setMeasuredDimension(width, Math.round(width * tall));
    }

    @Override protected void onDraw(Canvas canvas) {
        if (game == null) return;
        if (cloth == null || cloth.getWidth() != getWidth() || cloth.getHeight() != getHeight()) {
            unit = getWidth() / (cells() + 2 * margin());
            cloth = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(cloth);
            c.scale(unit, unit);
            c.translate(margin(), margin());
            if (rules.cross) drawCross(c); else drawSquare(c);
        }
        canvas.drawBitmap(cloth, 0, 0, null);
        canvas.save();
        canvas.scale(unit, unit);
        canvas.translate(margin(), margin());
        if (showSeats) for (int c = 0; c < 4; c++) if (game.kind[c] != Engine.OFF) drawSeat(canvas, c);
        boolean moving = drawRipple(canvas);
        drawTargets(canvas);
        drawPawns(canvas);
        moving |= drawCount(canvas);
        canvas.restore();
        if (tap != null || moving) postInvalidateOnAnimation();
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void stroke(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
    }

    private void round(Canvas canvas, float l, float t, float r, float b, float radius) {
        rect.set(l, t, r, b);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    private void drawCross(Canvas canvas) {
        path.reset();
        path.addRoundRect(7.8f, -.14f, 11.2f, 19.14f, .5f, .5f, Path.Direction.CW);
        body(canvas, path);
        path.reset();
        path.addRoundRect(-.14f, 7.8f, 19.14f, 11.2f, .5f, .5f, Path.Direction.CW);
        body(canvas, path);
        fill(CLOTH);
        canvas.drawRect(7.85f, 7.85f, 11.15f, 11.15f, paint);
        for (int s = 0; s < 68; s++) cell(canvas, centre(s), s % 2 == 0 ? IVORY : SHADE, rules.isSafe(s), 0);
        for (int c = 0; c < 4; c++) {
            for (int k = 0; k < 7; k++) cell(canvas, centre(Rules.PRIVATE + c * 7 + k), Ui.COLORS[c], false, 1);
        }
        medallion(canvas, 9.5f, 9.5f, 1.42f);
    }

    /** Cloth with a gold zari border and a line of stitches. */
    private void body(Canvas canvas, Path shape) {
        fill(CLOTH);
        canvas.drawPath(shape, paint);
        stroke(Ui.GOLD, .1f);
        canvas.drawPath(shape, paint);
    }

    private void drawSquare(Canvas canvas) {
        float top = offset();
        fill(CLOTH);
        round(canvas, .02f, top + .02f, 4.98f, top + 4.98f, .16f);
        stroke(Ui.GOLD, .035f);
        round(canvas, .04f, top + .04f, 4.96f, top + 4.96f, .15f);
        canvas.save();
        canvas.translate(2.5f, top + 2.5f);
        canvas.scale(.965f, .965f);
        canvas.translate(-2.5f, -top - 2.5f);
        for (int s = 0; s < 24; s++) {
            boolean seat = s < 16 && s % 4 == 0;
            cell(canvas, centre(s), seat ? blend(Ui.COLORS[s / 4], IVORY, .55f) : s < 16 ? IVORY : SHADE, seat, 0);
        }
        medallion(canvas, 2.5f, top + 2.5f, .46f);
        canvas.restore();
    }

    private static int blend(int a, int b, float f) {
        int r = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            r = r << 8 | Math.round((a >> shift & 255) * (1 - f) + (b >> shift & 255) * f);
        }
        return r;
    }

    private void cell(Canvas canvas, float[] at, int color, boolean cross, int stitched) {
        fill(color);
        round(canvas, at[0] - .46f, at[1] - .46f, at[0] + .46f, at[1] + .46f, .1f);
        stroke(stitched == 1 ? 0x80FFF1D6 : THREAD, .035f);
        round(canvas, at[0] - .39f, at[1] - .39f, at[0] + .39f, at[1] + .39f, .06f);
        if (!cross) return;
        stroke(CLOTH, .085f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(at[0] - .28f, at[1] - .28f, at[0] + .28f, at[1] + .28f, paint);
        canvas.drawLine(at[0] + .28f, at[1] - .28f, at[0] - .28f, at[1] + .28f, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
    }

    /** The home in the middle, drawn like a rangoli lotus. */
    private void medallion(Canvas canvas, float mx, float my, float r) {
        fill(CLOTH_DARK);
        round(canvas, mx - r, my - r, mx + r, my + r, r * .16f);
        stroke(Ui.GOLD, r * .05f);
        round(canvas, mx - r * .93f, my - r * .93f, mx + r * .93f, my + r * .93f, r * .12f);
        canvas.save();
        canvas.translate(mx, my);
        canvas.scale(r, r);
        for (int ring = 0; ring < 2; ring++) {
            for (int i = 0; i < 8; i++) {
                float far = ring == 0 ? .84f : .58f, wide = ring == 0 ? .2f : .15f;
                path.reset();
                path.moveTo(0, -.12f);
                path.quadTo(wide, -far * .6f, 0, -far);
                path.quadTo(-wide, -far * .6f, 0, -.12f);
                path.close();
                fill(ring == 0 ? CLOTH : Ui.GOLD);
                canvas.drawPath(path, paint);
                stroke(Ui.GOLD, .025f);
                canvas.drawPath(path, paint);
                canvas.rotate(45);
            }
            canvas.rotate(22.5f);
        }
        fill(IVORY);
        canvas.drawCircle(0, 0, .13f, paint);
        canvas.restore();
    }

    private void drawSeat(Canvas canvas, int c) {
        float[] s = seat(c);
        boolean on = c == active, yard = rules.start[0] == Engine.YARD;
        float w = rules.cross ? 7.4f : 1.17f, h = rules.cross ? 7.4f : 1.14f, u = rules.cross ? 1 : .2f;
        fill(on ? Ui.darker(Ui.COLORS[c], .85f) : 0xB3240B0E);
        round(canvas, s[0], s[1], s[0] + w, s[1] + h, u * .7f);
        stroke(on ? Ui.GOLD : Ui.COLORS[c] == Ui.COLORS[2] ? 0xFF77737F : Ui.COLORS[c], (on ? .2f : .1f) * u);
        round(canvas, s[0], s[1], s[0] + w, s[1] + h, u * .7f);
        text(canvas, Store.shown(names, c), s[0] + w / 2, s[1] + (!rules.cross ? .32f : yard ? 1.5f : 2.1f), (rules.cross ? 1.15f : .24f), w * .88f,
            on && c == 3 ? Ui.INK : Ui.TEXT);
        // One gem for each pawn, gold once it is home
        float gy = s[1] + (!rules.cross ? .68f : yard ? 3.35f : 4.2f), gap = u * 1.35f, gx = s[0] + w / 2 - gap * 1.5f;
        boolean locked = rules.mustCut && !game.hasCut[c];
        for (int i = 0; i < 4; i++) {
            path.reset();
            float r = u * .48f, px = gx + i * gap;
            path.moveTo(px, gy - r);
            path.lineTo(px + r, gy);
            path.lineTo(px, gy + r);
            path.lineTo(px - r, gy);
            path.close();
            fill(i < game.homeCount(c) ? Ui.GOLD : 0x59000000);
            canvas.drawPath(path, paint);
            stroke(on && c == 3 ? Ui.INK : Ui.GOLD, u * .08f);
            canvas.drawPath(path, paint);
        }
        if (rules.mustCut) lock(canvas, s[0] + w / 2, s[1] + (!rules.cross ? .95f : yard ? 4.7f : 6), u * (rules.cross ? .85f : .75f), locked, on && c == 3 ? Ui.INK : Ui.TEXT);
    }

    /** Closed until the player has cut a pawn and may go home. */
    private void lock(Canvas canvas, float mx, float my, float s, boolean closed, int color) {
        stroke(color, s * .16f);
        rect.set(mx - s * .28f + (closed ? 0 : s * .5f), my - s * .68f, mx + s * .28f + (closed ? 0 : s * .5f), my - s * .1f);
        canvas.drawArc(rect, 180, 180, false, paint);
        canvas.drawLine(rect.left, rect.centerY(), rect.left, my - s * .1f, paint);
        if (closed) canvas.drawLine(rect.right, rect.centerY(), rect.right, my - s * .1f, paint);
        fill(closed ? color : Ui.GOLD);
        round(canvas, mx - s * .45f, my - s * .15f, mx + s * .45f, my + s * .45f, s * .1f);
    }

    /** Text sizes are given in squares; drawn through a larger scale so small sizes stay sharp. */
    private void text(Canvas canvas, String s, float mx, float my, float height, float room, int color) {
        canvas.save();
        canvas.translate(mx, my);
        canvas.scale(.01f, .01f);
        fill(color);
        paint.setTypeface(Ui.font(getContext(), true));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(height * 100);
        float wide = paint.measureText(s);
        if (wide > room * 100) paint.setTextSize(height * 100 * room * 100 / wide);
        paint.getTextBounds(s, 0, s.length(), bounds);
        canvas.drawText(s, 0, -bounds.exactCenterY(), paint);
        canvas.restore();
    }

    private boolean drawRipple(Canvas canvas) {
        float f = (SystemClock.uptimeMillis() - rippleAt) / (rippleBig ? 500f : 240f);
        if (f >= 1) return false;
        float s = rules.cross ? 1 : .8f;
        stroke(rippleBig ? Ui.GOLD : Ui.COLORS[rippleColor], s * (.2f * (1 - f) + .02f));
        paint.setAlpha(Math.round(255 * (1 - f)));
        canvas.drawCircle(rippleX, rippleY, s * (.3f + (rippleBig ? 2.2f : .5f) * f), paint);
        return true;
    }

    private float pulse() {
        return (float) (Math.sin(SystemClock.uptimeMillis() / 160.0) + 1) / 2;
    }

    /** Marks where the chosen pawn can go. */
    private void drawTargets(Canvas canvas) {
        if (chosen < 0) return;
        for (Engine.Move m : moves) {
            if (m.from != shown[active][chosen]) continue;
            float[] at = place(m.color, m.to, m.token);
            float r = m.to == rules.home ? .5f : .47f;
            fill(0xFF2FB36A);
            round(canvas, at[0] - r, at[1] - r, at[0] + r, at[1] + r, .12f);
            stroke(0xFFFFFFFF, .06f + .06f * pulse());
            round(canvas, at[0] - r, at[1] - r, at[0] + r, at[1] + r, .12f);
            text(canvas, String.valueOf(m.count), at[0], at[1], rules.cross ? .75f : .4f, .9f, 0xFFFFFFFF);
        }
    }

    private void drawPawns(Canvas canvas) {
        Integer[] all = new Integer[16];
        for (int i = 0; i < 16; i++) all[i] = i;
        Arrays.sort(all, (a, b) -> Float.compare(depth(a), depth(b)));
        float pulse = pulse();
        for (int i : all) {
            int c = i / 4, t = i % 4;
            if (game.kind[c] == Engine.OFF) continue;
            boolean can = tap != null && c == active && movable(t), picked = c == active && isChosen(t);
            float s = size[c][t] * pawn();
            if (can || picked) {
                stroke(Ui.INK, .13f * s);
                canvas.drawCircle(x[c][t], y[c][t] + .1f * s, (.42f + .1f * pulse) * s, paint);
                stroke(picked ? 0xFF2FB36A : Ui.GOLD, .09f * s);
                canvas.drawCircle(x[c][t], y[c][t] + .1f * s, (.42f + .1f * pulse) * s, paint);
            }
            drawPawn(canvas, paint, body, Ui.COLORS[c], x[c][t], y[c][t] + .3f * s, s * (picked ? 1.15f : 1));
        }
    }

    private float depth(int i) {
        if (i == front) return 100;
        return y[i / 4][i % 4] + (tap != null && i / 4 == active && movable(i % 4) ? 30 : 0);
    }

    private void drawPawn(Canvas canvas, Paint paint, Path body, int color, float px, float py, float s) {
        canvas.save();
        canvas.translate(px, py);
        canvas.scale(s, s);
        fill(0x4D000000);
        canvas.drawOval(-.42f, -.08f, .46f, .16f, paint);
        boolean black = color == Ui.COLORS[2];
        int edge = black ? 0xFFF1E3C8 : Ui.darker(color, .42f);
        fill(color);
        canvas.drawPath(body, paint);
        stroke(edge, .06f);
        canvas.drawPath(body, paint);
        // Lacquer rings and shine
        stroke(Ui.GOLD == color || color == Ui.COLORS[3] ? 0xFFB4232A : Ui.GOLD, .055f);
        canvas.drawLine(-.27f, -.2f, .27f, -.2f, paint);
        canvas.drawLine(-.155f, -.5f, .155f, -.5f, paint);
        fill(color);
        canvas.drawCircle(0, -.76f, .22f, paint);
        stroke(edge, .06f);
        canvas.drawCircle(0, -.76f, .22f, paint);
        fill(0x73FFFFFF);
        canvas.drawCircle(-.07f, -.83f, .065f, paint);
        canvas.restore();
    }

    private boolean drawCount(Canvas canvas) {
        if (count.isEmpty()) return false;
        float f = Math.min(1, (SystemClock.uptimeMillis() - countAt) / 160f), r = rules.cross ? 1.05f : .36f;
        canvas.save();
        canvas.translate(cells() / 2f, cells() / 2f + offset());
        canvas.scale(1.3f - .3f * f, 1.3f - .3f * f);
        fill(IVORY);
        canvas.drawCircle(0, 0, r, paint);
        stroke(CLOTH_DARK, r * .13f);
        canvas.drawCircle(0, 0, r, paint);
        text(canvas, count, 0, 0, r * 1.15f, r * 1.55f, Ui.INK);
        canvas.restore();
        return f < 1;
    }
}
