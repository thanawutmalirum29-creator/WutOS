package dev.wut.os;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Static, resolution-independent layers. Rebuild paths only on a bounds change. */
final class Tide extends Drawable {
    private static final int[][] COLORS = {
        {0xff0b142e, 0xff14506a, 0xff91ffe2, 0xff2386a1, 0xff7970da, 0xff141d45, 0xff070e21},
        {0xff20112f, 0xff873967, 0xffffce9e, 0xffea6576, 0xffa753a6, 0xff392051, 0xff170e22},
        {0xff060a26, 0xff233484, 0xff9adfff, 0xff4174ea, 0xff5145a9, 0xff0b164c, 0xff05071c}
    };
    private final int[] colors;
    private final Path[] paths = new Path[5];
    private final Paint[] paints = new Paint[5];

    Tide(int style) { colors = style >= 0 && style < COLORS.length ? COLORS[style] : null; }

    private void layer(int i, Path path, Shader shader) {
        paths[i] = path;
        paints[i] = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paints[i].setShader(shader);
    }

    private Path wave(float y, float ax, float ay, float bx, float by, float ey) {
        Path path = new Path();
        path.moveTo(0, y);
        path.cubicTo(ax, ay, bx, by, 1000, ey);
        path.lineTo(1000, 1000);
        path.lineTo(0, 1000);
        path.close();
        return path;
    }

    @Override protected void onBoundsChange(Rect bounds) {
        int[] c = colors;
        if (c == null) return;
        Shader.TileMode clamp = Shader.TileMode.CLAMP;
        layer(0, wave(0, 0, 0, 0, 0, 0), new RadialGradient(1080, 365, 820,
                new int[]{c[2], c[1], c[0]}, new float[]{0, .39f, 1}, clamp));
        layer(1, wave(630, 570, 600, 730, 230, 100), new LinearGradient(565, 260, 930, 570,
                new int[]{c[2], c[3], c[1], c[5]}, new float[]{0, .27f, .56f, 1}, clamp));
        layer(2, wave(570, 380, 530, 750, 460, 339), new LinearGradient(410, 385, 590, 735,
                new int[]{c[2], c[3], c[5]}, new float[]{0, .36f, 1}, clamp));
        layer(3, wave(457, 345, 347, 680, 596, 677), new LinearGradient(235, 401, 12, 675,
                new int[]{c[4], c[5], c[6]}, new float[]{0, .56f, 1}, clamp));
        layer(4, wave(684, 260, 499, 750, 542, 486), new LinearGradient(660, 511, 721, 848,
                new int[]{c[4], c[5], c[6]}, new float[]{0, .23f, 1}, clamp));
    }

    @Override public void draw(Canvas canvas) {
        if (colors == null) { canvas.drawColor(Color.BLACK); return; }
        Rect r = getBounds();
        if (r.isEmpty()) return;
        int mark = canvas.save();
        canvas.translate(r.left, r.top);
        canvas.scale(r.width() / 1000f, r.height() / 1000f);
        for (int i = 0; i < paths.length; i++) canvas.drawPath(paths[i], paints[i]);
        canvas.restoreToCount(mark);
    }

    @Override public void setAlpha(int alpha) { for (Paint p : paints) if (p != null) p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { for (Paint p : paints) if (p != null) p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
