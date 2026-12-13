package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import java.util.Arrays;

import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;

/**
 * The snow's bed as a faceted blanket round the eye (the owner, 2026-12-02,
 * picked "A: a deep faceted bed with ruts and berms"; 2026-12-06, "snow must
 * have depth across all the map"; 2026-12-12 picked concept B, sculpted
 * drifts: "Attempt to mimic this snow in as much similarity as possible"):
 * chunky flat-shaded facets in white and blues over the whole map, out to
 * where the stage is drawn to; past {@link #SEEN} in bands of bigger
 * facets, joined with no crack. The wind has cut the bed into tall drifts
 * across its way: ridges {@link #DRIFT_GAP} apart, each a long gentle slope
 * up from the wind to a sharp crest and a steep lee beyond, rising and dying
 * away along its length, over broad swells ({@link #top}); downwind of each
 * road a taller drift lies in its lee ({@link #lee}). The low sun comes from
 * up the wind, so the long slopes lie white and the lees blue. Far off they
 * give way to a plain of big facets in patches of white and blue
 * ({@link #PLAIN_NEAR}). On the roads the traffic has packed it down to
 * {@link #ROAD_SNOW}, so the road lies low between the snow beside it, and
 * {@link SnowRoads} heaps its windrows along the edges. Where the trails cut
 * into it is {@link SnowPress}'s. Where the stage's road is raised (a hump
 * beside it, a bump on it), the snow lies over that too ({@link #OVER_BUMP}),
 * so the bed drawn after the road, as the game draws everything after its
 * flat road pieces, covers it only where it lies on it. Looks only.
 * <p>
 * Its shading is worked out as if the facets were {@link #SHOWS} times
 * steeper, as snow in a low sun shows its facets more than its height alone
 * would.
 */
final class SnowField {

    /**
     * A facet is this long along the drifts and this wide across them; each corner lies up to this share of one off
     * its place: chunky, uneven triangles of about 60 to 140 units near the car, as concept B's are some way out (the
     * owner, 2026-12-12, picked it: "It is chunky"; its nearest are about half that).
     */
    static final float ALONG = 90F;
    static final float ACROSS = 60F;
    static final float JITTER = 0.3F;
    private static final float DIAGONAL = (float) Math.sqrt(ALONG * ALONG + ACROSS * ACROSS);
    /**
     * The facets are {@link #ALONG} by {@link #ACROSS} out to this far. Past
     * it, each time {@link #REACH_GROWS} times as far, they are twice as long
     * and as wide (bands 1, 2 and on, at most {@link #BANDS}): far off they
     * are bigger on the screen, as the picture's far facets are, and the
     * whole map takes a few hundred facets more.
     */
    static final float SEEN = 3000F;
    static final float REACH_GROWS = 1.4142135F;
    static final int BANDS = 7;
    /** How far out each band's facets are drawn ({@link #SEEN} for band 0's). */
    private static final float[] REACHES = new float[BANDS + 1];

    static {
        for (int band = 0; band <= BANDS; band++) {
            REACHES[band] = SEEN * (float) Math.pow(REACH_GROWS, band);
        }
    }

    /**
     * Within this of the eye every facet is band 0's and meets the facets
     * about it corner to corner: none has a corner moved onto a bigger
     * facet's side, so each lies as its corners are (a road packed as its
     * corners on it are).
     */
    static final float FINE = SEEN - 4F * DIAGONAL;

    /** The game draws a stage's pieces out to this many times where its fog starts (the fog's eighth band, {@code Medium.fade[7]}): the bed goes as far. */
    static final float FOG_ENDS = 4.5F;
    /**
     * Past this far from the eye the drifts give way, by {@link #PLAIN_FAR},
     * to the far plain: each corner of a far facet as high as it falls,
     * between {@link #PLAIN_LOW} and {@link #PLAIN_LOW} + {@link #PLAIN_MORE} of the bed's depth, so the far facets
     * lie in patches of white and blue, as the picture's do, not in rows.
     */
    static final float PLAIN_NEAR = 0.8F * SEEN;
    static final float PLAIN_FAR = 2F * SEEN;
    static final float PLAIN_LOW = 0.7F;
    static final float PLAIN_MORE = 0.9F;
    /** A far facet is shaded as if this share as steep as one of band 0's of its tilt (it is that many times bigger). */
    static final float FAR_SHOWS = 0.5F;
    /**
     * Past {@link #SOFT_NEAR} the facets' shades lie nearer level snow's,
     * down to {@link #SOFTEST} of the way at {@link #SOFT_FAR} and on, as
     * the picture's far snow lies in soft patches: the air between.
     */
    static final float SOFT_NEAR = 1500F;
    static final float SOFT_FAR = 2F * SEEN;
    static final float SOFTEST = 0.5F;
    /** Where the fog starts as drawn, units, while no stage has said: stage 1's in snow. */
    private static final float FOG_FROM = 3000F;
    /** The facets' shading is worked out as if they were this many times steeper. */
    static final float SHOWS = 2.2F;
    /** The bed's top on the whole lies this share of its depth up: the drifts' mean, where the checks look (what is pressed or heaped stands on the bed's own {@link #height}). */
    static final float LEVEL_UP = 1.1F;
    /**
     * Concept B's drifts, in shares of the bed's depth {@code d} (24 units at the snow's cap): between them the bed
     * lies {@link #BASE} d up, give or take {@link #SWELL} d over broad swells {@link #SWELLS} across; the wind has
     * cut ridges across its way {@link #DRIFT_GAP} apart, each rising over {@link #RISE} of the gap as {@code
     * (t / RISE)^RISE_POWER} to a sharp crest and falling to the next trough as {@code 1 - u^FALL_POWER}: a long
     * gentle slope up from the wind, a steep lee beyond, as wind-cut snow lies (the owner, 2026-12-10: "it can be a
     * little bit mimicking the waves"; 2026-12-12 picked concept B: "Attempt to mimic this snow in as much
     * similarity as possible"). A crest stands up to {@link #DRIFT_UP} d over the bed, as high as its ridge has
     * risen along its length ({@link #CREST_LEAST} to all of it, over about {@link #DRIFT_LONG}): crests of 55 to 64
     * units at the cap, troughs of 14 to 24.
     */
    static final float BASE = 0.78F;
    static final float SWELL = 0.2F;
    static final float SWELLS = 2700F;
    static final float DRIFT_GAP = 11F * ACROSS;
    static final float RISE = 0.8F;
    static final float RISE_MORE = 0.04F;
    static final float RISE_POWER = 1.6F;
    static final float FALL_POWER = 0.7F;
    static final float DRIFT_UP = 1.7F;
    static final float CREST_LEAST = 0.2F;
    /** A ridge rises and dies away along itself over about this far; it bends this far to either side over {@link #BENDS}. */
    static final float DRIFT_LONG = 1100F;
    static final float BEND = 150F;
    static final float BENDS = 2200F;
    /** And wanders this far to either side over {@link #WIGGLES}, so no two ridges run side by side for long. */
    static final float WIGGLE = 90F;
    static final float WIGGLES = 520F;
    /** Each corner's height is off its drift's by up to this share of the bed's depth, so no two facets are alike. */
    static final float ROUGH = 0.05F;
    /** No snow stands higher than this share of the bed's depth (78 units, 1.3 m, at the cap). */
    static final float HIGHEST = 3.25F;
    /**
     * On a road the traffic has packed the snow down to this many units over the ground, so the road lies low
     * between the snow beside it, as concept B's does (the owner, 2026-12-12: "I also like how the road is lower
     * than the rest of the track").
     */
    static final float ROAD_SNOW = 3F;
    /**
     * Downwind of a road the snow blown off it lies in a drift up to {@link #LEE} d higher than the bed: rising from
     * {@link #LEE_FROM} units past the road to its highest at {@link #LEE_PEAK} and gone by {@link #LEE_GONE}, in
     * lumps of {@link #LEE_LUMP} (concept B's drift in the lee of the road's windrow, up to about 1.2 m).
     */
    static final float LEE = 1.2F;
    static final float LEE_FROM = 40F;
    static final float LEE_PEAK = 200F;
    static final float LEE_GONE = 520F;
    static final float LEE_LUMP = 260F;
    /** The lee is worked out once a race in cells this big (more, on a stage too big for {@link #LEE_CELLS} of them), looking upwind every {@link #LEE_STEP}. */
    static final float LEE_CELL = 40F;
    static final int LEE_CELLS = 1 << 21;
    static final float LEE_STEP = 30F;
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
    static final int SHADOW = 0xaec3e4;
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
    /**
     * In a darker stage's light the snow takes this share of the light's own colour (the stage's ground, graded
     * to the snow's white, against that white), the rest one level for every colour: under a night 10's purple
     * sky the snow is a dim violet-blue, not grey ("the purple sky and gray snow make the surface feel less like
     * snow", the other AI, 11 Dec 2026), and only a little of it: at 0.35 the other AI saw a purple "effect"
     * (11 Dec 2026). By day the snow keeps the picture's blues.
     */
    static final float NIGHT_HUE = 0.2F;
    /** A car's shadow on the snow, as the picture has it by day: the trench's shaded blue, darker. */
    static final int CAR_SHADOW = 0x86a5ca;
    /** Snow lies this share of the bed's depth deep over the stage's raised road, over its highest within each facet. */
    static final float OVER_BUMP = 0.5F;
    /** The raised road is looked for this many places across each facet, each way, about a corner. */
    private static final int BUMP_LOOKS = 4;

    /**
     * The grid corners of the facets whose middle is on a road, and those
     * on a road themselves, by their place in the grid: packed down. A corner, not a facet, is packed, so a
     * facet beside the road slopes from the packed snow up to the bed's
     * with no seam between them.
     */
    private final CellMap<Boolean> roads = new CellMap<>(4096);
    /**
     * The grid corners about the stage's raised road (RaceView.bumps), by
     * their place in the grid: how high above the ground the highest of it
     * stands within the facets that meet there, so the snow laid over it
     * from those corners covers it everywhere.
     */
    private final CellMap<float[]> bumped = new CellMap<>(256);
    private SnowRoads road;
    private float deep = SnowBed.THIN;
    private float light = 1F;
    /* each channel's share of the snow's colour in the stage's light (all three {@link #light} by day) */
    private float lightRed = 1F;
    private float lightGreen = 1F;
    private float lightBlue = 1F;
    /* the drifts' way (across the wind) and across them (with it), as the race started */
    private static float alongX = 1F;
    private static float alongZ;
    private final float[] cx = new float[3];
    private final float[] cy = new float[3];
    private final float[] cz = new float[3];
    /** Corners of the facet being drawn: x, z and height of 00, 10, 01, 11 (and more to work with, {@link #drawn}). */
    private final float[] sx = new float[8 + 2 * BANDS];
    private final float[] sz = new float[8 + 2 * BANDS];
    private final float[] sh = new float[8 + 2 * BANDS];
    /** The facet being drawn is shaded as if it were this many times steeper ({@link #SHOWS}; a far one, bigger, more), and its shade this share of the way from level snow's ({@link #SOFTEST}). */
    private float shows = SHOWS;
    private float soft = 1F;
    /** Where the eye is this frame, for where the drifts give way to the far plain ({@link #bedTop}). */
    private float farX;
    private float farZ;
    /** The facets in view this frame, by their distance from the eye, the farthest drawn first: the distance's bits and the facet's place in {@link #viewBand} and on. */
    private long[] inView = new long[2048];
    /* each facet in view: its band and its place in that band's grid (in facets of that band) */
    private int[] viewBand = new int[2048];
    private int[] viewA = new int[2048];
    private int[] viewB = new int[2048];
    private int count;
    /** How far out the bed is drawn: as far as the stage is ({@link #fogFrom}). */
    private float farthest = FOG_ENDS * FOG_FROM;
    /* the frame being drawn: how far out, the band of its biggest facets, the eye in the drifts' frame, which way it looks */
    private float reach;
    private int top;
    private float eyeA;
    private float eyeB;
    private float lookX;
    private float lookZ;
    private float rightX;
    private float rightZ;
    /** How far to either side of the way the eye looks a facet may be seen, per unit ahead ({@link #keptSideways}). */
    private float sideways = 3F;

    /**
     * How far to either side of the way the eye looks the snow is kept, per unit ahead: as far as the picture and
     * the margin kept about it for the frames between ticks reach ({@link DrawQueue#reach}: 480 pixels each side
     * over the game's focus, so a camera turning between ticks finds the snow there, not the sky), and a little
     * ({@link #KEPT_MORE}). The focus is the camera's own: a split race keeps the stage select's fly-round's, as
     * much as two and a half times as wide (the card's frames, 2026-12-12: a pane's right third bare). Never less
     * than the picture's shape {@code aspect} gives ({@link #KEPT_WIDER}: the card's frames in a fast turn,
     * 2026-12-12, showed the sky at the side with less).
     */
    static float keptSideways(DrawQueue queue) {
        float shape = 0.9F * queue.aspect() * KEPT_WIDER;
        float reach = queue.sideways();
        return Float.isNaN(reach) ? shape : Math.max(shape, reach * KEPT_MORE);
    }

    static final float KEPT_WIDER = 1.85F;
    static final float KEPT_MORE = 1.06F;

    /** Facets drawn in the last frame. */
    int drawnFacets;

    /** A race starts in snow: where its roads are ({@code road} has them), the wind {@code (windX, windZ)} that cut the drifts. */
    void start(RaceView r, SnowRoads road, float windX, float windZ) {
        roads.clear();
        bumped.clear();
        this.road = road;
        tick(deep, r.groundColor);
        float w = (float) Math.sqrt(windX * windX + windZ * windZ);
        // the ridges lie across the wind, so the way across them runs with it: up the long slope, down the steep lee
        alongX = w > 1e-3F ? windZ / w : 1F;
        alongZ = w > 1e-3F ? -windX / w : 0F;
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
                            roads.put(key(ia + (k & 1), ib + (k >> 1)), Boolean.TRUE);
                        }
                    }
                    // and every corner that lies on the road itself (a road narrower than a facet is long)
                    float px = cornerX(ia, ib);
                    float pz = cornerZ(ia, ib);
                    if (px >= road.boxX0[i] && px <= road.boxX1[i] && pz >= road.boxZ0[i] && pz <= road.boxZ1[i]) {
                        roads.put(key(ia, ib), Boolean.TRUE);
                    }
                }
            }
        }
        for (int t = 0; t < r.bumps; t++) {
            bump(r, 3 * t);
        }
        lee(road, downwindX(), downwindZ());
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
                    float[] was = bumped.get(key(ia, ib));
                    if (was == null) {
                        bumped.put(key(ia, ib), new float[] {high});
                    } else {
                        was[0] = Math.max(was[0], high);
                    }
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
            if (bumped.contains(key(ia + (k & 1), ib + (k >> 1)))) {
                return true;
            }
        }
        return false;
    }

    /**
     * True if a hole may be cut in the bed at {@code (x, z)}: no facet that may lie over it (its corners stand up to
     * {@link #JITTER} of a cell off their places) has a corner over the stage's raised road, where no hole is cut.
     */
    boolean holeable(float x, float z) {
        if (bumped.isEmpty()) {
            return true;
        }
        float a = along(x, z) / ALONG;
        float b = across(x, z) / ACROSS;
        return !bumpedIn(a, a, b, b);
    }

    /** True if any point of the square {@code (x0, z0)} to {@code side} on may lie where no hole is cut ({@link #holeable}). */
    boolean bumpNear(float x0, float z0, float side) {
        if (bumped.isEmpty()) {
            return false;
        }
        float a0 = Float.MAX_VALUE;
        float a1 = -Float.MAX_VALUE;
        float b0 = Float.MAX_VALUE;
        float b1 = -Float.MAX_VALUE;
        for (int k = 0; k < 4; k++) {
            float x = x0 + ((k & 1) == 0 ? 0F : side);
            float z = z0 + ((k >> 1) == 0 ? 0F : side);
            a0 = Math.min(a0, along(x, z) / ALONG);
            a1 = Math.max(a1, along(x, z) / ALONG);
            b0 = Math.min(b0, across(x, z) / ACROSS);
            b1 = Math.max(b1, across(x, z) / ACROSS);
        }
        return bumpedIn(a0, a1, b0, b1);
    }

    /** True if a corner of any facet that may lie over a point from {@code a0} to {@code a1} along, {@code b0} to {@code b1} across (in cells) is over the raised road. */
    private boolean bumpedIn(float a0, float a1, float b0, float b1) {
        // facet (ia, ib) reaches from ia - JITTER to ia + 1 + JITTER: its corners are ia and ia + 1
        int ia1 = (int) Math.floor(a1 + JITTER) + 1;
        int ib1 = (int) Math.floor(b1 + JITTER) + 1;
        for (int ia = (int) Math.ceil(a0 - 1F - JITTER); ia <= ia1; ia++) {
            for (int ib = (int) Math.ceil(b0 - 1F - JITTER); ib <= ib1; ib++) {
                if (bumped.contains(key(ia, ib))) {
                    return true;
                }
            }
        }
        return false;
    }

    void stop() {
        roads.clear();
        bumped.clear();
        leeW = leeH = 0;
    }

    /** The bed lies {@code deepNow} units deep; the stage shows its ground in {@code rgb} (the snow's white, in its light). */
    void tick(float deepNow, int rgb) {
        deep = deepNow;
        float luma = ((rgb >> 16 & 0xff) * 3 + (rgb >> 8 & 0xff) * 6 + (rgb & 0xff)) / 10F;
        light = Math.max(0.05F, Math.min(1F, luma / DAYLIGHT));
        float hue = light >= 1F ? 0F : NIGHT_HUE;
        lightRed = channel(rgb >> 16 & 0xff, Air.SNOW_WHITE >> 16 & 0xff, hue);
        lightGreen = channel(rgb >> 8 & 0xff, Air.SNOW_WHITE >> 8 & 0xff, hue);
        lightBlue = channel(rgb & 0xff, Air.SNOW_WHITE & 0xff, hue);
    }

    /** One channel's share in the stage's light: {@link #light}, {@code hue} of the way to the ground's own against the snow's white. */
    private float channel(int ground, int white, float hue) {
        return Math.max(0.05F, Math.min(1F, light + (Math.min(1F, ground / (float) Math.max(1, white)) - light) * hue));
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
        return canvas.shown(inLight(rgb), x, y, z);
    }

    /** Snow colour {@code rgb} in the stage's light, as {@link #show} has it before the fog. */
    int inLight(int rgb) {
        if (light >= 1F) {
            return rgb;
        }
        int r = (int) ((rgb >> 16 & 0xff) * lightRed);
        int g = (int) ((rgb >> 8 & 0xff) * lightGreen);
        int b = (int) ((rgb & 0xff) * lightBlue);
        return r << 16 | g << 8 | b;
    }

    /** A car's shadow on the snow in the stage's light, as {@link #show} has it before the fog (the game fades a shadow itself). */
    int shadow() {
        return inLight(CAR_SHADOW);
    }

    /** True if {@code (x, z)} lies on a road. */
    boolean road(float x, float z) {
        return road != null && road.on(x, z);
    }

    private static float along(float x, float z) {
        return x * alongX + z * alongZ;
    }

    /** The way across the ridges, downwind: x and z of a unit step (for the checks). */
    static float downwindX() {
        return -alongZ;
    }

    static float downwindZ() {
        return alongX;
    }

    private static float across(float x, float z) {
        return z * alongX - x * alongZ;
    }

    /**
     * How high the bed's top stands at {@code (x, z)} in a bed
     * {@code deepNow} deep: on the drift there, as the wind cut it (no lee of a road: {@link #bed}).
     */
    static float top(float x, float z, float deepNow) {
        float a = along(x, z);
        float p = ridgePos(a, x, z);
        int k = (int) Math.floor(p);
        float t = p - k;
        float rise = rise(k);
        float s = t < rise ? (float) Math.pow(t / rise, RISE_POWER)
                : 1F - (float) Math.pow((t - rise) / (1F - rise), FALL_POWER);
        float swell = SWELL * (2F * SnowPress.lumps(x, z, SWELLS, 20) - 1F);
        return deepNow * (BASE + swell + DRIFT_UP * s * crest(a, k));
    }

    /**
     * Which drift {@code (x, z)}, {@code a} along the ridges, lies on and how far across it: its whole part the
     * ridge, its fraction 0 in the trough on the windward side to 1 in the next, the crest at about {@link #rise}.
     */
    private static float ridgePos(float a, float x, float z) {
        float b = across(x, z) + BEND * (smooth(a / BENDS, 74) * 2F - 1F) + WIGGLE * (smooth(a / WIGGLES, 76) * 2F - 1F);
        return b / DRIFT_GAP;
    }

    /** How far across its drift ridge {@code k}'s crest lies: about {@link #RISE}, give or take {@link #RISE_MORE}. */
    private static float rise(int k) {
        return RISE + RISE_MORE * (Fall.hash(k, 0, 71) - 0.5F) * 2F;
    }

    /** How far {@code a} lies past {@code b} across a drift, both 0 to 1 across it: 0 to 1, round past the next trough. */
    static float after(float a, float b) {
        return a >= b ? a - b : a + 1F - b;
    }

    /** How high ridge {@code k}'s crest has risen at {@code a} along it, {@link #CREST_LEAST} to 1: it rises and dies away. */
    private static float crest(float a, int k) {
        float v = 0.65F * smooth(a / (DRIFT_LONG * (0.7F + 0.6F * Fall.hash(k, 0, 72))) + 17F * Fall.hash(k, 0, 73), k)
                + 0.35F * smooth(a / (0.37F * DRIFT_LONG) + 11F * Fall.hash(k, 0, 77), k + 7919);
        return CREST_LEAST + (1F - CREST_LEAST) * SnowPress.smooth((v - 0.27F) / 0.46F);
    }

    /**
     * The drift at {@code (x, z)}, into {@code out}: how far across it the place lies ({@link #ridgePos}), its
     * ridge, how far across it its crest lies, and how far along the ridges the place lies (for the shards, the
     * cars running into a crest and the checks).
     */
    static void ridgeAt(float x, float z, float[] out) {
        float a = along(x, z);
        float p = ridgePos(a, x, z);
        int k = (int) Math.floor(p);
        out[0] = p - k;
        out[1] = k;
        out[2] = rise(k);
        out[3] = a;
    }

    /* ------------------------------------------------------------ the lee of the roads */

    /** How much of the lee's drift lies at each cell ({@link #hump} times its lumps), row by row along x from {@link #leeX0}, {@link #leeZ0}. */
    private float[] lee = new float[0];
    private int leeW;
    private int leeH;
    private float leeX0;
    private float leeZ0;
    private float leeCell = LEE_CELL;

    /**
     * Works out the lee of the roads for a race, the wind blowing {@code (downX, downZ)} (a unit step): for each
     * cell about the roads, how far upwind the nearest road lies, marched upwind every {@link #LEE_STEP} to
     * {@link #LEE_GONE}, and the drift's share there.
     */
    private void lee(SnowRoads road, float downX, float downZ) {
        leeW = leeH = 0;
        if (road.boxes == 0) {
            return;
        }
        float x0 = Float.MAX_VALUE;
        float x1 = -Float.MAX_VALUE;
        float z0 = Float.MAX_VALUE;
        float z1 = -Float.MAX_VALUE;
        for (int i = 0; i < road.boxes; i++) {
            x0 = Math.min(x0, road.boxX0[i]);
            x1 = Math.max(x1, road.boxX1[i]);
            z0 = Math.min(z0, road.boxZ0[i]);
            z1 = Math.max(z1, road.boxZ1[i]);
        }
        float margin = LEE_GONE + 2F * LEE_CELL;
        x0 -= margin;
        z0 -= margin;
        x1 += margin;
        z1 += margin;
        leeCell = LEE_CELL;
        while ((x1 - x0) / leeCell * ((z1 - z0) / leeCell) > LEE_CELLS) {
            leeCell *= 1.25F;
        }
        leeX0 = x0;
        leeZ0 = z0;
        leeW = 2 + (int) ((x1 - x0) / leeCell);
        leeH = 2 + (int) ((z1 - z0) / leeCell);
        int n = leeW * leeH;
        if (lee.length < n) {
            lee = new float[n];
        }
        // the cells a road may lie upwind of first (each road's box swept downwind as far as its lee goes, and a
        // cell more): every other cell keeps none of a lee, unmarched (a big stage's grid holds two million cells)
        Arrays.fill(lee, 0, n, 0F);
        for (int i = 0; i < road.boxes; i++) {
            float sx0 = Math.min(road.boxX0[i], road.boxX0[i] + downX * LEE_GONE) - leeCell;
            float sx1 = Math.max(road.boxX1[i], road.boxX1[i] + downX * LEE_GONE) + leeCell;
            float sz0 = Math.min(road.boxZ0[i], road.boxZ0[i] + downZ * LEE_GONE) - leeCell;
            float sz1 = Math.max(road.boxZ1[i], road.boxZ1[i] + downZ * LEE_GONE) + leeCell;
            int i0 = Math.max(0, (int) Math.floor((sx0 - leeX0) / leeCell));
            int i1 = Math.min(leeW - 1, (int) Math.ceil((sx1 - leeX0) / leeCell));
            int j0 = Math.max(0, (int) Math.floor((sz0 - leeZ0) / leeCell));
            int j1 = Math.min(leeH - 1, (int) Math.ceil((sz1 - leeZ0) / leeCell));
            for (int j = j0; j <= j1; j++) {
                Arrays.fill(lee, j * leeW + i0, j * leeW + i1 + 1, MARCH);
            }
        }
        // then the roads, as cells: {@link #ROAD_CELL} on a road
        for (int i = 0; i < road.boxes; i++) {
            int i0 = Math.max(0, (int) Math.ceil((road.boxX0[i] - leeX0) / leeCell));
            int i1 = Math.min(leeW - 1, (int) Math.floor((road.boxX1[i] - leeX0) / leeCell));
            int j0 = Math.max(0, (int) Math.ceil((road.boxZ0[i] - leeZ0) / leeCell));
            int j1 = Math.min(leeH - 1, (int) Math.floor((road.boxZ1[i] - leeZ0) / leeCell));
            for (int j = j0; j <= j1; j++) {
                Arrays.fill(lee, j * leeW + i0, j * leeW + i1 + 1, ROAD_CELL);
            }
        }
        int steps = (int) (LEE_GONE / LEE_STEP);
        for (int j = 0; j < leeH; j++) {
            for (int i = 0; i < leeW; i++) {
                int at = j * leeW + i;
                if (lee[at] != MARCH) {
                    continue; // on a road, or no road upwind near enough
                }
                lee[at] = 0F;
                float x = leeX0 + i * leeCell;
                float z = leeZ0 + j * leeCell;
                for (int s = 1; s <= steps; s++) {
                    float d = s * LEE_STEP;
                    int ui = Math.round((x - downX * d - leeX0) / leeCell);
                    int uj = Math.round((z - downZ * d - leeZ0) / leeCell);
                    if (ui >= 0 && uj >= 0 && ui < leeW && uj < leeH && lee[uj * leeW + ui] == ROAD_CELL) {
                        lee[at] = hump(d) * (0.55F + 0.45F * SnowPress.lumps(x, z, LEE_LUMP, 21));
                        break;
                    }
                }
            }
        }
        for (int at = 0; at < n; at++) {
            lee[at] = Math.max(0F, lee[at]);
        }
    }

    /* {@link #lee}'s marks while it works: a cell on a road, and one to march upwind from */
    private static final float ROAD_CELL = -1F;
    private static final float MARCH = -2F;

    /** The lee's drift {@code d} units downwind of a road, 0 to 1: rising from {@link #LEE_FROM} to its highest at {@link #LEE_PEAK}, gone by {@link #LEE_GONE}. */
    static float hump(float d) {
        if (d <= LEE_FROM || d >= LEE_GONE) {
            return 0F;
        }
        return SnowPress.smooth(d < LEE_PEAK ? (d - LEE_FROM) / (LEE_PEAK - LEE_FROM) : 1F - (d - LEE_PEAK) / (LEE_GONE - LEE_PEAK));
    }

    /** The share of the lee's drift at {@code (x, z)}, 0 to 1, between the cells about it. */
    float leeAt(float x, float z) {
        if (leeW == 0) {
            return 0F;
        }
        float u = (x - leeX0) / leeCell;
        float v = (z - leeZ0) / leeCell;
        int i = (int) Math.floor(u);
        int j = (int) Math.floor(v);
        if (i < 0 || j < 0 || i + 1 >= leeW || j + 1 >= leeH) {
            return 0F;
        }
        float fu = u - i;
        float fv = v - j;
        int at = j * leeW + i;
        float top = lee[at] + (lee[at + 1] - lee[at]) * fu;
        float bottom = lee[at + leeW] + (lee[at + leeW + 1] - lee[at + leeW]) * fu;
        return top + (bottom - top) * fv;
    }

    /** How high the bed stands at {@code (x, z)} before a road packs it: its drift, the lee of a road, no higher than {@link #HIGHEST}. */
    float bed(float x, float z) {
        return Math.min(highest(deep), top(x, z, deep) + deep * LEE * leeAt(x, z));
    }

    /** Smooth noise along one way, 0 to 1, a new value at each whole {@code u} ({@code seed} picks which). */
    private static float smooth(float u, int seed) {
        int i = (int) Math.floor(u);
        float f = u - i;
        f = f * f * (3F - 2F * f);
        float h0 = Fall.hash(i, seed, 75);
        return h0 + (Fall.hash(i + 1, seed, 75) - h0) * f;
    }

    /**
     * How high the bed's top stands at band 0's grid corner {@code (ia, ib)}
     * at {@code (x, z)}, as this frame draws it: on its drift near the eye,
     * past {@link #PLAIN_NEAR} giving way to the far plain's height there
     * ({@link #PLAIN_FAR}). A corner two bands share is as high in both.
     */
    private float bedTop(int ia, int ib, float x, float z) {
        float drift = bed(x, z);
        float dx = x - farX;
        float dz = z - farZ;
        float d = dx * dx + dz * dz;
        if (nearOnly || d <= PLAIN_NEAR * PLAIN_NEAR) {
            return drift;
        }
        float plain = deep * (PLAIN_LOW + PLAIN_MORE * Fall.hash(ia, ib, 45));
        float w = Math.min(1F, ((float) Math.sqrt(d) - PLAIN_NEAR) / (PLAIN_FAR - PLAIN_NEAR));
        return drift + (plain - drift) * w;
    }

    /** The bed's top at grid corner {@code (ia, ib)}: its drift's, a little off, packed down low on a road, over the raised road. */
    private float corner(int ia, int ib, float x, float z, boolean packed) {
        float h = bedTop(ia, ib, x, z) + deep * ROUGH * (Fall.hash(ia, ib, 41) - 0.5F) * 2F;
        h = Math.max(0F, Math.min(highest(deep), packed ? Math.min(h, ROAD_SNOW) : h));
        float[] bump = bumped.isEmpty() ? null : bumped.get(key(ia, ib));
        return bump == null ? h : Math.max(h, bump[0] + deep * OVER_BUMP);
    }

    /* a facet's corners for {@link #height}: x, z and height of 00, 10, 01, 11 */
    private final float[] hx = new float[4];
    private final float[] hz = new float[4];
    private final float[] hh = new float[4];
    /* band 0's corners about the place {@link #height} looks at, each worked out once a call, and which are */
    private final float[] gx = new float[16];
    private final float[] gz = new float[16];
    private final float[] gh = new float[16];

    /**
     * How high the bed's top stands at {@code (x, z)} as its facets are
     * drawn: on the facet over that place, so what must meet the bed there
     * (a face across a trench's end) does; the drift's own height if no facet
     * is found.
     */
    float height(float x, float z) {
        int a0 = (int) Math.floor(along(x, z) / ALONG);
        int b0 = (int) Math.floor(across(x, z) / ACROSS);
        int known = 0;
        // the corners lie up to a quarter of a facet off the grid: the facet over a place is this one or a neighbour
        for (int ia = a0 - 1; ia <= a0 + 1; ia++) {
            for (int ib = b0 - 1; ib <= b0 + 1; ib++) {
                for (int k = 0; k < 4; k++) {
                    int a = ia + (k & 1);
                    int b = ib + (k >> 1);
                    int g = (a - a0 + 1) * 4 + b - b0 + 1;
                    if ((known & 1 << g) == 0) {
                        place(gx, gz, gh, g, a, b);
                        known |= 1 << g;
                    }
                    hx[k] = gx[g];
                    hz[k] = gz[g];
                    hh[k] = gh[g];
                }
                // its two triangles, split as facet() splits it
                boolean split = splits(0, ia, ib);
                float h = split ? onTriangle(x, z, 0, 1, 3) : onTriangle(x, z, 0, 1, 2);
                if (Float.isNaN(h)) {
                    h = split ? onTriangle(x, z, 0, 3, 2) : onTriangle(x, z, 1, 3, 2);
                }
                if (!Float.isNaN(h)) {
                    return h;
                }
            }
        }
        return Math.max(0F, bed(x, z));
    }

    /**
     * How high the bed's top stands at {@code (x, z)} as its facets lie near the eye, wherever the eye is: what
     * a race tick presses into ({@link Snow}'s wheels and bodies), as the pressed tiles hold the bed
     * ({@link #perDeep}), so a car far from every eye presses the drift there and not the far plain drawn.
     */
    float settled(float x, float z) {
        nearOnly = true;
        try {
            return height(x, z);
        } finally {
            nearOnly = false;
        }
    }

    /** While set, the bed's top is its drift's wherever it lies, as near the eye ({@link #perDeep}, {@link #settled}). */
    private boolean nearOnly;

    /**
     * The bed's top for each unit of its depth at the {@code n} by {@code n}
     * points from {@code (x0, z0)}, {@code step} apart, into {@code out} (row
     * by row along x): as the facets near the eye lie, so a pressed tile
     * ({@link SnowPress}) meets the bed drawn about it at its edges, scaled
     * by the depth as the bed deepens. A point over a bump is as
     * {@link #height} has it.
     */
    void perDeep(float x0, float z0, float step, int n, float[] out) {
        nearOnly = true;
        try {
            // band 0's corners about the square, each placed once
            float span = step * (n - 1);
            float a0 = Float.MAX_VALUE;
            float a1 = -Float.MAX_VALUE;
            float b0 = Float.MAX_VALUE;
            float b1 = -Float.MAX_VALUE;
            for (int k = 0; k < 4; k++) {
                float x = x0 + ((k & 1) == 0 ? 0F : span);
                float z = z0 + ((k >> 1) == 0 ? 0F : span);
                a0 = Math.min(a0, along(x, z));
                a1 = Math.max(a1, along(x, z));
                b0 = Math.min(b0, across(x, z));
                b1 = Math.max(b1, across(x, z));
            }
            int aLo = (int) Math.floor(a0 / ALONG) - 2;
            int bLo = (int) Math.floor(b0 / ACROSS) - 2;
            int na = (int) Math.floor(a1 / ALONG) + 3 - aLo;
            int nb = (int) Math.floor(b1 / ACROSS) + 3 - bLo;
            if (bulkX.length < na * nb) {
                bulkX = new float[na * nb];
                bulkZ = new float[na * nb];
                bulkH = new float[na * nb];
            }
            for (int a = 0; a < na; a++) {
                for (int b = 0; b < nb; b++) {
                    place(bulkX, bulkZ, bulkH, a * nb + b, aLo + a, bLo + b);
                }
            }
            float d = Math.max(1e-3F, deep);
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) {
                    float x = x0 + i * step;
                    float z = z0 + j * step;
                    out[j * n + i] = bulkHeight(x, z, aLo, bLo, na, nb) / d;
                }
            }
        } finally {
            nearOnly = false;
        }
    }

    /* band 0's corners placed for {@link #perDeep} */
    private float[] bulkX = new float[0];
    private float[] bulkZ = new float[0];
    private float[] bulkH = new float[0];

    /** As {@link #height}, on the corners {@link #perDeep} placed. */
    private float bulkHeight(float x, float z, int aLo, int bLo, int na, int nb) {
        int a0 = (int) Math.floor(along(x, z) / ALONG);
        int b0 = (int) Math.floor(across(x, z) / ACROSS);
        for (int ia = a0 - 1; ia <= a0 + 1; ia++) {
            for (int ib = b0 - 1; ib <= b0 + 1; ib++) {
                for (int k = 0; k < 4; k++) {
                    int a = ia + (k & 1) - aLo;
                    int b = ib + (k >> 1) - bLo;
                    if (a < 0 || b < 0 || a >= na || b >= nb) {
                        return height(x, z);
                    }
                    hx[k] = bulkX[a * nb + b];
                    hz[k] = bulkZ[a * nb + b];
                    hh[k] = bulkH[a * nb + b];
                }
                boolean split = splits(0, ia, ib);
                float h = split ? onTriangle(x, z, 0, 1, 3) : onTriangle(x, z, 0, 1, 2);
                if (Float.isNaN(h)) {
                    h = split ? onTriangle(x, z, 0, 3, 2) : onTriangle(x, z, 1, 3, 2);
                }
                if (!Float.isNaN(h)) {
                    return h;
                }
            }
        }
        return Math.max(0F, bed(x, z));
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

    /** The bed's top as it lies on the whole in a bed {@code deepNow} deep (the drifts' mean). */
    static float level(float deepNow) {
        return deepNow * LEVEL_UP;
    }

    /** The highest the snow stands in a bed {@code deepNow} deep: a crest in the lee of a road. */
    static float highest(float deepNow) {
        return deepNow * HIGHEST;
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
        sideways = keptSideways(queue);
        farX = queue.eyeX();
        farZ = queue.eyeZ();
        if (queue.eyeY() < GROUND - 4F) {
            queue.ground(item); // not from under the ground (a camera in a crater's bowl)
        }
    }

    /** The stage's fog starts {@code from} units off as drawn (0 or less: not known): the bed is drawn as far as the stage is. */
    void fogFrom(int from) {
        farthest = FOG_ENDS * (from > 0 ? from : FOG_FROM);
    }

    /** How far out the bed is drawn this race. */
    float farthest() {
        return Math.min(farthest, REACHES[BANDS]);
    }

    /**
     * Draws the facets seen from {@code eye}, the farthest first: band 0 of
     * them round it, and the bands of bigger facets past it out to where
     * the stage is drawn to. Each band's facet is four of the band before's,
     * split into them where its middle is within that band's reach: from
     * the biggest facets down, each as big as its distance allows.
     */
    void draw(Canvas canvas, Ahead eye) {
        drawnFacets = 0;
        int lit = lit(WHITE);
        int shade = shade(WHITE);
        float lx = eye.look[0];
        float lz = eye.look[2];
        float ll = (float) Math.sqrt(lx * lx + lz * lz);
        lookX = ll > 1e-3F ? lx / ll : 0F;
        lookZ = ll > 1e-3F ? lz / ll : 0F;
        rightX = eye.look[3];
        rightZ = eye.look[5];
        eyeA = along(eye.eyeX, eye.eyeZ);
        eyeB = across(eye.eyeX, eye.eyeZ);
        farX = eye.eyeX;
        farZ = eye.eyeZ;
        reach = farthest();
        top = 0;
        while (top < BANDS && REACHES[top] < reach) {
            top++;
        }
        float sa = ALONG * (1 << top);
        float sb = ACROSS * (1 << top);
        count = 0;
        for (int a = (int) Math.floor((eyeA - reach) / sa); a <= (int) Math.floor((eyeA + reach) / sa); a++) {
            for (int b = (int) Math.floor((eyeB - reach) / sb); b <= (int) Math.floor((eyeB + reach) / sb); b++) {
                look(eye, top, a, b);
            }
        }
        Arrays.sort(inView, 0, count);
        for (int n = count - 1; n >= 0; n--) {
            int v = (int) inView[n];
            float far = (float) Math.sqrt(Float.intBitsToFloat((int) (inView[n] >>> 32)));
            facet(canvas, eye, viewBand[v], viewA[v], viewB[v], far, lit, shade);
        }
        canvas.dither(1F);
    }

    /** Band {@code band}'s facet {@code (a, b)}: left out if it cannot be seen, split if it is near enough, else listed to be drawn. */
    private void look(Ahead eye, int band, int a, int b) {
        int step = 1 << band;
        float ma = (a + 0.5F) * ALONG * step;
        float mb = (b + 0.5F) * ACROSS * step;
        float mx = ma * alongX - mb * alongZ;
        float mz = ma * alongZ + mb * alongX;
        float rx = mx - eye.eyeX;
        float rz = mz - eye.eyeZ;
        float d = rx * rx + rz * rz;
        // as far as any of it lies from its middle: half its diagonal, and a corner a quarter of a band 0 facet off
        float half = (0.5F * step + JITTER) * DIAGONAL;
        float far = (float) Math.sqrt(d);
        float ahead = rx * lookX + rz * lookZ;
        if (far - half > reach || ahead < -Math.max(half, ALONG)
                || Math.abs(rx * rightX + rz * rightZ) > Math.max(0F, ahead) * sideways + half * (1F + sideways)) {
            return; // past where the bed ends, behind the eye, or off to the side of the picture
        }
        if (band > 0 && split(band, a, b)) {
            for (int k = 0; k < 4; k++) {
                look(eye, band - 1, 2 * a + (k & 1), 2 * b + (k >> 1));
            }
            return;
        }
        if (count == inView.length) {
            inView = Arrays.copyOf(inView, count * 2);
            viewBand = Arrays.copyOf(viewBand, count * 2);
            viewA = Arrays.copyOf(viewA, count * 2);
            viewB = Arrays.copyOf(viewB, count * 2);
        }
        viewBand[count] = band;
        viewA[count] = a;
        viewB[count] = b;
        inView[count] = (long) Float.floatToIntBits(d) << 32 | count;
        count++;
    }

    /** True if band {@code band}'s facet {@code (a, b)} is drawn as four of the band before's: its middle is within that band's reach. */
    private boolean split(int band, int a, int b) {
        int step = 1 << band;
        float da = (a + 0.5F) * ALONG * step - eyeA;
        float db = (b + 0.5F) * ACROSS * step - eyeB;
        float within = REACHES[band - 1];
        return da * da + db * db < within * within;
    }

    /** The band of the facet drawn over band 0's facet {@code (ia, ib)}: the first, from the biggest down, that is not split. */
    private int bandAt(int ia, int ib) {
        for (int band = top; band > 0; band--) {
            if (!split(band, ia >> band, ib >> band)) {
                return band;
            }
        }
        return 0;
    }

    /**
     * Band {@code band}'s facet {@code (ia, ib)}, {@code far} from the eye.
     * Its corners are band 0's, so a corner two bands share is the same in
     * both; where a side of it lies along half a side of the next band's
     * bigger facet, its corner at the middle of that side is moved onto it,
     * so no pixel between them is left unfilled.
     */
    private void facet(Canvas canvas, Ahead eye, int band, int ia, int ib, float far, int lit, int shade) {
        int step = 1 << band;
        // well inside band 0 every facet about is band 0's: they meet corner to corner
        boolean inside = band == 0 && far < FINE;
        for (int k = 0; k < 4; k++) {
            int a = (ia + (k & 1)) * step;
            int b = (ib + (k >> 1)) * step;
            if (inside) {
                place(k, a, b);
            } else {
                drawn(k, a, b, 0);
            }
        }
        // no holes past band 0 or over the stage's raised road: the bed lies over it there, and no channel is cut on it
        mayHole = band == 0 && holes > 0 && (bumped.isEmpty() || !bumped.contains(key(ia, ib))
                && !bumped.contains(key(ia + 1, ib)) && !bumped.contains(key(ia, ib + 1))
                && !bumped.contains(key(ia + 1, ib + 1)));
        shows = band == 0 ? SHOWS : SHOWS * FAR_SHOWS * step;
        soft = soft(far);
        if (splits(band, ia, ib)) {
            // split from corner 00 to 11
            triangle(canvas, eye, 0, 1, 3, lit, shade);
            triangle(canvas, eye, 0, 3, 2, lit, shade);
        } else {
            triangle(canvas, eye, 0, 1, 2, lit, shade);
            triangle(canvas, eye, 1, 3, 2, lit, shade);
        }
    }

    /** Whether band {@code band}'s facet {@code (ia, ib)} is split from its corner 00 to 11 (else from 10 to 01). */
    private static boolean splits(int band, int ia, int ib) {
        return Fall.hash(ia, ib, 42 + band) < 0.5F;
    }

    /** Sets the facet's corner {@code k} to band 0's corner {@code (a, b)}: its place, a little off the grid, and its height. */
    private void place(int k, int a, int b) {
        place(sx, sz, sh, k, a, b);
    }

    /** How far toward level snow's a facet's shade lies {@code far} from the eye ({@link #SOFTEST} at {@link #SOFT_FAR} and on): 1 is all its own. */
    static float soft(float far) {
        return 1F - (1F - SOFTEST) * Math.max(0F, Math.min(1F, (far - SOFT_NEAR) / (SOFT_FAR - SOFT_NEAR)));
    }

    /** Band 0's corner {@code (a, b)}'s place, a little off the grid: x, and z ({@link #cornerZ}). */
    private static float cornerX(int a, int b) {
        return (a + JITTER * 2F * (Fall.hash(a, b, 43) - 0.5F)) * ALONG * alongX
                - (b + JITTER * 2F * (Fall.hash(a, b, 44) - 0.5F)) * ACROSS * alongZ;
    }

    private static float cornerZ(int a, int b) {
        return (a + JITTER * 2F * (Fall.hash(a, b, 43) - 0.5F)) * ALONG * alongZ
                + (b + JITTER * 2F * (Fall.hash(a, b, 44) - 0.5F)) * ACROSS * alongX;
    }

    /** Band 0's corner {@code (a, b)} into {@code x}, {@code z} and {@code h} at {@code k}: its place, a little off the grid, and its height. */
    private void place(float[] x, float[] z, float[] h, int k, int a, int b) {
        x[k] = cornerX(a, b);
        z[k] = cornerZ(a, b);
        h[k] = corner(a, b, x[k], z[k], !roads.isEmpty() && roads.contains(key(a, b)));
    }

    /**
     * Sets corner {@code k} to band 0's corner {@code (a, b)} as every facet
     * that has it draws it: where it lies on a side of a bigger facet about
     * it, between that side's ends (a smaller facet's corner along a bigger
     * one's side), on the side, at its place along it, so no pixel between
     * the facets is left unfilled; else where it lies. The side's ends are
     * worked out the same way ({@code depth} deeper, in the corners past
     * the first five).
     */
    private void drawn(int k, int a, int b, int depth) {
        for (int c = 0; c < 4; c++) {
            int span = 1 << bandAt(a - 1 + (c & 1), b - 1 + (c >> 1));
            int ra = Math.floorMod(a, span);
            int rb = Math.floorMod(b, span);
            if ((ra == 0) != (rb == 0)) {
                int end = 5 + 2 * depth;
                if (ra != 0) {
                    drawn(end, a - ra, b, depth + 1);
                    drawn(end + 1, a - ra + span, b, depth + 1);
                } else {
                    drawn(end, a, b - rb, depth + 1);
                    drawn(end + 1, a, b - rb + span, depth + 1);
                }
                float t = (ra + rb) / (float) span;
                sx[k] = sx[end] + (sx[end + 1] - sx[end]) * t;
                sz[k] = sz[end] + (sz[end + 1] - sz[end]) * t;
                sh[k] = sh[end] + (sh[end + 1] - sh[end]) * t;
                return;
            }
        }
        place(k, a, b);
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
        float f = facing(shows, sx[a], sh[a], sz[a], sx[b], sh[b], sz[b], sx[q], sh[q], sz[q]);
        canvas.color(show(canvas, Rgb.mix(shade, lit, LEVEL + (f - LEVEL) * soft), (sx[a] + sx[b] + sx[q]) / 3F, GROUND,
                (sz[a] + sz[b] + sz[q]) / 3F));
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

    /* an octagon's corners round a crater, a unit out: cos and sin of each eighth of a turn */
    private static final float[] EIGHTH_X = new float[8];
    private static final float[] EIGHTH_Z = new float[8];
    /* the octagon round the crater being cut, and the quarter of it cut at a time */
    private final float[] octX = new float[8];
    private final float[] octZ = new float[8];
    private final float[] quadX = new float[4];
    private final float[] quadZ = new float[4];
    /** The octagon is cut as three quads, by its corners: together they are all of it. */
    private static final int[][] OCTAGON_QUADS = {{0, 1, 2, 3}, {3, 4, 5, 6}, {6, 7, 0, 3}};

    static {
        for (int k = 0; k < 8; k++) {
            EIGHTH_X[k] = (float) Math.cos(k * Math.PI / 4D);
            EIGHTH_Z[k] = (float) Math.sin(k * Math.PI / 4D);
        }
    }

    /**
     * Cuts each crater near the eye ({@code (eyeX, eyeZ)}) out of the bed: an octagon with its corners where the
     * crater's lip ends, so no bed lies over a crater's bowl, the bed lies over the lip's low outer edge, and no
     * more of the ground is bare. Whole facets were left out over a crater until 11 Dec 2026: a flat bare patch up
     * to 300 units long round it. Farther off than band 0's facets the snow over a crater hides it.
     */
    void craterHoles(float eyeX, float eyeZ) {
        Craters c = Craters.SEEN;
        for (int i = 0; i < c.count() && holes + OCTAGON_QUADS.length <= MOST_HOLES; i++) {
            float r = c.reach(i);
            float dx = c.x(i) - eyeX;
            float dz = c.z(i) - eyeZ;
            float near = SEEN + r;
            if (dx * dx + dz * dz > near * near) {
                continue;
            }
            for (int k = 0; k < 8; k++) {
                octX[k] = c.x(i) + r * EIGHTH_X[k];
                octZ[k] = c.z(i) + r * EIGHTH_Z[k];
            }
            for (int[] quad : OCTAGON_QUADS) {
                for (int k = 0; k < 4; k++) {
                    quadX[k] = octX[quad[k]];
                    quadZ[k] = octZ[quad[k]];
                }
                hole(quadX, quadZ);
            }
        }
    }

    /** No holes in the bed (as the checks draw it, and as each frame starts). */
    void clearHoles() {
        holes = 0;
        holesX0 = holesZ0 = Float.MAX_VALUE;
        holesX1 = holesZ1 = -Float.MAX_VALUE;
    }

    /* the box about every hole cut this frame */
    private float holesX0 = Float.MAX_VALUE;
    private float holesZ0 = Float.MAX_VALUE;
    private float holesX1 = -Float.MAX_VALUE;
    private float holesZ1 = -Float.MAX_VALUE;

    /** Holes cut this frame (for a check). */
    int holesCut() {
        return holes;
    }

    /** True if a hole cut this frame may reach into the box from {@code (x0, z0)} to {@code (x1, z1)}. */
    boolean holesNear(float x0, float z0, float x1, float z1) {
        if (holesX0 > x1 || holesX1 < x0 || holesZ0 > z1 || holesZ1 < z0) {
            return false;
        }
        for (int h = 0; h < holes; h++) {
            if (boxMeets(h * 4, x0, z0, x1, z1)) {
                return true;
            }
        }
        return false;
    }

    /** True if the box round the hole whose box starts at {@code at} meets the box from {@code (x0, z0)} to {@code (x1, z1)}. */
    private boolean boxMeets(int at, float x0, float z0, float x1, float z1) {
        return holeBox[at] <= x1 && holeBox[at + 2] >= x0 && holeBox[at + 1] <= z1 && holeBox[at + 3] >= z0;
    }

    /** True if {@code (x, z)} lies in a hole cut this frame (what lies over the bed there, as the road's ruts, is not there). */
    boolean inHole(float x, float z) {
        if (x < holesX0 || x > holesX1 || z < holesZ0 || z > holesZ1) {
            return false;
        }
        for (int h = 0; h < holes; h++) {
            int at = h * 4;
            if (x < holeBox[at] || x > holeBox[at + 2] || z < holeBox[at + 1] || z > holeBox[at + 3]) {
                continue;
            }
            boolean inside = true;
            for (int k = 0; k < 4 && inside; k++) {
                int a = at + k;
                int b = at + ((k + 1) & 3);
                inside = (holeX[b] - holeX[a]) * (z - holeZ[a]) - (holeZ[b] - holeZ[a]) * (x - holeX[a]) >= 0F;
            }
            if (inside) {
                return true;
            }
        }
        return false;
    }

    /**
     * Cuts the bed away this frame inside the outline through
     * {@code (x[k], z[k])}, k from 0 to 3, in either turning order: a
     * trench's floor, so that the bed does not lie under the trench drawn
     * after it, as the snow dug out of a trench is not there. None (false)
     * if the outline is not convex, has no area, or a frame has cut
     * {@link #MOST_HOLES} already.
     */
    boolean hole(float[] x, float[] z) {
        if (holes == MOST_HOLES) {
            return false;
        }
        float twice = twiceArea(x, z, 4);
        if (Math.abs(twice) < 2F) {
            return false;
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
                return false; // a corner turns the other way: not convex
            }
        }
        holeBox[at] = Math.min(Math.min(holeX[at], holeX[at + 1]), Math.min(holeX[at + 2], holeX[at + 3]));
        holeBox[at + 1] = Math.min(Math.min(holeZ[at], holeZ[at + 1]), Math.min(holeZ[at + 2], holeZ[at + 3]));
        holeBox[at + 2] = Math.max(Math.max(holeX[at], holeX[at + 1]), Math.max(holeX[at + 2], holeX[at + 3]));
        holeBox[at + 3] = Math.max(Math.max(holeZ[at], holeZ[at + 1]), Math.max(holeZ[at + 2], holeZ[at + 3]));
        holesX0 = Math.min(holesX0, holeBox[at]);
        holesZ0 = Math.min(holesZ0, holeBox[at + 1]);
        holesX1 = Math.max(holesX1, holeBox[at + 2]);
        holesZ1 = Math.max(holesZ1, holeBox[at + 3]);
        holes++;
        return true;
    }

    /** True if a hole lies over the facet through corners {@code a, b, q}: they are listed in {@link #over}. */
    private boolean holed(int a, int b, int q) {
        float x0 = Math.min(sx[a], Math.min(sx[b], sx[q]));
        float x1 = Math.max(sx[a], Math.max(sx[b], sx[q]));
        float z0 = Math.min(sz[a], Math.min(sz[b], sz[q]));
        float z1 = Math.max(sz[a], Math.max(sz[b], sz[q]));
        overs = 0;
        if (holesX0 > x1 || holesX1 < x0 || holesZ0 > z1 || holesZ1 < z0) {
            return false; // clear of them all
        }
        for (int h = 0; h < holes; h++) {
            int at = h * 4;
            if (boxMeets(at, x0, z0, x1, z1)) {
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
        int first = d > 0F ? b : q; // anticlockwise
        int second = d > 0F ? q : b;
        cutOut(sx[a], sz[a], sx[first], sz[first], sx[second], sz[second]);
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

    /** Cuts the holes listed in {@link #over} out of the anticlockwise triangle through these corners: what is left, in {@link #left}. */
    private void cutOut(float x0, float z0, float x1, float z1, float x2, float z2) {
        lefts = 0;
        left = put(left, lefts++, x0, z0, x1, z1, x2, z2);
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
    }

    /**
     * For the checks: twice the area of the bed left inside this frame's holes once they are cut out of the
     * triangle through these corners as out of a facet (0 when every cut comes out: a trench is never under bed).
     */
    float leftInHoles(float x0, float z0, float x1, float z1, float x2, float z2) {
        boolean anti = (x1 - x0) * (z2 - z0) - (z1 - z0) * (x2 - x0) > 0F;
        float bx0 = Math.min(x0, Math.min(x1, x2));
        float bx1 = Math.max(x0, Math.max(x1, x2));
        float bz0 = Math.min(z0, Math.min(z1, z2));
        float bz1 = Math.max(z0, Math.max(z1, z2));
        overs = 0;
        for (int h = 0; h < holes; h++) {
            if (boxMeets(h * 4, bx0, bz0, bx1, bz1)) {
                if (overs == over.length) {
                    over = Arrays.copyOf(over, overs * 2);
                }
                over[overs++] = h;
            }
        }
        if (anti) {
            cutOut(x0, z0, x1, z1, x2, z2);
        } else {
            cutOut(x0, z0, x2, z2, x1, z1);
        }
        float inside = 0F;
        for (int t = 0; t < lefts; t++) {
            for (int o = 0; o < overs; o++) {
                int hat = over[o] * 4;
                int n = 3;
                for (int k = 0; k < 3; k++) {
                    ux[k] = left[t * 6 + k * 2];
                    uz[k] = left[t * 6 + k * 2 + 1];
                }
                for (int e = 0; e < 4 && n >= 3; e++) {
                    n = inside(ux, uz, n, holeX[hat + e], holeZ[hat + e], holeX[hat + ((e + 1) & 3)],
                            holeZ[hat + ((e + 1) & 3)], vx, vz);
                    System.arraycopy(vx, 0, ux, 0, n);
                    System.arraycopy(vz, 0, uz, 0, n);
                }
                inside += n >= 3 ? Math.max(0F, twiceArea(ux, uz, n)) : 0F;
            }
        }
        return inside;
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
        // a hole's side along the triangle's edge, or its corner on it, leaves the part a corner twice: a side
        // of no length has no way out, and the tiling round it failed (kept whole over the trench: the card's
        // played frames, 2026-12-12, where two rut tiles meet)
        n = distinct(ux, uz, n);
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

    /** The first {@code n} corners of a polygon with each corner that lies on the one before it (within {@link #SAME_CORNER}) left out; how many are left. */
    private static int distinct(float[] x, float[] z, int n) {
        int m = 0;
        for (int i = 0; i < n; i++) {
            float dx = x[i] - x[m == 0 ? i : m - 1];
            float dz = z[i] - z[m == 0 ? i : m - 1];
            if (m == 0 || dx * dx + dz * dz >= SAME_CORNER * SAME_CORNER) {
                x[m] = x[i];
                z[m] = z[i];
                m++;
            }
        }
        while (m > 1) {
            float dx = x[m - 1] - x[0];
            float dz = z[m - 1] - z[0];
            if (dx * dx + dz * dz >= SAME_CORNER * SAME_CORNER) {
                break;
            }
            m--; // the last on the first
        }
        return m;
    }

    /** Two corners of a polygon closer than this, units, are one (a hundredth of a unit: far under a pixel). */
    private static final float SAME_CORNER = 0.01F;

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

    /**
     * Twice the area of the polygon through the first {@code n} corners (anticlockwise positive), measured from
     * its first corner. Summed from the map's middle, a far trench's products of whole places (about 10^9 at
     * 30,000 units out, where a float steps by 64) cancelled to an area of about 10^4 off by hundreds, and
     * {@link #cut} kept the bed whole over half the trenches there (the card's played frames, 2026-12-12).
     */
    private static float twiceArea(float[] x, float[] z, int n) {
        float twice = 0F;
        float x0 = x[0];
        float z0 = z[0];
        for (int i = 1; i + 1 < n; i++) {
            twice += (x[i] - x0) * (z[i + 1] - z0) - (x[i + 1] - x0) * (z[i] - z0);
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
        return CellMap.key(ia, ib);
    }
}
