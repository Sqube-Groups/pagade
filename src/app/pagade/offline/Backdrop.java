package app.pagade.offline;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Rosewood glow with a faint stitched motif in the style of Karnataka's Kasuti embroidery. */
final class Backdrop extends Drawable {
    private final Paint glow = new Paint(), stitch = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private Bitmap picture;

    Backdrop(Context c) {
        dp = c.getResources().getDisplayMetrics().density;
        stitch.setColor(0x16F2B53A);
        stitch.setStrokeWidth(1.6f * dp);
        stitch.setStrokeCap(Paint.Cap.ROUND);
        stitch.setStyle(Paint.Style.STROKE);
    }

    @Override protected void onBoundsChange(Rect b) {
        glow.setShader(new RadialGradient(b.exactCenterX(), b.exactCenterY(), Math.max(1, b.height() * .62f),
            0xFF6B2428, Ui.BACK, Shader.TileMode.CLAMP));
        picture = null;
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        if (picture == null) {
            picture = Bitmap.createBitmap(b.width(), b.height(), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(picture);
            c.translate(-b.left, -b.top);
            paint(c, b);
        }
        canvas.drawBitmap(picture, b.left, b.top, null);
    }

    private void paint(Canvas canvas, Rect b) {
        canvas.drawRect(b, glow);
        float step = 56 * dp;
        for (int row = 0; row * step / 2 < b.height() + step; row++) {
            for (int col = 0; col * step < b.width() + step; col++) {
                motif(canvas, b.left + col * step + (row % 2 == 0 ? 0 : step / 2), b.top + row * step / 2);
            }
        }
    }

    private void motif(Canvas canvas, float x, float y) {
        canvas.save();
        canvas.translate(x, y);
        for (int i = 0; i < 4; i++) {
            canvas.drawLine(0, 4 * dp, 4 * dp, 8 * dp, stitch);
            canvas.drawLine(4 * dp, 8 * dp, 0, 12 * dp, stitch);
            canvas.drawLine(0, 12 * dp, -4 * dp, 8 * dp, stitch);
            canvas.drawLine(-4 * dp, 8 * dp, 0, 4 * dp, stitch);
            canvas.drawLine(7 * dp, 7 * dp, 9 * dp, 9 * dp, stitch);
            canvas.rotate(90);
        }
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) {}

    @Override public void setColorFilter(ColorFilter filter) {}

    @SuppressWarnings("deprecation")
    @Override public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
