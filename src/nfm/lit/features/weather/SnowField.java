package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;

/**
 * The snow's bed as a faceted blanket round the eye (the owner, 2026-12-02,
 * picked "A: a deep faceted bed with ruts and berms"; 2026-12-03, "Deep like
 * the picture"; 2026-12-05, "give the snow actual depth. See the first image
 * you made. Try to make it 1:1"): out to {@link #SEEN} and fading there into
 * the stage's white ground, long flat-shaded facets in the picture's white
 * and blues. The wind has cut the bed into drifts along the way it blows:
 * ridges {@link #DRIFT_GAP} apart, each a long gentle slope up from the
 * wind and a short steep one down from its crest, rising and dying away
 * along its length, and the low sun comes from across them, so the long
 * slopes lie white and the short ones blue, as in the picture. The facets
 * lie along the drifts. On the roads the traffic has packed it nearly
 * level ({@link #ROAD_RELIEF}), with no seam where the road meets the bed.
 * Its top is {@link #top}, where the trails cut into it ({@link Snow});
 * the roads' ruts lie at its {@link #level} ({@link SnowRoads}). Where the
 * stage's road is raised (a hump beside it, a bump on it), the snow lies
 * over that too ({@link #OVER_BUMP}), so the bed drawn after the road, as
 * the game draws everything after its flat road pieces, covers it only where
 * it lies on it. Looks only.
 * <p>
 * The relief is only as deep as the bed; its shading is worked out as if it
 * were {@link #SHOWS} times steeper, as snow in a low sun shows its facets
 * more than its height alone would.
 */
final class SnowField {

    /** A facet is this long along the drifts and this wide across them; each corner lies up to this share of one off its place. */
    static final float ALONG = 300F;
    static final float ACROSS = 110F;
    static final float JITTER = 0.25F;
    /** How far out it is drawn, fading into the ground over the last {@link #FADE}. */
    static final float SEEN = 3800F;
    static final float FADE = 1500F;
    /** The facets' shading is worked out as if they were this many times steeper. */
    static final float SHOWS = 9F;
    /** A corner lies this share of the bed's depth up, or more, to all of it on a drift's crest. */
    static final float LOWEST = 0.35F;
    /** The bed's top on the whole lies this share of its depth up (where the roads' ruts lie and the trails are cut from). */
    static final float LEVEL_UP = 0.75F;
    /** The drifts' ridges lie this far apart, their crests this share of the way across (give or take {@link #CREST_MORE}), the steep lee side beyond. */
    static final float DRIFT_GAP = 300F;
    static final float CREST = 0.62F;
    static final float CREST_MORE = 0.22F;
    /** A ridge rises and dies away along itself over about this far; it bends this far to either side over {@link #BENDS}. */
    static final float DRIFT_LONG = 1500F;
    static final float BEND = 70F;
    static final float BENDS = 2600F;
    /** Each corner's height is off its drift's by up to this share of the bed's depth, so no two facets are alike. */
    static final float ROUGH = 0.07F;
    /** On a road the drifts are packed down to this share of their relief about the bed's level. */
    static final float ROAD_RELIEF = 0.3F;
    private static final float GROUND = 250F;
    /* the light: from above and from across the drifts (y grows downwards), set as a race starts */
    private static final float LIGHT_Y = -0.8F;
    private static final float LIGHT_SIDE = 0.594F;
    private static float lightX = 0.42F;
    private static float lightZ = -0.42F;
    /**
     * The picture's snow as a day stage shows it: its white, and the blue
     * its shaded facets go to ({@link #SHADED} of the way). With
     * {@link #LEVEL} level snow is the picture's blue-white, the facets
     * turned to the sun near white (the owner, 2026-12-05: "Try to make it
     * 1:1").
     */
    static final int WHITE = 0xf4f8fe;
    static final int SHADOW = 0x9fb9df;
    static final float SHADED = 0.95F;
    /** How far towards white the facet turned most to the light goes. */
    static final float BRIGHT = 0.6F;
    /** How lit level snow is, from the shaded side's colour (0) to the lit side's (1): the picture's blue-white. */
    static final float LEVEL = 0.63F;
    /** Heaped snow's faces tilted less than this (the cosine) are its tops, at most this much whiter. */
    static final float HEAP_TOP = 0.8F;
    static final float HEAP_WHITER = 0.65F;
    /** The stage's ground white as shown at least this bright (luma) is full daylight on the snow; a darker one dims it as much. */
    static final float DAYLIGHT = 245F;
    /** A car's shadow on the snow, as the picture has it by day: the trench's shaded blue, darker. */
    static final int CAR_SHADOW = 0x86a5ca;
    /** Snow lies this share of the bed's depth deep over the stage's raised road, over its highest within each facet. */
    static final float OVER_BUMP = 0.5F;
    /** The raised road is looked for this many places across each facet, each way, about a corner. */
    private static final int BUMP_LOOKS = 4;

    /**
     * The grid corners of the facets whose middle is on a road, by their
     * place in the grid: packed down. A corner, not a facet, is packed, so a
     * facet beside the road slopes from the packed snow up to the bed's
     * with no seam between them.
     */
    private final Set<Long> roads = new HashSet<>();
    /**
     * The grid corners about the stage's raised road (RaceView.bumps), by
     * their place in the grid: how high above the ground the highest of it
     * stands within the facets that meet there, so the snow laid over it
     * from those corners covers it everywhere.
     */
    private final Map<Long, Float> bumped = new HashMap<>();
    private SnowRoads road;
    private float deep = SnowBed.THIN;
    private float light = 1F;
    /* the drifts' way (along the wind) and across them, as the race started */
    private static float alongX;
    private static float alongZ = 1F;
    private final float[] cx = new float[3];
    private final float[] cy = new float[3];
    private final float[] cz = new float[3];
    /** Corners of the facet being drawn: x, z and height of 00, 10, 01, 11. */
    private final float[] sx = new float[4];
    private final float[] sz = new float[4];
    private final float[] sh = new float[4];
    /** The facets in view this frame, by their distance from the eye, the farthest drawn first. */
    private long[] inView = new long[2048];

    /** Facets drawn in the last frame. */
    int drawnFacets;

    /** A race starts in snow: where its roads are ({@code road} has them), the wind {@code (windX, windZ)} that cut the drifts. */
    void start(RaceView r, SnowRoads road, float windX, float windZ) {
        roads.clear();
        bumped.clear();
        this.road = road;
        tick(deep, r.groundColor);
        float w = (float) Math.sqrt(windX * windX + windZ * windZ);
        alongX = w > 1e-3F ? windX / w : 0F;
        alongZ = w > 1e-3F ? windZ / w : 1F;
        // the sun from across the drifts, on the side their long slopes face
        lightX = -alongZ * LIGHT_SIDE;
        lightZ = alongX * LIGHT_SIDE;
        for (int i = 0; i < road.boxes; i++) {
            float a0 = Float.MAX_VALUE;
            float a1 = -Float.MAX_VALUE;
            float b0 = Float.MAX_VALUE;
            float b1 = -Float.MAX_VALUE;
            for (int k = 0; k < 4; k++) {
                float x = (k & 1) == 0 ? road.boxX0[i] : road.boxX1[i];
                float z = (k & 2) == 0 ? road.boxZ0[i] : road.boxZ1[i];
                a0 = Math.min(a0, along(x, z));
                a1 = Math.max(a1, along(x, z));
                b0 = Math.min(b0, across(x, z));
                b1 = Math.max(b1, across(x, z));
            }
            for (int ia = (int) Math.floor(a0 / ALONG) - 1; ia <= (int) Math.floor(a1 / ALONG) + 1; ia++) {
                for (int ib = (int) Math.floor(b0 / ACROSS) - 1; ib <= (int) Math.floor(b1 / ACROSS) + 1; ib++) {
                    float ma = (ia + 0.5F) * ALONG;
                    float mb = (ib + 0.5F) * ACROSS;
                    float x = ma * alongX - mb * alongZ;
                    float z = ma * alongZ + mb * alongX;
                    if (x >= road.boxX0[i] && x <= road.boxX1[i] && z >= road.boxZ0[i] && z <= road.boxZ1[i]) {
                        for (int k = 0; k < 4; k++) {
                            roads.add(key(ia + (k & 1), ib + (k >> 1)));
                        }
                    }
                }
            }
        }
        for (int t = 0; t < r.bumps; t++) {
            bump(r, 3 * t);
        }
    }

    /** The grid corners whose facets reach the raised road's triangle whose corners start at {@code at}: how high it stands there. */
    private void bump(RaceView r, int at) {
        float a0 = Float.MAX_VALUE;
        float a1 = -Float.MAX_VALUE;
        float b0 = Float.MAX_VALUE;
        float b1 = -Float.MAX_VALUE;
        for (int c = at; c < at + 3; c++) {
            a0 = Math.min(a0, along(r.bumpX[c], r.bumpZ[c]));
            a1 = Math.max(a1, along(r.bumpX[c], r.bumpZ[c]));
            b0 = Math.min(b0, across(r.bumpX[c], r.bumpZ[c]));
            b1 = Math.max(b1, across(r.bumpX[c], r.bumpZ[c]));
        }
        float reach = 1F + JITTER; // a facet reaches its neighbour's corner, which may lie this far off its place
        for (int ia = (int) Math.floor(a0 / ALONG - reach); ia <= (int) Math.ceil(a1 / ALONG + reach); ia++) {
            for (int ib = (int) Math.floor(b0 / ACROSS - reach); ib <= (int) Math.ceil(b1 / ACROSS + reach); ib++) {
                float high = 0F;
                for (int i = -BUMP_LOOKS; i <= BUMP_LOOKS; i++) {
                    for (int j = -BUMP_LOOKS; j <= BUMP_LOOKS; j++) {
                        float a = (ia + i * reach / BUMP_LOOKS) * ALONG;
                        float b = (ib + j * reach / BUMP_LOOKS) * ACROSS;
                        high = Math.max(high, raised(r, at, a * alongX - b * alongZ, a * alongZ + b * alongX));
                    }
                }
                for (int c = at; c < at + 3; c++) { // its own corners, where its highest is
                    if (Math.abs(along(r.bumpX[c], r.bumpZ[c]) / ALONG - ia) <= reach
                            && Math.abs(across(r.bumpX[c], r.bumpZ[c]) / ACROSS - ib) <= reach) {
                        high = Math.max(high, GROUND - r.bumpY[c]);
                    }
                }
                if (high > 0F) {
                    bumped.merge(key(ia, ib), high, Math::max);
                }
            }
        }
    }

    /** How high above the ground the triangle whose corners start at {@code at} stands at {@code (x, z)}: 0 off it. */
    private static float raised(RaceView r, int at, float x, float z) {
        float x0 = r.bumpX[at];
        float z0 = r.bumpZ[at];
        float ux = r.bumpX[at + 1] - x0;
        float uz = r.bumpZ[at + 1] - z0;
        float vx = r.bumpX[at + 2] - x0;
        float vz = r.bumpZ[at + 2] - z0;
        float d = ux * vz - uz * vx;
        if (Math.abs(d) < 1F) {
            return 0F; // edge on from above (a wall): its corners count
        }
        float s = ((x - x0) * vz - (z - z0) * vx) / d;
        float t = ((z - z0) * ux - (x - x0) * uz) / d;
        if (s < 0F || t < 0F || s + t > 1F) {
            return 0F;
        }
        float y = r.bumpY[at] + s * (r.bumpY[at + 1] - r.bumpY[at]) + t * (r.bumpY[at + 2] - r.bumpY[at]);
        return Math.max(0F, GROUND - y);
    }

    /** True if the snow at {@code (x, z)} lies over the stage's raised road ({@link #OVER_BUMP}). */
    boolean overBump(float x, float z) {
        if (bumped.isEmpty()) {
            return false;
        }
        int ia = (int) Math.floor(along(x, z) / ALONG);
        int ib = (int) Math.floor(across(x, z) / ACROSS);
        for (int k = 0; k < 4; k++) {
            if (bumped.containsKey(key(ia + (k & 1), ib + (k >> 1)))) {
                return true;
            }
        }
        return false;
    }

    void stop() {
        roads.clear();
        bumped.clear();
    }

    /** The bed lies {@code deepNow} units deep; the stage shows its ground in {@code rgb} (the snow's white, in its light). */
    void tick(float deepNow, int rgb) {
        deep = deepNow;
        float luma = ((rgb >> 16 & 0xff) * 3 + (rgb >> 8 & 0xff) * 6 + (rgb & 0xff)) / 10F;
        light = Math.max(0.05F, Math.min(1F, luma / DAYLIGHT));
    }

    /** The snow's white, as the picture has it by day: every colour of the snow is worked out from it and shown by {@link #show}. */
    int white() {
        return WHITE;
    }

    /**
     * Snow colour {@code rgb}, as the picture has it by day, as the stage
     * shows it at {@code (x, y, z)}: in the stage's light as one level for
     * every colour (the snow keeps the picture's blues; a night dims it),
     * faded into the stage's fog.
     */
    int show(Canvas canvas, int rgb, float x, float y, float z) {
        return canvas.shown(light >= 1F ? rgb : Rgb.times(rgb, light), x, y, z);
    }

    /** A car's shadow on the snow in the stage's light, as {@link #show} has it before the fog (the game fades a shadow itself). */
    int shadow() {
        return light >= 1F ? CAR_SHADOW : Rgb.times(CAR_SHADOW, light);
    }

    /** True if {@code (x, z)} lies on a road. */
    boolean road(float x, float z) {
        return road != null && road.on(x, z);
    }

    private static float along(float x, float z) {
        return x * alongX + z * alongZ;
    }

    private static float across(float x, float z) {
        return z * alongX - x * alongZ;
    }

    /**
     * How high the bed's top stands at {@code (x, z)} in a bed
     * {@code deepNow} deep: on the drift there, as the wind cut it.
     */
    static float top(float x, float z, float deepNow) {
        float a = along(x, z);
        float b = across(x, z) + BEND * (smooth(a / BENDS, 74) * 2F - 1F);
        float p = b / DRIFT_GAP;
        int k = (int) Math.floor(p);
        float t = p - k;
        float crest = CREST + CREST_MORE * (Fall.hash(k, 0, 71) - 0.5F) * 2F;
        float s = t < crest ? t / crest : (1F - t) / (1F - crest);
        // the ridge rises and dies away along itself
        float high = 0.25F + 0.75F * smooth(a / (DRIFT_LONG * (0.7F + 0.6F * Fall.hash(k, 0, 72))) + 17F * Fall.hash(k, 0, 73), k);
        return deepNow * (LOWEST + (1F - LOWEST) * s * high);
    }

    /** Smooth noise along one way, 0 to 1, a new value at each whole {@code u} ({@code seed} picks which). */
    private static float smooth(float u, int seed) {
        int i = (int) Math.floor(u);
        float f = u - i;
        f = f * f * (3F - 2F * f);
        float h0 = Fall.hash(i, seed, 75);
        return h0 + (Fall.hash(i + 1, seed, 75) - h0) * f;
    }

    /** The bed's top at grid corner {@code (ia, ib)}: its drift's, a little off, packed down on a road, over the raised road. */
    private float corner(int ia, int ib, float x, float z, boolean packed) {
        float h = top(x, z, deep) + deep * ROUGH * (Fall.hash(ia, ib, 41) - 0.5F) * 2F;
        if (packed) {
            float lvl = level(deep);
            h = lvl + (h - lvl) * ROAD_RELIEF;
        }
        h = Math.max(0F, Math.min(deep, h));
        Float bump = bumped.isEmpty() ? null : bumped.get(key(ia, ib));
        return bump == null ? h : Math.max(h, bump + deep * OVER_BUMP);
    }

    /* a facet's corners for {@link #height}: x, z and height of 00, 10, 01, 11 */
    private final float[] hx = new float[4];
    private final float[] hz = new float[4];
    private final float[] hh = new float[4];

    /**
     * How high the bed's top stands at {@code (x, z)} as its facets are
     * drawn: on the facet over that place, so what must meet the bed there
     * (a face across a trench's end) does; the drift's own height if no facet
     * is found.
     */
    float height(float x, float z) {
        int a0 = (int) Math.floor(along(x, z) / ALONG);
        int b0 = (int) Math.floor(across(x, z) / ACROSS);
        // the corners lie up to a quarter of a facet off the grid: the facet over a place is this one or a neighbour
        for (int ia = a0 - 1; ia <= a0 + 1; ia++) {
            for (int ib = b0 - 1; ib <= b0 + 1; ib++) {
                for (int k = 0; k < 4; k++) {
                    int a = ia + (k & 1);
                    int b = ib + (k >> 1);
                    float ca = (a + JITTER * 2F * (Fall.hash(a, b, 43) - 0.5F)) * ALONG;
                    float cb = (b + JITTER * 2F * (Fall.hash(a, b, 44) - 0.5F)) * ACROSS;
                    hx[k] = ca * alongX - cb * alongZ;
                    hz[k] = ca * alongZ + cb * alongX;
                    hh[k] = corner(a, b, hx[k], hz[k], !roads.isEmpty() && roads.contains(key(a, b)));
                }
                // its two triangles, split as facet() splits it
                boolean split = Fall.hash(ia, ib, 42) < 0.5F;
                float h = split ? onTriangle(x, z, 0, 1, 3) : onTriangle(x, z, 0, 1, 2);
                if (Float.isNaN(h)) {
                    h = split ? onTriangle(x, z, 0, 3, 2) : onTriangle(x, z, 1, 3, 2);
                }
                if (!Float.isNaN(h)) {
                    return h;
                }
            }
        }
        return Math.max(0F, Math.min(deep, top(x, z, deep)));
    }

    /** The height at {@code (x, z)} on the triangle through {@link #height}'s corners {@code a, b, q}; NaN if it lies outside. */
    private float onTriangle(float x, float z, int a, int b, int q) {
        float ex = hx[b] - hx[a];
        float ez = hz[b] - hz[a];
        float fx = hx[q] - hx[a];
        float fz = hz[q] - hz[a];
        float d = ex * fz - ez * fx;
        if (Math.abs(d) < 1e-6F) {
            return Float.NaN;
        }
        float px = x - hx[a];
        float pz = z - hz[a];
        float s = (px * fz - pz * fx) / d;
        float t = (ex * pz - ez * px) / d;
        if (s < -1e-4F || t < -1e-4F || s + t > 1F + 1e-4F) {
            return Float.NaN;
        }
        return hh[a] + (hh[b] - hh[a]) * s + (hh[q] - hh[a]) * t;
    }

    /** The bed's top as it lies on the whole in a bed {@code deepNow} deep: where the roads' ruts lie and the trails are cut from. */
    static float level(float deepNow) {
        return deepNow * LEVEL_UP;
    }

    /** The colours of the most lit and the most shaded snow, the snow's white being {@code white}. */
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
        int lit = lit(WHITE);
        int shade = shade(WHITE);
        float lx = eye.look[0];
        float lz = eye.look[2];
        float ll = (float) Math.sqrt(lx * lx + lz * lz);
        lx = ll > 1e-3F ? lx / ll : 0F;
        lz = ll > 1e-3F ? lz / ll : 0F;
        float ea = along(eye.eyeX, eye.eyeZ);
        float eb = across(eye.eyeX, eye.eyeZ);
        int ia0 = (int) Math.floor((ea - SEEN) / ALONG);
        int ia1 = (int) Math.floor((ea + SEEN) / ALONG);
        int ib0 = (int) Math.floor((eb - SEEN) / ACROSS);
        int ib1 = (int) Math.floor((eb + SEEN) / ACROSS);
        int count = 0;
        for (int ia = ia0; ia <= ia1; ia++) {
            float ma = (ia + 0.5F) * ALONG;
            for (int ib = ib0; ib <= ib1; ib++) {
                float mb = (ib + 0.5F) * ACROSS;
                float mx = ma * alongX - mb * alongZ;
                float mz = ma * alongZ + mb * alongX;
                float rx = mx - eye.eyeX;
                float rz = mz - eye.eyeZ;
                float d = rx * rx + rz * rz;
                if (d > SEEN * SEEN || rx * lx + rz * lz < -ALONG || Craters.SEEN.near(mx, mz, ALONG / 2F)) {
                    continue;
                }
                if (count == inView.length) {
                    inView = Arrays.copyOf(inView, count * 2);
                }
                // its place in the grid in the low bits (each well inside 16 bits about the eye's)
                inView[count++] = (long) Float.floatToIntBits(d) << 32 | (ia - ia0) << 16 | (ib - ib0);
            }
        }
        Arrays.sort(inView, 0, count);
        for (int n = count - 1; n >= 0; n--) {
            int ia = ia0 + (int) (inView[n] >>> 16 & 0xffff);
            int ib = ib0 + (int) (inView[n] & 0xffff);
            float far = (float) Math.sqrt(Float.intBitsToFloat((int) (inView[n] >>> 32)));
            facet(canvas, eye, ia, ib, far, lit, shade);
        }
        canvas.dither(1F);
    }

    private void facet(Canvas canvas, Ahead eye, int ia, int ib, float far, int lit, int shade) {
        for (int k = 0; k < 4; k++) {
            int a = ia + (k & 1);
            int b = ib + (k >> 1);
            float ca = (a + JITTER * 2F * (Fall.hash(a, b, 43) - 0.5F)) * ALONG;
            float cb = (b + JITTER * 2F * (Fall.hash(a, b, 44) - 0.5F)) * ACROSS;
            sx[k] = ca * alongX - cb * alongZ;
            sz[k] = ca * alongZ + cb * alongX;
            sh[k] = corner(a, b, sx[k], sz[k], !roads.isEmpty() && roads.contains(key(a, b)));
        }
        // no holes over the stage's raised road: the bed lies over it there, and no channel is cut on it
        mayHole = holes > 0 && (bumped.isEmpty() || !bumped.containsKey(key(ia, ib))
                && !bumped.containsKey(key(ia + 1, ib)) && !bumped.containsKey(key(ia, ib + 1))
                && !bumped.containsKey(key(ia + 1, ib + 1)));
        canvas.dither(Math.min(1F, (SEEN - far) / FADE));
        if (Fall.hash(ia, ib, 42) < 0.5F) {
            // split from corner 00 to 11
            triangle(canvas, eye, 0, 1, 3, lit, shade);
            triangle(canvas, eye, 0, 3, 2, lit, shade);
        } else {
            triangle(canvas, eye, 0, 1, 2, lit, shade);
            triangle(canvas, eye, 1, 3, 2, lit, shade);
        }
    }

    /** A facet through corners {@code a, b, q} of the square, lit by its slope (made steeper); the holes cut out of it. */
    private void triangle(Canvas canvas, Ahead eye, int a, int b, int q, int lit, int shade) {
        cx[0] = sx[a];
        cy[0] = GROUND - sh[a];
        cz[0] = sz[a];
        cx[1] = sx[b];
        cy[1] = GROUND - sh[b];
        cz[1] = sz[b];
        cx[2] = sx[q];
        cy[2] = GROUND - sh[q];
        cz[2] = sz[q];
        canvas.color(show(canvas, Rgb.mix(shade, lit, facing(sx[a], sh[a], sz[a], sx[b], sh[b], sz[b], sx[q], sh[q],
                sz[q])), (sx[a] + sx[b] + sx[q]) / 3F, GROUND, (sz[a] + sz[b] + sz[q]) / 3F));
        if (mayHole && holed(a, b, q)) {
            if (drawLeft(canvas, eye, a, b, q)) {
                drawnFacets++;
            }
        } else if (eye.world(canvas, cx, cy, cz, 3)) {
            drawnFacets++;
        }
    }

    /* ------------------------------------------------------------ holes */

    /** Holes cut in one frame at most; past them the trenches are drawn over the bed, as with no holes. */
    private static final int MOST_HOLES = 1024;
    /** A piece of a facet with less than this twice its area (square units) is left out: a sliver along an edge, none of it seen. */
    private static final float SLIVER = 1F;
    /**
     * The holes the trenches cut in the bed this frame ({@link #hole}):
     * four corners each, turning anticlockwise in (x, z), and the box round
     * each (least x, least z, most x, most z).
     */
    private final float[] holeX = new float[MOST_HOLES * 4];
    private final float[] holeZ = new float[MOST_HOLES * 4];
    private final float[] holeBox = new float[MOST_HOLES * 4];
    private int holes;
    /** Whether holes may be cut in the facet being drawn. */
    private boolean mayHole;
    /** Holes cut this frame (for a check). */
    int cutHoles;
    /* the holes over the facet being drawn */
    private int[] over = new int[64];
    private int overs;
    /* the triangles left of the facet being drawn as the holes are cut out of it (x, z of three corners each), and the next round's */
    private float[] left = new float[6 * 16];
    private int lefts;
    private float[] next = new float[6 * 16];
    private int nexts;
    /* a triangle being cut: its corners, the part of it under the hole (twice, for the clipping), and each edge's corner across */
    private final float[] tx = new float[3];
    private final float[] tz = new float[3];
    private final float[] ux = new float[8];
    private final float[] uz = new float[8];
    private final float[] vx = new float[8];
    private final float[] vz = new float[8];
    private final int[] farOut = new int[8];
    private final float[] px = new float[3];
    private final float[] py = new float[3];
    private final float[] pz = new float[3];

    /** No holes in the bed (as the checks draw it, and as each frame starts). */
    void clearHoles() {
        holes = 0;
        cutHoles = 0;
    }

    /**
     * Cuts the bed away this frame inside the outline through
     * {@code (x[k], z[k])}, k from 0 to 3, in either turning order: a
     * trench's floor, so that the bed does not lie under the trench drawn
     * after it, as the snow dug out of a trench is not there. None if the
     * outline is not convex (a trail turned too sharply), has no area, or a
     * frame has cut {@link #MOST_HOLES} already: the trench is drawn over
     * the bed there, as it always was.
     */
    void hole(float[] x, float[] z) {
        if (holes == MOST_HOLES) {
            return;
        }
        float twice = 0F;
        for (int k = 0; k < 4; k++) {
            int n = (k + 1) & 3;
            twice += x[k] * z[n] - x[n] * z[k];
        }
        if (Math.abs(twice) < 2F) {
            return;
        }
        int at = holes * 4;
        for (int k = 0; k < 4; k++) {
            int from = twice < 0F ? 3 - k : k;
            holeX[at + k] = x[from];
            holeZ[at + k] = z[from];
        }
        for (int k = 0; k < 4; k++) {
            int a = at + k;
            int b = at + ((k + 1) & 3);
            int c = at + ((k + 2) & 3);
            if ((holeX[b] - holeX[a]) * (holeZ[c] - holeZ[b]) - (holeZ[b] - holeZ[a]) * (holeX[c] - holeX[b]) < 0F) {
                return; // a corner turns the other way: not convex
            }
        }
        holeBox[at] = Math.min(Math.min(holeX[at], holeX[at + 1]), Math.min(holeX[at + 2], holeX[at + 3]));
        holeBox[at + 1] = Math.min(Math.min(holeZ[at], holeZ[at + 1]), Math.min(holeZ[at + 2], holeZ[at + 3]));
        holeBox[at + 2] = Math.max(Math.max(holeX[at], holeX[at + 1]), Math.max(holeX[at + 2], holeX[at + 3]));
        holeBox[at + 3] = Math.max(Math.max(holeZ[at], holeZ[at + 1]), Math.max(holeZ[at + 2], holeZ[at + 3]));
        holes++;
        cutHoles++;
    }

    /** True if a hole lies over the facet through corners {@code a, b, q}: they are listed in {@link #over}. */
    private boolean holed(int a, int b, int q) {
        float x0 = Math.min(sx[a], Math.min(sx[b], sx[q]));
        float x1 = Math.max(sx[a], Math.max(sx[b], sx[q]));
        float z0 = Math.min(sz[a], Math.min(sz[b], sz[q]));
        float z1 = Math.max(sz[a], Math.max(sz[b], sz[q]));
        overs = 0;
        for (int h = 0; h < holes; h++) {
            int at = h * 4;
            if (holeBox[at] <= x1 && holeBox[at + 2] >= x0 && holeBox[at + 1] <= z1 && holeBox[at + 3] >= z0) {
                if (overs == over.length) {
                    over = Arrays.copyOf(over, overs * 2);
                }
                over[overs++] = h;
            }
        }
        return overs > 0;
    }

    /**
     * Draws what is left of the facet through corners {@code a, b, q} once
     * the holes over it ({@link #over}) are cut out, in triangles at the
     * facet's own slope; true if any of it was drawn. The triangles meet
     * corner to corner, among themselves and with the next facet's (each
     * point where a hole's side crosses an edge is worked out from the edge
     * the same way from either side), so no pixel between them is left
     * unfilled.
     */
    private boolean drawLeft(Canvas canvas, Ahead eye, int a, int b, int q) {
        float ex = sx[b] - sx[a];
        float ez = sz[b] - sz[a];
        float fx = sx[q] - sx[a];
        float fz = sz[q] - sz[a];
        float d = ex * fz - ez * fx;
        if (Math.abs(d) < 1F) {
            return eye.world(canvas, cx, cy, cz, 3); // edge on from above: left whole
        }
        // the facet's height over the ground at (x, z): sh[a] + slopeX (x - sx[a]) + slopeZ (z - sz[a])
        float slopeX = ((sh[b] - sh[a]) * fz - (sh[q] - sh[a]) * ez) / d;
        float slopeZ = ((sh[q] - sh[a]) * ex - (sh[b] - sh[a]) * fx) / d;
        lefts = 0;
        int first = d > 0F ? b : q; // anticlockwise
        int second = d > 0F ? q : b;
        left = put(left, lefts++, sx[a], sz[a], sx[first], sz[first], sx[second], sz[second]);
        for (int o = 0; o < overs && lefts > 0; o++) {
            nexts = 0;
            for (int t = 0; t < lefts; t++) {
                cut(t, over[o] * 4);
            }
            float[] swap = left;
            left = next;
            next = swap;
            lefts = nexts;
        }
        boolean drawn = false;
        for (int t = 0; t < lefts; t++) {
            for (int k = 0; k < 3; k++) {
                px[k] = left[t * 6 + k * 2];
                pz[k] = left[t * 6 + k * 2 + 1];
                py[k] = GROUND - (sh[a] + slopeX * (px[k] - sx[a]) + slopeZ * (pz[k] - sz[a]));
            }
            drawn |= eye.world(canvas, px, py, pz, 3);
        }
        return drawn;
    }

    /** {@code to} with triangle {@code t} set to these corners (grown if it has no room). */
    private static float[] put(float[] to, int t, float x0, float z0, float x1, float z1, float x2, float z2) {
        float[] o = t * 6 + 6 > to.length ? Arrays.copyOf(to, to.length * 2) : to;
        o[t * 6] = x0;
        o[t * 6 + 1] = z0;
        o[t * 6 + 2] = x1;
        o[t * 6 + 3] = z1;
        o[t * 6 + 4] = x2;
        o[t * 6 + 5] = z2;
        return o;
    }

    /**
     * Cuts the hole whose corners start at {@code hat} out of triangle
     * {@code t} of {@link #left} (anticlockwise), adding what is left of it
     * to {@link #next}: the part of it under the hole worked out, then the
     * ring round that part tiled by triangles from their corners alone,
     * each side of the part under the hole with the triangle's corner
     * farthest out across it, and between two such corners the triangle's
     * edges with the part's corner between. If the tiling does not come out
     * (a sliver of a triangle, a point where the numbers fail), the
     * triangle is kept whole: the trench is drawn over it, as with no hole.
     */
    private void cut(int t, int hat) {
        for (int k = 0; k < 3; k++) {
            tx[k] = left[t * 6 + k * 2];
            tz[k] = left[t * 6 + k * 2 + 1];
        }
        float x0 = Math.min(tx[0], Math.min(tx[1], tx[2]));
        float x1 = Math.max(tx[0], Math.max(tx[1], tx[2]));
        float z0 = Math.min(tz[0], Math.min(tz[1], tz[2]));
        float z1 = Math.max(tz[0], Math.max(tz[1], tz[2]));
        if (holeBox[hat] > x1 || holeBox[hat + 2] < x0 || holeBox[hat + 1] > z1 || holeBox[hat + 3] < z0) {
            keep();
            return;
        }
        // the part of the triangle under the hole: the triangle clipped to each of the hole's sides
        int n = 3;
        System.arraycopy(tx, 0, ux, 0, 3);
        System.arraycopy(tz, 0, uz, 0, 3);
        for (int e = 0; e < 4 && n >= 3; e++) {
            n = inside(ux, uz, n, holeX[hat + e], holeZ[hat + e], holeX[hat + ((e + 1) & 3)],
                    holeZ[hat + ((e + 1) & 3)], vx, vz);
            System.arraycopy(vx, 0, ux, 0, n);
            System.arraycopy(vz, 0, uz, 0, n);
        }
        float whole = twiceArea(tx, tz, 3);
        float under = n >= 3 ? twiceArea(ux, uz, n) : 0F;
        if (under < SLIVER) {
            keep(); // the hole only touches it
            return;
        }
        if (under > whole - SLIVER) {
            return; // all under the hole
        }
        // each side of the part under the hole, and the triangle's corner farthest out across it
        for (int j = 0; j < n; j++) {
            int k = j + 1 == n ? 0 : j + 1;
            float nx = uz[k] - uz[j]; // out of the part, to the right of its anticlockwise side
            float nz = ux[j] - ux[k];
            int best = 0;
            float most = tx[0] * nx + tz[0] * nz;
            for (int c = 1; c < 3; c++) {
                float o = tx[c] * nx + tz[c] * nz;
                if (o > most) {
                    most = o;
                    best = c;
                }
            }
            farOut[j] = best;
        }
        int start = nexts;
        float tiled = 0F;
        int turns = 0;
        boolean fails = false;
        for (int j = 0; j < n && !fails; j++) {
            int k = j + 1 == n ? 0 : j + 1;
            // the side with its corner across
            float s = tile(ux[k], uz[k], ux[j], uz[j], tx[farOut[j]], tz[farOut[j]]);
            // at the part's corner k, the triangle's edges from the corner across side j to the one across side k
            for (int c = farOut[j]; c != farOut[k] && !fails; c = c == 2 ? 0 : c + 1) {
                int c2 = c == 2 ? 0 : c + 1;
                float s2 = tile(tx[c], tz[c], tx[c2], tz[c2], ux[k], uz[k]);
                fails = s2 < -SLIVER || ++turns > 3;
                tiled += Math.max(0F, s2);
            }
            fails |= s < -SLIVER;
            tiled += Math.max(0F, s);
        }
        if (fails || turns != 3 || Math.abs(tiled - (whole - under)) > 0.01F * whole + 2F * SLIVER) {
            nexts = start; // it did not come out: kept whole
            keep();
        }
    }

    /** Keeps triangle corners {@link #tx}, {@link #tz} whole in {@link #next}. */
    private void keep() {
        next = put(next, nexts++, tx[0], tz[0], tx[1], tz[1], tx[2], tz[2]);
    }

    /** Adds the triangle through these corners to {@link #next} unless it is a sliver; twice its area (anticlockwise positive). */
    private float tile(float x0, float z0, float x1, float z1, float x2, float z2) {
        float twice = (x1 - x0) * (z2 - z0) - (z1 - z0) * (x2 - x0);
        if (twice >= SLIVER) {
            next = put(next, nexts++, x0, z0, x1, z1, x2, z2);
        }
        return twice;
    }

    /** Twice the area of the polygon through the first {@code n} corners (anticlockwise positive). */
    private static float twiceArea(float[] x, float[] z, int n) {
        float twice = 0F;
        for (int i = 0; i < n; i++) {
            int j = i + 1 == n ? 0 : i + 1;
            twice += x[i] * z[j] - x[j] * z[i];
        }
        return twice;
    }

    /**
     * The first {@code n} corners of a convex polygon clipped to the left of
     * the line from {@code (ax, az)} to {@code (bx, bz)}, into {@code ox},
     * {@code oz}; how many corners are left. Where an edge crosses the line
     * the point is worked out from the edge's lesser corner (by x, then z),
     * so the polygon on the edge's other side finds it to the bit.
     */
    private static int inside(float[] x, float[] z, int n, float ax, float az, float bx, float bz, float[] ox,
            float[] oz) {
        float ex = bx - ax;
        float ez = bz - az;
        int m = 0;
        for (int i = 0; i < n; i++) {
            int j = i + 1 == n ? 0 : i + 1;
            float si = ex * (z[i] - az) - ez * (x[i] - ax);
            float sj = ex * (z[j] - az) - ez * (x[j] - ax);
            if (si >= 0F) {
                ox[m] = x[i];
                oz[m] = z[i];
                m++;
            }
            if (si >= 0F != sj >= 0F) {
                boolean swap = x[j] < x[i] || x[j] == x[i] && z[j] < z[i];
                int p = swap ? j : i;
                int q = swap ? i : j;
                float sp = swap ? sj : si;
                float f = sp / (sp - (swap ? si : sj));
                ox[m] = x[p] + (x[q] - x[p]) * f;
                oz[m] = z[p] + (z[q] - z[p]) * f;
                m++;
            }
        }
        return m;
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
        float d = (nx * -lightX + ny * -LIGHT_Y + nz * -lightZ) / len;
        return Math.max(0F, Math.min(1F, LEVEL + 1.6F * (d - 0.8F)));
    }

    /**
     * How much a face turned the way of unit normal {@code (nx, up, nz)} (up
     * positive) faces the light, as {@link #facing}: a face that need not
     * turn upwards, such as a block's side.
     */
    static float facingOut(float nx, float up, float nz) {
        float d = nx * -lightX + up * -LIGHT_Y + nz * -lightZ;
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

    private static long key(int ia, int ib) {
        return (long) ia << 32 ^ ib & 0xffffffffL;
    }
}
