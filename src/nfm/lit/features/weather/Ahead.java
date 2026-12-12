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

    /**
     * A face may be left out as turned from the eye only when the eye lies this far behind its plane: the frames
     * between ticks see the kept scene from where the camera has moved to since, and a face left out at the tick
     * would leave a hole once the camera crosses its plane (the card's played frames, 2026-12-12: sky through a
     * trench's walls). A fast car's camera moves about this far a tick (250 km/h is 220 units).
     */
    static final float KEEP_TURNED = 300F;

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

    /**
     * Whether the face through {@code (x, y, z)} with normal {@code (nx, ny, nz)} (of any length) is turned from
     * the eye by more than the camera can move until the next tick ({@link #KEEP_TURNED}): only then may it be
     * left out.
     */
    boolean turnedFrom(float x, float y, float z, float nx, float ny, float nz) {
        float behind = (eyeX - x) * nx + (eyeY - y) * ny + (eyeZ - z) * nz;
        return behind < 0F && behind * behind > KEEP_TURNED * KEEP_TURNED * (nx * nx + ny * ny + nz * nz);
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
        if (!whole) {
            cut++;
        }
        float[] px = whole ? x : ox;
        float[] py = whole ? y : oy;
        float[] pz = whole ? z : oz;
        int k = whole ? n : m;
        if (stretching) {
            stretch(canvas, px, py, pz, k);
        } else {
            canvas.world(px, py, pz, k);
        }
        return true;
    }

    /*
     * A car's newest piece of trail runs from where its trail got to up to the car as it was at the last tick;
     * between ticks the car moves on, so the piece's far end goes with it ("skidmarks from behind car dont appear
     * dynamically, they appear slower than the game", the owner, 2026-12-10): each corner moves by the car's move
     * a tick times how far along the piece it lies, the start fixed, the end with the car.
     */
    private boolean stretching;
    private float fromX;
    private float fromZ;
    private float alongX;
    private float alongZ;
    private float carVX;
    private float carVY;
    private float carVZ;
    private final float[] mx = new float[Canvas.MAX_CORNERS];
    private final float[] my = new float[Canvas.MAX_CORNERS];
    private final float[] mz = new float[Canvas.MAX_CORNERS];

    /**
     * The polygons drawn until {@link #still} belong to a piece from {@code (x0, z0)} to {@code (x1, z1)} whose
     * end moves {@code (vx, vy, vz)} a tick.
     */
    void stretch(float x0, float z0, float x1, float z1, float vx, float vy, float vz) {
        float ax = x1 - x0;
        float az = z1 - z0;
        float len2 = ax * ax + az * az;
        stretching = len2 >= 1F;
        fromX = x0;
        fromZ = z0;
        alongX = ax / len2;
        alongZ = az / len2;
        carVX = vx;
        carVY = vy;
        carVZ = vz;
    }

    /** The polygons drawn from now on are fixed in the world. */
    void still() {
        stretching = false;
    }

    private void stretch(Canvas canvas, float[] x, float[] y, float[] z, int n) {
        for (int i = 0; i < n; i++) {
            float t = Math.max(0F, Math.min(1F, (x[i] - fromX) * alongX + (z[i] - fromZ) * alongZ));
            mx[i] = carVX * t;
            my[i] = carVY * t;
            mz[i] = carVZ * t;
        }
        canvas.moving(x, y, z, mx, my, mz, n);
    }
}
