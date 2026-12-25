package app.pagade.offline;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Random;

/** The wooden tray where stick dice or cowrie shells are thrown. Tapping it throws. */
final class ThrowView extends View {
    /** Faces met as a stick rolls; opposite faces add up to 7. */
    private static final int[] FACES = {1, 3, 6, 4};
    private static final int BONE = 0xFFFBEBCB, BRASS = 0xFFC98B2B, SHELL = 0xFFFFF3DE;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path slit = new Path();
    private final Random look = new Random();
    private final float[] tilt = new float[6];
    private final int[] face = {6, 6};
    private final boolean[] used = new boolean[2], mouth = new boolean[6];
    private Rules rules = Rules.of(0);
    private int color;
    private float progress = 1;
    private boolean ready;
    private ValueAnimator running;

    ThrowView(Context c) {
        super(c);
        Ui.click(this, () -> {});
        setReady(false);
        shuffle();
    }

    void setGame(Rules rules) {
        this.rules = rules;
    }

    void setPlayer(int color) {
        this.color = color;
        invalidate();
    }

    void setReady(boolean on) {
        ready = on;
        setEnabled(on);
        setContentDescription(Lang.get("tap_throw"));
        invalidate();
    }

    void setUsed(boolean first, boolean second) {
        used[0] = first;
        used[1] = second;
        invalidate();
    }

    private void shuffle() {
        for (int i = 0; i < tilt.length; i++) tilt[i] = look.nextFloat() * 2 - 1;
    }

    /** Lays out a result without animation, for example after reopening a saved game. */
    void show(int a, int b) {
        cancel();
        set(a, b);
    }

    private void set(int a, int b) {
        if (rules.sticks) {
            if (a > 0) face[0] = a;
            if (b > 0) face[1] = b;
        } else {
            int shells = rules.id == Rules.PACHISI ? 6 : 4, up = 0;
            for (int n = 0; n <= shells; n++) if (rules.cowries(n) == a) up = n;
            for (int i = 0; i < 6; i++) mouth[i] = false;
            while (up > 0) {
                int i = look.nextInt(shells);
                if (!mouth[i]) {
                    mouth[i] = true;
                    up--;
                }
            }
        }
        setUsed(a == 0 && rules.sticks, b == 0 && rules.sticks);
    }

    void roll(int a, int b, boolean fast, Runnable end) {
        cancel();
        setReady(false);
        shuffle();
        set(a, b);
        ValueAnimator v = ValueAnimator.ofFloat(0, 1);
        v.setDuration(fast ? 450 : 900);
        v.setInterpolator(new DecelerateInterpolator(1.4f));
        v.addUpdateListener(x -> {
            progress = (float) x.getAnimatedValue();
            invalidate();
        });
        v.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) {
                running = null;
                progress = 1;
                invalidate();
                end.run();
            }
        });
        running = v;
        v.start();
    }

    void cancel() {
        if (running != null) {
            running.removeAllListeners();
            running.cancel();
            running = null;
        }
        progress = 1;
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        float pulse = ready ? (float) (Math.sin(SystemClock.uptimeMillis() / 190.0) + 1) / 2 : 0;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ready ? Ui.GOLD : 0xFF7A4526);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, 20 * d, 20 * d, paint);
        float rim = (4 + 3 * pulse) * d;
        rect.inset(rim, rim);
        paint.setColor(0xFF5A2E18);
        canvas.drawRoundRect(rect, 17 * d, 17 * d, paint);
        rect.set(10 * d, 10 * d, w - 10 * d, h - 10 * d);
        paint.setColor(Ui.darker(Ui.COLORS[color], .5f));
        canvas.drawRoundRect(rect, 13 * d, 13 * d, paint);
        canvas.clipRect(4 * d, 4 * d, w - 4 * d, h - 4 * d);
        if (rules.sticks) {
            for (int i = 0; i < 2; i++) drawStick(canvas, i, w, h);
        } else {
            drawShells(canvas, w, h);
        }
        if (ready) postInvalidateOnAnimation();
    }

    private void drawStick(Canvas canvas, int i, float w, float h) {
        float thick = Math.min(h * .27f, w * .12f), length = Math.min(w * .7f, thick * 6), rest = 1 - progress;
        canvas.save();
        canvas.translate(w / 2 + (i == 0 ? -.04f : .04f) * w + rest * w * (i == 0 ? .9f : -.9f), h * (i == 0 ? .3f : .7f)
            - (float) Math.sin(Math.PI * Math.min(1, rest * 2)) * h * .08f);
        canvas.rotate(tilt[i] * 3.5f + rest * (i == 0 ? 50 : -50));
        int at = 0;
        while (FACES[at] != face[i]) at++;
        float roll = rest * 9;
        int turns = (int) Math.ceil(roll);
        float slide = turns - roll;
        paint.setAlpha(255);
        if (used[i] && progress == 1) canvas.saveLayerAlpha(-length, -thick, length, thick, 90);
        paint.setColor(0x66000000);
        rect.set(-length / 2, -thick * .4f, length / 2, thick * .72f);
        canvas.drawRoundRect(rect, thick * .2f, thick * .2f, paint);
        // Two neighbouring faces show while the stick turns.
        float split = turns == 0 ? 1 : slide;
        side(canvas, FACES[(at + turns) % 4], length, -thick / 2, -thick / 2 + thick * split, thick, false);
        if (split < 1) side(canvas, FACES[(at + turns + 3) % 4], length, -thick / 2 + thick * split, thick / 2, thick, true);
        paint.setColor(0xFFBF9A62);
        rect.set(-length / 2, thick * .5f, length / 2, thick * .62f);
        canvas.drawRoundRect(rect, thick * .06f, thick * .06f, paint);
        if (used[i] && progress == 1) canvas.restore();
        canvas.restore();
    }

    private void side(Canvas canvas, int value, float length, float top, float bottom, float thick, boolean shade) {
        if (bottom - top < 1) return;
        canvas.save();
        canvas.clipRect(-length / 2, top, length / 2, bottom);
        canvas.translate(0, (top + bottom) / 2);
        canvas.scale(1, (bottom - top) / thick);
        rect.set(-length / 2, -thick / 2, length / 2, thick / 2);
        paint.setColor(shade ? 0xFFE2C795 : BONE);
        canvas.drawRoundRect(rect, thick * .14f, thick * .14f, paint);
        paint.setColor(BRASS);
        canvas.drawRect(-length / 2 + thick * .12f, -thick / 2, -length / 2 + thick * .28f, thick / 2, paint);
        canvas.drawRect(length / 2 - thick * .28f, -thick / 2, length / 2 - thick * .12f, thick / 2, paint);
        int rows = value > 3 ? 2 : 1, across = value / rows;
        for (int r = 0; r < rows; r++) {
            for (int k = 0; k < across; k++) {
                float x = (k - (across - 1) / 2f) * thick * 1.15f, y = rows == 1 ? 0 : (r - .5f) * thick * .48f;
                float s = rows == 1 ? thick * .2f : thick * .16f;
                paint.setColor(0xFF7E1523);
                canvas.drawCircle(x, y, s, paint);
                paint.setColor(BONE);
                canvas.drawCircle(x, y, s * .62f, paint);
                paint.setColor(0xFF7E1523);
                canvas.drawCircle(x, y, s * .3f, paint);
            }
        }
        canvas.restore();
    }

    private void drawShells(Canvas canvas, float w, float h) {
        int shells = rules.id == Rules.PACHISI ? 6 : 4, across = shells == 6 ? 3 : 4, rows = shells / across;
        float cw = w * .86f / across, ch = h * .84f / rows, s = Math.min(cw * .78f, ch * 1.05f), rest = 1 - progress;
        for (int i = 0; i < shells; i++) {
            float x = w * .07f + cw * (i % across + .5f) + tilt[i] * cw * .07f, y = h * .08f + ch * (i / across + .5f);
            canvas.save();
            canvas.translate(x + (w / 2 - x) * rest, y + (h * 1.3f - y) * rest * rest - (float) Math.sin(Math.PI * progress) * h * .12f);
            canvas.rotate(tilt[i] * 28 + rest * 540 * (i % 2 == 0 ? 1 : -1));
            boolean up = progress < .8f ? ((int) (progress * 14) + i) % 2 == 0 : mouth[i];
            drawShell(canvas, s, up);
            canvas.restore();
        }
    }

    private void drawShell(Canvas canvas, float s, boolean up) {
        float a = s * .5f, b = s * .35f;
        paint.setColor(0x55000000);
        canvas.drawOval(-a, -b + s * .06f, a, b + s * .08f, paint);
        paint.setShader(new LinearGradient(0, -b, 0, b, SHELL, up ? 0xFFEBCB9A : 0xFFD9A868, Shader.TileMode.CLAMP));
        paint.setColor(0xFFFFFFFF);
        canvas.drawOval(-a, -b, a, b, paint);
        paint.setShader(null);
        if (!up) {
            paint.setColor(0x55A8672F);
            canvas.drawOval(-a * .55f, -b * .45f, a * .5f, b * .5f, paint);
            paint.setColor(0x8CFFFFFF);
            canvas.drawOval(-a * .5f, -b * .68f, a * .15f, -b * .3f, paint);
            return;
        }
        // The toothed mouth
        slit.reset();
        slit.moveTo(-a * .82f, 0);
        slit.quadTo(0, -b * .42f, a * .82f, 0);
        slit.quadTo(0, b * .42f, -a * .82f, 0);
        slit.close();
        paint.setColor(0xFF4B1D12);
        canvas.drawPath(slit, paint);
        paint.setColor(SHELL);
        paint.setStrokeWidth(s * .022f);
        for (int k = -4; k <= 4; k++) {
            float x = k * a * .16f, edge = b * .24f * (1 - k * k / 26f);
            canvas.drawLine(x, -edge, x, -edge * .3f, paint);
            canvas.drawLine(x, edge * .3f, x, edge, paint);
        }
    }
}
