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
 * picked "A: a deep faceted bed with ruts and berms", and kept the bed's
 * ten centimetre cap): off the road, out to {@link #SEEN} and fading there
 * into the stage's white ground, a grid of flat-shaded triangles a little
 * above the ground, each corner at its own height within the bed's depth,
 * so every facet catches the light a little differently. Its top is
 * {@link #top}, where the trails cut into it ({@link Snow}). Looks only.
 * <p>
 * The relief is only as deep as the bed (at most six units); its shading is
 * worked out as if it were {@link #SHOWS} times steeper, as low snow in
 * a low sun shows its facets more than its height alone would.
 */
final class SnowField {

    /** The grid's squares, units, and how far out it is drawn, fading out over the last {@link #FADE}. */
    static final float CELL = 50F;
    static final float SEEN = 900F;
    static final float FADE = 300F;
    /** The facets' shading is worked out as if they were this many times steeper. */
    static final float SHOWS = 7F;
    /** A corner lies this share of the bed's depth up, or more, to all of it. */
    static final float LOWEST = 0.55F;
    private static final float GROUND = 250F;
    /** A corner nearer the eye than this, along the way it looks, leaves its square out. */
    private static final float NEAR = Fall.NEAR;
    /* the light: from above, a little from the side (y grows downwards), as on the heaps */
    private static final float LIGHT_X = 0.42F;
    private static final float LIGHT_Y = -0.8F;
    private static final float LIGHT_Z = -0.42F;
    /** The shaded side's tint: the sky's blue in the snow's shadows. */
    private static final int SHADOW = 0x9fb0c8;

    /** The squares a road on the flat ground covers: the bed is not drawn over a road (the trails show there). */
    private final Set<Long> roads = new HashSet<>();
    private float deep = SnowBed.THIN;
    private int groundRgb = 0xf0f4f8;
    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];
    private final float[] cx = new float[3];
    private final float[] cy = new float[3];
    private final float[] cz = new float[3];

    /** Facets drawn in the last frame. */
    int drawnFacets;

    /** A race starts in snow: where its roads are. */
    void start(RaceView r) {
        roads.clear();
        groundRgb = r.groundColor;
        for (int i = 0; i < r.pieces; i++) {
            if (r.pieceXY[i] != 0 || r.pieceZY[i] != 0 || r.pieceY[i] != GROUND) {
                continue;
            }
            int ix0 = (int) Math.floor((r.pieceX[i] - r.pieceRadX[i]) / CELL);
            int ix1 = (int) Math.floor((r.pieceX[i] + r.pieceRadX[i]) / CELL);
            int iz0 = (int) Math.floor((r.pieceZ[i] - r.pieceRadZ[i]) / CELL);
            int iz1 = (int) Math.floor((r.pieceZ[i] + r.pieceRadZ[i]) / CELL);
            for (int ix = ix0; ix <= ix1; ix++) {
                for (int iz = iz0; iz <= iz1; iz++) {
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

    /** True if square {@code (ix, iz)} lies on a road. */
    boolean road(float x, float z) {
        return roads.contains(key((int) Math.floor(x / CELL), (int) Math.floor(z / CELL)));
    }

    /** How high the bed's top stands at grid corner {@code (ix, iz)} in a bed {@code deepNow} deep. */
    static float top(int ix, int iz, float deepNow) {
        return deepNow * (LOWEST + (1F - LOWEST) * Fall.hash(ix, iz, 41));
    }

    void queue(DrawQueue queue, int item) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        queue.look(look);
        drawnFacets = 0; // none if it is not queued
        if (eyeY < GROUND - 4F) {
            queue.ground(item); // not from under the ground (a camera in a crater's bowl)
        }
    }

    /** Draws the facets round the eye, the farthest first. */
    void draw(Canvas canvas) {
        drawnFacets = 0;
        int lit = Rgb.mix(groundRgb, 0xffffff, 0.55F);
        int shade = Rgb.mix(groundRgb, SHADOW, 0.5F);
        float lx = look[0];
        float lz = look[2];
        float ll = (float) Math.sqrt(lx * lx + lz * lz);
        lx = ll > 1e-3F ? lx / ll : 0F;
        lz = ll > 1e-3F ? lz / ll : 0F;
        int ex = (int) Math.floor(eyeX / CELL);
        int ez = (int) Math.floor(eyeZ / CELL);
        int reach = (int) Math.ceil(SEEN / CELL);
        // rings from the outside in, so the nearer facets are drawn over the farther
        for (int ring = reach; ring >= 0; ring--) {
            for (int k = -ring; k <= ring; k++) {
                cell(canvas, ex + k, ez - ring, lx, lz, lit, shade);
                if (ring > 0) {
                    cell(canvas, ex + k, ez + ring, lx, lz, lit, shade);
                }
            }
            for (int k = -ring + 1; k <= ring - 1; k++) {
                cell(canvas, ex - ring, ez + k, lx, lz, lit, shade);
                cell(canvas, ex + ring, ez + k, lx, lz, lit, shade);
            }
        }
        canvas.dither(1F);
    }

    private void cell(Canvas canvas, int ix, int iz, float lx, float lz, int lit, int shade) {
        float x0 = ix * CELL;
        float z0 = iz * CELL;
        float mx = x0 + CELL / 2F - eyeX;
        float mz = z0 + CELL / 2F - eyeZ;
        float far = (float) Math.sqrt(mx * mx + mz * mz);
        if (far > SEEN || mx * lx + mz * lz < -2F * CELL || roads.contains(key(ix, iz))
                || Craters.SEEN.near(x0 + CELL / 2F, z0 + CELL / 2F, CELL)) {
            return;
        }
        float x1 = x0 + CELL;
        float z1 = z0 + CELL;
        if (!ahead(x0, z0) || !ahead(x1, z0) || !ahead(x0, z1) || !ahead(x1, z1)) {
            return; // a corner at or behind the eye: the game would leave the facet out anyway
        }
        canvas.dither(Math.min(1F, (SEEN - far) / FADE));
        float h00 = top(ix, iz, deep);
        float h10 = top(ix + 1, iz, deep);
        float h01 = top(ix, iz + 1, deep);
        float h11 = top(ix + 1, iz + 1, deep);
        if (Fall.hash(ix, iz, 42) < 0.5F) {
            // split from corner 00 to 11
            facet(canvas, x0, h00, z0, x1, h10, z0, x1, h11, z1, lit, shade);
            facet(canvas, x0, h00, z0, x1, h11, z1, x0, h01, z1, lit, shade);
        } else {
            facet(canvas, x0, h00, z0, x1, h10, z0, x0, h01, z1, lit, shade);
            facet(canvas, x1, h10, z0, x1, h11, z1, x0, h01, z1, lit, shade);
        }
    }

    /** True if the bed's top at {@code (x, z)} lies well in front of the eye. */
    private boolean ahead(float x, float z) {
        return (x - eyeX) * look[0] + (GROUND - deep - eyeY) * look[1] + (z - eyeZ) * look[2] > NEAR;
    }

    /** A facet through three corners, each {@code h} above the ground, lit by its slope (made steeper). */
    private void facet(Canvas canvas, float ax, float ah, float az, float bx, float bh, float bz, float qx,
            float qh, float qz, int lit, int shade) {
        cx[0] = ax;
        cy[0] = GROUND - ah;
        cz[0] = az;
        cx[1] = bx;
        cy[1] = GROUND - bh;
        cz[1] = bz;
        cx[2] = qx;
        cy[2] = GROUND - qh;
        cz[2] = qz;
        canvas.color(canvas.fog(Rgb.mix(shade, lit, facing(ax, -ah, az, bx, -bh, bz, qx, -qh, qz)),
                (ax + bx + qx) / 3F, GROUND, (az + bz + qz) / 3F));
        canvas.world(cx, cy, cz, 3);
        drawnFacets++;
    }

    /**
     * How much a facet through three corners (heights up, made {@link #SHOWS}
     * times steeper) faces the light, 0 (away) to 1, about 0.6 for level.
     */
    static float facing(float ax, float ay, float az, float bx, float by, float bz, float qx, float qy, float qz) {
        float ux = bx - ax;
        float uy = (by - ay) * SHOWS;
        float uz = bz - az;
        float vx = qx - ax;
        float vy = (qy - ay) * SHOWS;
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
            return 0.6F;
        }
        // the light comes down from above: towards it is up (y grows downwards in the world)
        float d = (nx * -LIGHT_X + ny * -LIGHT_Y + nz * -LIGHT_Z) / len;
        return Math.max(0F, Math.min(1F, 0.5F + 1.6F * (d - 0.8F)));
    }

    private static long key(int ix, int iz) {
        return (long) ix << 32 ^ iz & 0xffffffffL;
    }
}
