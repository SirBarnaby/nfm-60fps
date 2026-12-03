package nfm.lit.features.weather;

import nfm.lit.features.Canvas;
import nfm.lit.features.DrawQueue;

/**
 * The eye of the frame being drawn, for the snow's surfaces on the ground:
 * the game leaves out a polygon with a corner at or behind the eye, so a
 * big facet or a trench under the camera would leave a hole at the bottom
 * of the picture. Each polygon is cut where it comes nearer than
 * {@link #NEAR} along the way the eye looks, and what lies ahead of that
 * is drawn.
 */
final class Ahead {

    /** Nearer than this to the eye, along the way it looks, a polygon is cut off. */
    static final float NEAR = Fall.NEAR;

    float eyeX;
    float eyeY;
    float eyeZ;
    /** The way the eye looks, and the picture's right and down ({@link DrawQueue#look}). */
    final float[] look = new float[9];
    private final float[] ox = new float[Canvas.MAX_CORNERS];
    private final float[] oy = new float[Canvas.MAX_CORNERS];
    private final float[] oz = new float[Canvas.MAX_CORNERS];
    /** Polygons cut at the eye in the last frame. */
    int cut;

    /** The frame queued now is seen as {@code queue} sees it. */
    void from(DrawQueue queue) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        queue.look(look);
        cut = 0;
    }

    /** How far ahead of the eye {@code (x, y, z)} lies, along the way it looks. */
    float depth(float x, float y, float z) {
        return (x - eyeX) * look[0] + (y - eyeY) * look[1] + (z - eyeZ) * look[2];
    }

    /**
     * Draws polygon {@code (x, y, z)} of {@code n} corners (at most
     * {@code Canvas.MAX_CORNERS - 1}) with the colour and cover already
     * set, cut at {@link #NEAR}; false if none of it lies that far ahead.
     */
    boolean world(Canvas canvas, float[] x, float[] y, float[] z, int n) {
        int m = 0;
        boolean whole = true;
        float d0 = depth(x[0], y[0], z[0]) - NEAR;
        float di = d0;
        for (int i = 0; i < n; i++) {
            int j = i + 1 == n ? 0 : i + 1;
            float dj = j == 0 ? d0 : depth(x[j], y[j], z[j]) - NEAR;
            if (di >= 0F) {
                ox[m] = x[i];
                oy[m] = y[i];
                oz[m] = z[i];
                m++;
            } else {
                whole = false;
            }
            if ((di >= 0F) != (dj >= 0F)) {
                float t = di / (di - dj);
                ox[m] = x[i] + (x[j] - x[i]) * t;
                oy[m] = y[i] + (y[j] - y[i]) * t;
                oz[m] = z[i] + (z[j] - z[i]) * t;
                m++;
            }
            di = dj;
        }
        if (m < 3) {
            return false;
        }
        if (whole) {
            canvas.world(x, y, z, n);
        } else {
            canvas.world(ox, oy, oz, m);
            cut++;
        }
        return true;
    }
}
