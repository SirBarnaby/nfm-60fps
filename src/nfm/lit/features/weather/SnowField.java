package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import java.util.HashSet;
import java.util.Set;

import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;

/**
 * The snow's bed as a faceted blanket round the eye (the owner, 2026-12-02,
 * picked "A: a deep faceted bed with ruts and berms"; 2026-12-03, "Deep like
 * the picture": as the picture, about forty centimetres deep): off the road,
 * out to {@link #SEEN} and fading there into the stage's white ground, large
 * flat-shaded triangles in white and the sky's pale blue. Each corner of the
 * grid lies a little off its place and at its own height within the bed's
 * depth, so the facets are of many shapes and each catches the light
 * differently. Its top is {@link #top}, where the trails cut into it
 * ({@link Snow}); the road's packed snow lies at its {@link #level}
 * ({@link SnowRoads}). Looks only.
 * <p>
 * The relief is only as deep as the bed; its shading is worked out as if it
 * were {@link #SHOWS} times steeper, as snow in a low sun shows its facets
 * more than its height alone would.
 */
final class SnowField {

    /** The grid's squares, units; each corner lies up to this share of a square off its place. */
    static final float CELL = 160F;
    static final float JITTER = 0.25F;
    /** How far out it is drawn, fading into the ground over the last {@link #FADE}. */
    static final float SEEN = 3800F;
    static final float FADE = 1500F;
    /** The facets' shading is worked out as if they were this many times steeper. */
    static final float SHOWS = 8F;
    /** A corner lies this share of the bed's depth up, or more, to all of it. */
    static final float LOWEST = 0.5F;
    private static final float GROUND = 250F;
    /* the light: from above, a little from the side (y grows downwards), as on the heaps */
    private static final float LIGHT_X = 0.42F;
    private static final float LIGHT_Y = -0.8F;
    private static final float LIGHT_Z = -0.42F;
    /**
     * The shaded side's tint: the sky's periwinkle blue in the snow's
     * shadows, and how far towards it the most shaded facet goes. With
     * {@link #LEVEL} the bed is the picture's blue-white, its lit facets near
     * white (the owner, 2026-12-03: "make it 1:1 in the game").
     */
    static final int SHADOW = 0x96aae1;
    static final float SHADED = 0.9F;
    /** How far towards white the facet turned most to the light goes. */
    static final float BRIGHT = 0.6F;
    /** How lit level snow is, from the shaded side's colour (0) to the lit side's (1): nearer the blue, as in the picture. */
    static final float LEVEL = 0.3F;
    /** Heaped snow's faces tilted less than this (the cosine) are its tops, at most this much whiter. */
    static final float HEAP_TOP = 0.8F;
    static final float HEAP_WHITER = 0.65F;

    /** The squares a road on the flat ground lies in: the bed is not drawn there (the road's snow is). */
    private final Set<Long> roads = new HashSet<>();
    private SnowRoads road;
    private float deep = SnowBed.THIN;
    private int groundRgb = 0xf0f4f8;
    private final float[] cx = new float[3];
    private final float[] cy = new float[3];
    private final float[] cz = new float[3];
    /** Corners of the square being drawn: x, z and height of 00, 10, 01, 11. */
    private final float[] sx = new float[4];
    private final float[] sz = new float[4];
    private final float[] sh = new float[4];

    /** Facets drawn in the last frame. */
    int drawnFacets;

    /** A race starts in snow: where its roads are ({@code road} has them). */
    void start(RaceView r, SnowRoads road) {
        roads.clear();
        this.road = road;
        groundRgb = r.groundColor;
        for (int i = 0; i < road.boxes; i++) {
            int ix1 = (int) Math.floor(road.boxX1[i] / CELL);
            int iz1 = (int) Math.floor(road.boxZ1[i] / CELL);
            for (int ix = (int) Math.floor(road.boxX0[i] / CELL); ix <= ix1; ix++) {
                for (int iz = (int) Math.floor(road.boxZ0[i] / CELL); iz <= iz1; iz++) {
                    roads.add(key(ix, iz));
                }
            }
        }
    }

    void stop() {
        roads.clear();
    }

    /** The bed lies {@code deepNow} units deep; the ground's colour is {@code rgb} (the snow's white, as shown). */
    void tick(float deepNow, int rgb) {
        deep = deepNow;
        groundRgb = rgb;
    }

    /** The snow's white as it is shown on this stage. */
    int white() {
        return groundRgb;
    }

    /** True if {@code (x, z)} lies on a road. */
    boolean road(float x, float z) {
        return road != null && road.on(x, z);
    }

    /** How high the bed's top stands at grid corner {@code (ix, iz)} in a bed {@code deepNow} deep. */
    static float top(int ix, int iz, float deepNow) {
        return deepNow * (LOWEST + (1F - LOWEST) * Fall.hash(ix, iz, 41));
    }

    /** Where grid corner {@code (ix, iz)} lies, across and along. */
    static float cornerX(int ix, int iz) {
        return (ix + JITTER * 2F * (Fall.hash(ix, iz, 43) - 0.5F)) * CELL;
    }

    static float cornerZ(int ix, int iz) {
        return (iz + JITTER * 2F * (Fall.hash(ix, iz, 44) - 0.5F)) * CELL;
    }

    /** The bed's top as it lies on the whole in a bed {@code deepNow} deep: where the road's snow lies and the trails are cut from. */
    static float level(float deepNow) {
        return deepNow * (1F + LOWEST) / 2F;
    }

    /** The colours of the most lit and the most shaded snow, the snow's white being {@code white} as shown. */
    static int lit(int white) {
        return Rgb.mix(white, 0xffffff, BRIGHT);
    }

    static int shade(int white) {
        return Rgb.mix(white, SHADOW, SHADED);
    }

    void queue(DrawQueue queue, int item) {
        drawnFacets = 0; // none if it is not queued
        if (queue.eyeY() < GROUND - 4F) {
            queue.ground(item); // not from under the ground (a camera in a crater's bowl)
        }
    }

    /** Draws the facets round the eye seen from {@code eye}, the farthest first. */
    void draw(Canvas canvas, Ahead eye) {
        drawnFacets = 0;
        int lit = lit(groundRgb);
        int shade = shade(groundRgb);
        float lx = eye.look[0];
        float lz = eye.look[2];
        float ll = (float) Math.sqrt(lx * lx + lz * lz);
        lx = ll > 1e-3F ? lx / ll : 0F;
        lz = ll > 1e-3F ? lz / ll : 0F;
        int ex = (int) Math.floor(eye.eyeX / CELL);
        int ez = (int) Math.floor(eye.eyeZ / CELL);
        int reach = (int) Math.ceil(SEEN / CELL);
        // rings from the outside in, so the nearer facets are drawn over the farther
        for (int ring = reach; ring >= 0; ring--) {
            for (int k = -ring; k <= ring; k++) {
                cell(canvas, eye, ex + k, ez - ring, lx, lz, lit, shade);
                if (ring > 0) {
                    cell(canvas, eye, ex + k, ez + ring, lx, lz, lit, shade);
                }
            }
            for (int k = -ring + 1; k <= ring - 1; k++) {
                cell(canvas, eye, ex - ring, ez + k, lx, lz, lit, shade);
                cell(canvas, eye, ex + ring, ez + k, lx, lz, lit, shade);
            }
        }
        canvas.dither(1F);
    }

    private void cell(Canvas canvas, Ahead eye, int ix, int iz, float lx, float lz, int lit, int shade) {
        float mx = (ix + 0.5F) * CELL - eye.eyeX;
        float mz = (iz + 0.5F) * CELL - eye.eyeZ;
        float far = (float) Math.sqrt(mx * mx + mz * mz);
        if (far > SEEN || mx * lx + mz * lz < -1.5F * CELL || roads.contains(key(ix, iz))
                || Craters.SEEN.near((ix + 0.5F) * CELL, (iz + 0.5F) * CELL, CELL)) {
            return;
        }
        for (int k = 0; k < 4; k++) {
            int cx0 = ix + (k & 1);
            int cz0 = iz + (k >> 1);
            sx[k] = cornerX(cx0, cz0);
            sz[k] = cornerZ(cx0, cz0);
            sh[k] = top(cx0, cz0, deep);
        }
        canvas.dither(Math.min(1F, (SEEN - far) / FADE));
        if (Fall.hash(ix, iz, 42) < 0.5F) {
            // split from corner 00 to 11
            facet(canvas, eye, 0, 1, 3, lit, shade);
            facet(canvas, eye, 0, 3, 2, lit, shade);
        } else {
            facet(canvas, eye, 0, 1, 2, lit, shade);
            facet(canvas, eye, 1, 3, 2, lit, shade);
        }
    }

    /** A facet through corners {@code a, b, q} of the square, lit by its slope (made steeper). */
    private void facet(Canvas canvas, Ahead eye, int a, int b, int q, int lit, int shade) {
        cx[0] = sx[a];
        cy[0] = GROUND - sh[a];
        cz[0] = sz[a];
        cx[1] = sx[b];
        cy[1] = GROUND - sh[b];
        cz[1] = sz[b];
        cx[2] = sx[q];
        cy[2] = GROUND - sh[q];
        cz[2] = sz[q];
        canvas.color(canvas.fog(Rgb.mix(shade, lit, facing(sx[a], sh[a], sz[a], sx[b], sh[b], sz[b], sx[q], sh[q],
                sz[q])), (sx[a] + sx[b] + sx[q]) / 3F, GROUND, (sz[a] + sz[b] + sz[q]) / 3F));
        if (eye.world(canvas, cx, cy, cz, 3)) {
            drawnFacets++;
        }
    }

    /**
     * How much a facet through three corners (heights up, made {@link #SHOWS}
     * times steeper) faces the light, 0 (away) to 1, {@link #LEVEL} for level.
     */
    static float facing(float ax, float ay, float az, float bx, float by, float bz, float qx, float qy, float qz) {
        return facing(SHOWS, ax, ay, az, bx, by, bz, qx, qy, qz);
    }

    /** As {@link #facing(float, float, float, float, float, float, float, float, float)}, made {@code shows} times steeper. */
    static float facing(float shows, float ax, float ay, float az, float bx, float by, float bz, float qx, float qy,
            float qz) {
        float ux = bx - ax;
        float uy = (by - ay) * shows;
        float uz = bz - az;
        float vx = qx - ax;
        float vy = (qy - ay) * shows;
        float vz = qz - az;
        // the upward normal (y up here)
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        if (ny < 0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6F) {
            return 0.5F;
        }
        // the light comes down from above: towards it is up (y grows downwards in the world)
        float d = (nx * -LIGHT_X + ny * -LIGHT_Y + nz * -LIGHT_Z) / len;
        return Math.max(0F, Math.min(1F, LEVEL + 1.6F * (d - 0.8F)));
    }

    /**
     * How much a face turned the way of unit normal {@code (nx, up, nz)} (up
     * positive) faces the light, as {@link #facing}: a face that need not
     * turn upwards, such as a block's side.
     */
    static float facingOut(float nx, float up, float nz) {
        float d = nx * -LIGHT_X + up * -LIGHT_Y + nz * -LIGHT_Z;
        return Math.max(0F, Math.min(1F, LEVEL + 1.6F * (d - 0.8F)));
    }

    /**
     * How lit a face of heaped snow is (a berm, a bank), {@code facing} lit
     * as {@link #facing} and turned {@code up} (the cosine of its tilt): its
     * tops whiter, as snow thrown up catches the light.
     */
    static float heaped(float facing, float up) {
        float top = Math.max(0F, Math.min(1F, (up - HEAP_TOP) / (1F - HEAP_TOP)));
        return facing + (1F - facing) * HEAP_WHITER * top;
    }

    private static long key(int ix, int iz) {
        return (long) ix << 32 ^ iz & 0xffffffffL;
    }
}
