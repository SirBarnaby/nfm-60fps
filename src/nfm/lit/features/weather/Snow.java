package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import nfm.lit.audio.Sound3D;
import nfm.lit.features.Canvas;
import nfm.lit.features.CarShape;
import nfm.lit.features.Craters;
import nfm.lit.features.Dice;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Features;
import nfm.lit.features.Particles;
import nfm.lit.features.RaceView;
import nfm.lit.features.Weather;

/**
 * What the cars do to the snow and the snow to the cars (weather, "Snow is
 * 3D and collects", "Snow trails", "Snow collects on the cars", "Blasts
 * throw the snow about, and nothing bares the ground"). Looks and sound
 * only: it reads the race's copy.
 * <ul>
 * <li>Trails: every wheel on the ground presses a track into the snow, a
 * strip of flat pieces on the ground that the snowfall fills in again.
 * <li>Heaps: low mounds of snow, real shapes with sides and a top
 * ({@link #mound}). A sliding car throws snow to the outside of its slide,
 * where it piles up; a car sliding on its side or roof pushes a growing
 * heap along and leaves it where it stops. A wheel through a heap flattens
 * it.
 * <li>On the cars: snow packs into the wheel arches while a car drives,
 * and into the open backs of DR Monstaa and M A S H E E N while it snows.
 * A hard landing knocks it out, in lumps that stay on the ground; a ram
 * shakes some off both cars.
 * <li>Blasts: an explosion throws the snow around it outwards, into heaps
 * round the edge of the blast, and the snow under it stays white. Nothing
 * bares the ground: not a blast, not a burning car (the owner, 2026-12-02,
 * picked "Remove them" for the dark patches these used to leave).
 * </ul>
 */
final class Snow {

    /* ------------------------------------------------------------ trails */

    static final int RUTS = 8192;
    /** Ticks of snowfall that fill a trail in again. */
    static final int RUT_FILLS = 19 * 60;
    /** A wheel must have moved this far for a new piece of its trail: two ticks' way, between these, units. */
    static final float RUT_STEP_LEAST = 30F;
    static final float RUT_STEP_MOST = 160F;
    /** Only the cars within this of a player leave trails (their rear wheels'; a player's car all four). */
    static final float RUTS_WITHIN = 9000F;
    /** How thickly a trail far off (a flat strip) covers the snow. */
    static final float RUT_COVER = 0.42F;
    /** Farther than this from the eye trails are not drawn. */
    static final float SEEN = 7000F;
    /**
     * Nearer than this a trail is drawn as what it is, a cut into the bed:
     * its packed floor, and a wall along each side, the one turned to the
     * light bright and the other in shade. Farther off it is a flat strip.
     */
    static final float RELIEF = 2600F;
    /**
     * A wheel's own trail is a strip a hand wide: past these it and its
     * walls are no more than a pixel or two, and are left out (a body's
     * channel, car wide, is drawn out to {@link #SEEN} and {@link #RELIEF}).
     */
    static final float WHEEL_SEEN = 4500F;
    static final float WHEEL_RELIEF = 1300F;
    /** What shows through a trail where the race tells no colour of the ground. */
    static final int UNDER = 0x6e7682;
    /** The light comes from this way across the ground (as the heaps are lit). */
    static final float LIGHT_X = 0.6F;
    static final float LIGHT_Z = -0.8F;
    /**
     * A car on its wheels ploughs a channel through the bed this share of its
     * body wide (the owner, 2026-12-03, picked "Deep like the picture": a
     * channel as wide as the car, its tyres' ruts along the floor, berms
     * beside it); the car presses the snow left in it down to this many
     * units over the ground.
     */
    static final float CHANNEL_WIDE = 0.94F;
    static final float PACK = 5F;
    /**
     * A channel's berms stand this many times as high above the bed as it is
     * cut into it, at most {@link #BERM_MOST} units, and reach out this many
     * times as far, between {@link #BERM_LEAST_WIDE} and
     * {@link #BERM_MOST_WIDE}: the snow pushed aside piled up beside it.
     */
    static final float BERM_HIGH = 2.2F;
    static final float BERM_MOST = 32F;
    static final float BERM_OUT = 4F;
    static final float BERM_LEAST_WIDE = 14F;
    static final float BERM_MOST_WIDE = 64F;
    /**
     * A channel's walls lean out to a lip this many times as far past its
     * edge as it is cut deep: steep, but turned up the trench to the eye
     * behind the car.
     */
    static final float LIP_OUT = 0.4F;
    /**
     * A channel's berm stands in blocks, as in the picture: each a steep face
     * up from the lip, leaning out this share of its height (0.6 to 1.4 of
     * it), a flat white top falling a little outwards, between these shares
     * of the berm's reach wide, and a short steep side down to the bed.
     */
    static final float BERM_LEAN = 0.5F;
    static final float TOP_LEAST = 0.7F;
    static final float TOP_MORE = 0.3F;
    /** Each block stands this share of its length short of each end: a crack between it and the next. */
    static final float CRACK = 0.08F;
    /**
     * A block stands between this share of the berm's height and all of it
     * at the end towards the trail's older end, and this share of that at
     * the other: a row of blocks stepping up to each next one, its steps
     * facing back along the trail to the eye behind the car, as in the
     * picture.
     */
    static final float BLOCK_LEAST = 0.55F;
    static final float SAW = 0.7F;
    /** How unevenly a piece's berm is split into blocks: each split moved up to half this share of a block. */
    static final float SPLIT_UNEVEN = 0.6F;
    /**
     * How open to the sky a channel's walls, its berms' inner faces and the
     * ruts in its floor are (1 in the open): down in the trench little light
     * reaches them, so they are its deep blue, as in the picture.
     */
    static final float WALL_OPEN = 0.2F;
    static final float INNER_OPEN = 0.35F;
    /**
     * A channel's colours, as in the picture (before the stage's light): its
     * walls the deepest blue, the ruts in its floor nearly as deep, its
     * berms' faces up from it and the steps between their blocks this far
     * from the snow's white to the bed's periwinkle shadow.
     */
    static final int TRENCH = 0x829cc6;
    static final float RUT_SHADE = 0.85F;
    static final float INNER_SHADE = 0.8F;
    static final float BLOCK_SHADE = 0.7F;
    /**
     * In a channel the tyres press their ruts into its packed floor this
     * share of the way out from its middle to where they run, as in the
     * picture: a strip of floor between each rut and the wall.
     */
    static final float RUT_IN = 0.7F;
    /** At least this much of a channel's floor lies between a rut in it and the channel's edge (its wall leans in up to about 4.5). */
    static final float RUT_STRIP = 6F;
    /** Nearer than this a channel's berms are drawn in chunks about {@link #CHUNK} long, each its own height. */
    static final float CHUNKY = 1600F;
    static final float CHUNK = 40F;
    /** Off the flat ground (on a piece above it, in a crater) the snow lies no deeper than this, units. */
    static final float OFF_GROUND = 3F;
    /** Faster than this a car's rear wheels throw a plume of powder, units a tick, and the speed at which it is fullest. */
    static final float PLUME_FROM = 30F;
    static final float PLUME_FULL = 130F;

    /* ------------------------------------------------------------- heaps */

    static final int HEAPS = 160;
    /** A heap's widest and highest, units. */
    static final float HEAP_WIDEST = 62F;
    static final float HEAP_HIGHEST = 24F;
    /** A wheel sliding sideways faster than this throws snow aside, units a tick. */
    static final float DRIFT_FROM = 4F;
    /** How far outside the car a drift's heap lands, beyond half the car's width. */
    static final float DRIFT_ASIDE = 55F;
    /** A heap this near another grows it instead. */
    static final float HEAP_JOINS = 110F;
    /** A heap younger than this many ticks is not flattened by the wheels that made it. */
    static final int HEAP_SETTLES = 14;
    static final int SIDES = 6;
    static final int LIT = 0xf7f9fc;
    static final int SHADE = 0xc3cedd;

    /* ---------------------------------------------------------- the cars */

    /** Ticks of driving that pack the wheel arches full, and of snowfall that fill an open back. */
    static final int ARCH_FILLS = 19 * 30;
    static final int TRUNK_FILLS = 19 * 45;
    /** How full an open back is when a race starts in snow. */
    static final float TRUNK_START = 0.4F;
    /** A landing after this many ticks in the air is a hard one. */
    static final int HARD_LANDING = 12;
    /** A ram pushing this hard shakes snow off both cars, units a tick. */
    static final float RAM_FROM = 3F;
    /** The models with an open back that collects snow. */
    static final String[] OPEN_BACKS = {"drmonster", "masheen"};
    /** Tilted further than this from upright a car lies on its side or roof: the cosine. */
    static final float LYING = 0.35F;

    /* ------------------------------------------------------------ blasts */

    /** How far out a dynamite stick's blast throws the snow: the heaps it leaves ring the blast this far from it. */
    static final float BLAST_THROWS = 300F;
    /** How many heaps a blast leaves round it. */
    static final int BLAST_HEAPS = 9;
    /**
     * A drift or a bank is heard (a soft thump) only when a car runs squarely into it faster than this, units a
     * tick: hit hard (the owner, 2026-12-02). A car at racing speed along a bank or a drift's length only grazes it.
     */
    static final float THUMP_INTO = 150F;
    /** A car is heard thumping into the snow at most once in this many ticks (a second): ploughing on through piece after piece is one hit. */
    static final int THUMP_EVERY = 19;
    private static final int ROUND = 10;
    private static final float GROUND = 250F;

    /* trails: a ring of four-cornered pieces */
    private final float[] rutX = new float[RUTS * 4];
    private final float[] rutZ = new float[RUTS * 4];
    private final float[] rutY = new float[RUTS];
    private final int[] rutTick = new int[RUTS];
    private final boolean[] rutLive = new boolean[RUTS];
    /** How deep each piece is cut into the bed, units, and whether a body cut it (a channel) or a wheel. */
    private final float[] rutCut = new float[RUTS];
    /** How high the snow stands at each piece's edges over its floor's ground: the bed's level, or a channel's packed floor. */
    private final float[] rutTop = new float[RUTS];
    /** What lies under the bed there (the road's colour, the earth's): a wheel's trail through thin snow shows it. */
    private final int[] rutUnder = new int[RUTS];
    private int underNow = UNDER;
    /** The bed's own colour as it lies on the ground now (the stage's ground under snow). */
    int groundRgb = LIT;
    private final boolean[] rutWide = new boolean[RUTS];
    /** Whether a wheel's piece is pressed into a channel's packed floor, and whether the wheels now are. */
    private final boolean[] rutPressed = new boolean[RUTS];
    private boolean pressedNow;
    /** Pieces of channel among {@link #ruts}. */
    int channels;
    private int rutNext;
    int ruts;
    /* per wheel: the trail it is drawing */
    private boolean[] rutOpen = new boolean[0];
    private float[] lastX = new float[0];
    private float[] lastZ = new float[0];
    private float[] edgeLX = new float[0];
    private float[] edgeLZ = new float[0];
    private float[] edgeRX = new float[0];
    private float[] edgeRZ = new float[0];

    /* heaps */
    private final float[] heapX = new float[HEAPS];
    private final float[] heapY = new float[HEAPS];
    private final float[] heapZ = new float[HEAPS];
    private final float[] heapR = new float[HEAPS];
    private final float[] heapH = new float[HEAPS];
    private final int[] heapTick = new int[HEAPS];
    private final boolean[] heapLive = new boolean[HEAPS];
    private int heapNext;
    int heaps;

    /* per car */
    private int cars;
    private float[] drift = new float[0];
    /** The tick each car last thumped into a drift, a bank or a heap. */
    private int[] thumpedAt = new int[0];
    /** For the checks: the thumps heard from heaps the cars hit. */
    int heapThumps;
    /** How much snow a car on its side or roof has pushed up ahead of it, 0 to 1. */
    float[] pushed = new float[0];
    float[] arch = new float[0];
    /** Per player, flakes thrown at their screen in the last tick: their own powerslide, a ram. */
    final int[] atScreen = new int[2];
    /** The snow in the car's open back, 0 to 1; -1 for a car with none. */
    float[] trunk = new float[0];
    private float[] trunkX = new float[0];
    /** The polygon of the car that is the floor of its open back. */
    private int[] trunkPlane = new int[0];
    private float[] trunkY = new float[0];
    private float[] trunkZ = new float[0];
    private float[] trunkWide = new float[0];
    private float[] trunkLong = new float[0];
    /** How high the walls around the open back stand over its floor (0 for a flat deck). */
    private float[] trunkWall = new float[0];
    private int[] lastAir = new int[0];
    /* each car's place and axes after the last tick, and its velocity */
    private float[] pose = new float[0];
    private float[] carV = new float[0];
    private float[] halfWide = new float[0];
    private float[] tyre = new float[0];

    private int seenBlasts;

    final Particles puffs = new Particles(1400);
    /** The bed itself: the cars' shapes pressed into it, its drifts, the snow about the wheels, what blows over it. */
    final SnowBed bed = new SnowBed(this);
    /** The bed's faceted top round the eye, which the trails cut into. */
    final SnowField field = new SnowField();
    /** The road's packed snow and its ruts, and the banks along it. */
    final SnowRoads roads = new SnowRoads(this);
    /** The eye of the frame being drawn: the trails are cut where they come too near it. */
    final Ahead eye = new Ahead();
    private float windX;
    private float windZ;
    private Gusts gusts;
    /** How high each car's floor stands over the ground. */
    private float[] clearance = new float[0];
    /** Since the race started: puffs of powder thrown behind wheels at speed. */
    int plumes;

    /** The wind the next race's snow blows in, and its gusts. */
    void wind(float x, float z, Gusts blowing) {
        windX = x;
        windZ = z;
        gusts = blowing;
    }

    private final Dice dice = new Dice(0L, "weather snow");
    private boolean on;
    private int tick;
    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] p = new float[3];
    private final float[] q = new float[3];
    private final float[] cx = new float[ROUND];
    private final float[] cy = new float[ROUND];
    private final float[] cz = new float[ROUND];

    /** For the checks: since the race started, puffs thrown, lumps knocked out of open backs, sounds asked for. */
    int thrown;
    int lumps;
    int heard;
    /** Drawn in the last frame: trail pieces, heaps, polygons on cars. */
    int drawnRuts;
    int drawnHeaps;
    /** Sides and tops drawn since the last frame was queued: of the heaps lying, and of those cars push along. */
    int drawnSides;
    int drawnPushed;

    /** A race starts in snow (or snow joins one). */
    void start(RaceView r) {
        on = true;
        tick = r.tick;
        dice.reset(r.seed, "weather snow");
        puffs.clear();
        java.util.Arrays.fill(rutLive, false);
        java.util.Arrays.fill(heapLive, false);
        rutNext = 0;
        ruts = 0;
        heapNext = 0;
        heaps = 0;
        seenBlasts = Weather.blasts();
        thrown = 0;
        lumps = 0;
        heard = 0;
        plumes = 0;
        channels = 0;
        cars = r.cars;
        shapes = r.shape;
        humans = Math.max(1, Math.min(r.humans, r.cars));
        if (drift.length < cars) {
            drift = new float[cars];
            pushed = new float[cars];
            arch = new float[cars];
            trunk = new float[cars];
            trunkX = new float[cars];
            trunkPlane = new int[cars];
            trunkY = new float[cars];
            trunkZ = new float[cars];
            trunkWide = new float[cars];
            trunkLong = new float[cars];
            trunkWall = new float[cars];
            lastAir = new int[cars];
            thumpedAt = new int[cars];
            pose = new float[cars * 12];
            carV = new float[cars * 3];
            halfWide = new float[cars];
            tyre = new float[cars];
            clearance = new float[cars];
            // a trail for each wheel, and after those one for each body
            int wheels = cars * (RaceView.WHEELS + 1);
            rutOpen = new boolean[wheels];
            lastX = new float[wheels];
            lastZ = new float[wheels];
            edgeLX = new float[wheels];
            edgeLZ = new float[wheels];
            edgeRX = new float[wheels];
            edgeRZ = new float[wheels];
        }
        java.util.Arrays.fill(rutOpen, false);
        for (int c = 0; c < cars; c++) {
            drift[c] = 0F;
            pushed[c] = 0F;
            arch[c] = 0F;
            lastAir[c] = 0;
            thumpedAt[c] = tick - THUMP_EVERY;
            CarShape s = r.shape[c];
            halfWide[c] = s != null && s.maxX > s.minX ? (s.maxX - s.minX) / 2F : 40F;
            tyre[c] = s != null && s.wheelHalfWidth[2] > 0F ? Math.max(8F, s.wheelHalfWidth[2] * 2F) : 14F;
            trunk[c] = openBack(r.modelName[c]) && findBack(c, s) ? TRUNK_START : -1F;
            clearance[c] = s != null && s.wheelRadius[2] > 0F ? Math.max(4F, s.hubY[2] + s.wheelRadius[2] - s.maxY)
                    : 16F;
        }
        if (gusts == null) {
            gusts = new Gusts();
            gusts.start(r.seed);
        }
        bed.start(r, windX, windZ, gusts);
        roads.start(r);
        field.start(r, roads);
        place(r);
        if (Boolean.getBoolean("nfm.weather.show")) {
            show(r);
        }
    }

    /**
     * For a hidden test run's screenshots ({@code -Dnfm.weather.show=true}):
     * heaps of every size beside the first car, every arch packed and every
     * open back full, so one frame at the start shows them all.
     */
    private void show(RaceView r) {
        for (int k = 0; k < 6; k++) {
            float size = (k + 1) / 6F;
            heap(r.x[0] + (k % 2 == 0 ? -1F : 1F) * (170F + 45F * k), GROUND, r.z[0] + 120F + 150F * k,
                    20F + 42F * size, 7F + 17F * size);
        }
        for (int c = 0; c < cars; c++) {
            arch[c] = 1F;
            if (trunk[c] >= 0F) {
                trunk[c] = 1F;
            }
        }
    }

    /** No race in snow. */
    void stop() {
        on = false;
        cars = 0;
        ruts = 0;
        heaps = 0;
        puffs.clear();
        bed.stop();
        roads.stop();
        field.stop();
    }

    private static boolean openBack(String model) {
        for (String name : OPEN_BACKS) {
            if (name.equals(model)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The open back of car {@code c}: the biggest level panel that faces
     * up behind all of the car's glass and below its roof. False if the
     * model has none.
     */
    private boolean findBack(int c, CarShape s) {
        if (s == null) {
            return false;
        }
        float glassBack = Float.MAX_VALUE;
        for (int i = 0; i < s.planes; i++) {
            for (int k = s.first[i]; s.glass[i] && k < s.first[i] + s.count[i]; k++) {
                glassBack = Math.min(glassBack, s.z[k]);
            }
        }
        if (glassBack == Float.MAX_VALUE) {
            return false;
        }
        float high = s.maxY - s.minY;
        float best = 0F;
        for (int i = 0; i < s.planes; i++) {
            if (s.glass[i] || s.wheel[i] >= 0 || s.count[i] < 3) {
                continue;
            }
            float x0 = Float.MAX_VALUE;
            float x1 = -Float.MAX_VALUE;
            float y0 = Float.MAX_VALUE;
            float y1 = -Float.MAX_VALUE;
            float z0 = Float.MAX_VALUE;
            float z1 = -Float.MAX_VALUE;
            for (int k = s.first[i]; k < s.first[i] + s.count[i]; k++) {
                x0 = Math.min(x0, s.x[k]);
                x1 = Math.max(x1, s.x[k]);
                y0 = Math.min(y0, s.y[k]);
                y1 = Math.max(y1, s.y[k]);
                z0 = Math.min(z0, s.z[k]);
                z1 = Math.max(z1, s.z[k]);
            }
            // level, behind the glass, below the roof and above the floor pan, across the car's middle
            boolean level = y1 - y0 <= 0.04F * high + 1F;
            float area = (x1 - x0) * (z1 - z0);
            if (level && z1 <= glassBack + 2F && y0 < s.minY + 0.85F * high && y0 > s.minY + 0.15F * high && x0 < 0F
                    && x1 > 0F && area > best) {
                best = area;
                trunkPlane[c] = i;
                trunkX[c] = (x0 + x1) / 2F;
                trunkY[c] = y0;
                trunkZ[c] = (z0 + z1) / 2F;
                trunkWide[c] = (x1 - x0) / 2F;
                trunkLong[c] = (z1 - z0) / 2F;
            }
        }
        if (best <= 0F) {
            return false;
        }
        // the walls around it (a pickup's sides and tailgate): the highest of the body over its edges, not the cab
        float top = trunkY[c];
        for (int i = 0; i < s.planes; i++) {
            for (int k = s.first[i]; !s.glass[i] && s.wheel[i] < 0 && k < s.first[i] + s.count[i]; k++) {
                if (Math.abs(s.x[k] - trunkX[c]) <= trunkWide[c] * 1.7F
                        && Math.abs(s.z[k] - trunkZ[c]) <= trunkLong[c] * 1.3F && s.y[k] < top
                        && s.y[k] > trunkY[c] - 0.35F * high) {
                    top = s.y[k];
                }
            }
        }
        trunkWall[c] = trunkY[c] - top;
        return true;
    }

    /** Each car's place, axes and velocity after the tick. */
    private void place(RaceView r) {
        for (int c = 0; c < cars; c++) {
            int at = c * 12;
            r.toWorld(c, 0F, 0F, 0F, p);
            pose[at] = p[0];
            pose[at + 1] = p[1];
            pose[at + 2] = p[2];
            for (int axis = 0; axis < 3; axis++) {
                r.toWorld(c, axis == 0 ? 1F : 0F, axis == 1 ? 1F : 0F, axis == 2 ? 1F : 0F, q);
                pose[at + 3 + axis * 3] = q[0] - p[0];
                pose[at + 4 + axis * 3] = q[1] - p[1];
                pose[at + 5 + axis * 3] = q[2] - p[2];
            }
            carV[c * 3] = r.vx[c];
            carV[c * 3 + 1] = r.vy[c];
            carV[c * 3 + 2] = r.vz[c];
        }
    }

    /** How deep the snow lies, 0 to 1: more of it is thrown and piled the deeper it is. */
    private float depth = 1F;

    /* -------------------------------------------------------------- tick */

    /** One tick of a race in snow lying {@code deep} (0 to 1). */
    void tick(RaceView r, float deep) {
        if (!on || r.cars != cars) {
            start(r);
        }
        tick = r.tick;
        depth = deep;
        java.util.Arrays.fill(atScreen, 0);
        blasts();
        for (int c = 0; c < cars; c++) {
            car(r, c);
        }
        rams(r);
        bed.tick(r, SnowBed.deep(deep));
        field.tick(SnowBed.deep(deep), r.groundColor);
        roads.tick(r, SnowBed.deep(deep), r.groundColor);
        place(r);
        // the powder drifts off with the wind, farther in a gust
        float blow = 2F + 8F * gusts.at(tick);
        puffs.tick(windX * blow, windZ * blow);
    }

    private void car(RaceView r, int c) {
        float speed = r.groundSpeed(c);
        boolean landed = r.grounded[c] && lastAir[c] > 0;
        boolean hard = landed && lastAir[c] >= HARD_LANDING;
        float sliding = 0F;
        int touching = 0;
        boolean trails = c < humans || nearPlayer(r, c);
        // on the flat ground the bed lies at its level; on a piece above it, or in a crater, thinly
        float under = groundUnder(r, c);
        float rise = Math.abs(under - GROUND) < 1F ? SnowField.level(SnowBed.deep(depth)) : OFF_GROUND;
        int down = 0;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            down += r.contact[c * RaceView.WHEELS + w] && !r.wasted[c] ? 1 : 0;
        }
        // the body ploughs its channel; the wheels press their ruts into its floor
        boolean ploughs = down >= 2 && trails && rise > OFF_GROUND && !onRamp(r, c);
        pressedNow = ploughs;
        double yaw = Math.toRadians(r.xz[c]);
        float acrossX = (float) Math.cos(yaw);
        float acrossZ = (float) Math.sin(yaw);
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            if (!r.contact[at] || r.wasted[c]) {
                rutOpen[at] = false;
                continue;
            }
            touching++;
            float x = r.wheelX[at];
            float y = r.wheelY[at];
            float z = r.wheelZ[at];
            underNow = r.groundRgb[at] != 0 ? r.groundRgb[at] : UNDER;
            if (r.onRamp[at] || !trails || w < 2 && c >= humans) {
                rutOpen[at] = false;
            } else {
                float top = ploughs ? PACK : Math.abs(y - GROUND) < 1F ? rise : OFF_GROUND;
                // in a channel, pressed into its floor a strip in from its wall (as in the picture)
                float in = 0F;
                if (ploughs) {
                    float side = (x - r.x[c]) * acrossX + (z - r.z[c]) * acrossZ;
                    float most = Math.max(0F, halfWide[c] * CHANNEL_WIDE - tyre[c] / 2F - RUT_STRIP);
                    in = side - Math.copySign(Math.min(Math.abs(side) * RUT_IN, most), side);
                }
                rut(at, x - acrossX * in, y, z - acrossZ * in, tyre[c],
                        Math.max(RUT_STEP_LEAST, Math.min(RUT_STEP_MOST, speed * 2F)), top, top, false);
            }
            // powder behind the rear wheels at speed: a plume that hangs and blows off with the wind
            float plume = Math.max(0F, Math.min(1F, (speed - PLUME_FROM) / (PLUME_FULL - PLUME_FROM)));
            // (thin and low: the chase camera looks through it)
            if (w >= 2 && plume > 0F && trails && dice.next() < 0.15F + 0.45F * plume) {
                powder(x, y, z, r.vx[c] * 0.4F + dice.between(-2F, 2F), -(2F + 4F * plume),
                        r.vz[c] * 0.4F + dice.between(-2F, 2F), 10F, 26F + 26F * plume, 0.1F + 0.1F * plume);
                plumes++;
            }
            if (landed) {
                // a landing throws the snow up around each wheel
                for (int k = 0; k < (hard ? 3 : 1); k++) {
                    puff(x, y, z, r.vx[c] * 0.3F + dice.between(-4F, 4F), -dice.between(2F, 6F),
                            r.vz[c] * 0.3F + dice.between(-4F, 4F), 14F, 34F);
                }
            }
            float slip = Math.abs(r.slipSide[at]);
            if (slip >= DRIFT_FROM && speed > 4F) {
                sliding += slip;
                // a powerslide shoots the snow out from under the wheel, the harder and faster the more
                // (the owner, 2026-12-01: "many more snow particles shooting from under the wheels with speed")
                float slide = Math.min(1F, (slip - DRIFT_FROM) / 14F);
                float pace = Math.min(1F, speed / 40F);
                float fast = 0.6F + 0.4F * pace;
                float ox = x - r.x[c];
                float oz = z - r.z[c];
                float o = (float) Math.sqrt(ox * ox + oz * oz) + 1F;
                for (int k = 0; k < 1 + (int) (slide * (2F + 3F * pace)); k++) {
                    float out = dice.between(2F, 5F + 8F * slide) * fast;
                    puff(x, y, z, r.vx[c] * 0.5F + ox / o * out + dice.between(-2F, 2F),
                            -dice.between(3F, 6F + 6F * slide) * fast,
                            r.vz[c] * 0.5F + oz / o * out + dice.between(-2F, 2F), 8F + 4F * slide, 24F + 20F * slide);
                }
                if (slide > 0.4F && dice.next() < 0.3F * slide) {
                    Weather.lump(x, y - 4F, z, r.vx[c] * 0.6F + ox / o * 6F * fast, -dice.between(4F, 9F),
                            r.vz[c] * 0.6F + oz / o * 6F * fast, dice.between(5F, 9F));
                }
                if (c < atScreen.length && slide > 0.5F && dice.next() < 0.25F * slide) {
                    atScreen[c]++;
                }
            }
        }
        if (touching > 0 && speed > 4F) {
            arch[c] = Math.min(1F, arch[c] + 1F / ARCH_FILLS);
        }
        // the body's own channel, as wide as the car, its floor packed down
        int body = cars * RaceView.WHEELS + c;
        float cut = rise - PACK;
        if (ploughs) {
            rut(body, r.x[c], under, r.z[c], halfWide[c] * 2F * CHANNEL_WIDE,
                    Math.max(RUT_STEP_LEAST * 2F, Math.min(RUT_STEP_MOST, speed * 2F)), cut, rise, true);
            if (speed > 10F && dice.next() < 0.06F + 0.006F * cut) {
                // ploughing: now and then a lump breaks off the wave at its nose
                float side = dice.between(-1F, 1F) * halfWide[c];
                float nx = r.x[c] + r.vx[c] * 2.5F + acrossX * side;
                float nz = r.z[c] + r.vz[c] * 2.5F + acrossZ * side;
                Weather.lump(nx, groundUnder(r, c) - 6F, nz, r.vx[c] * 0.8F + dice.between(-4F, 4F),
                        -dice.between(3F, 8F), r.vz[c] * 0.8F + dice.between(-4F, 4F), dice.between(7F, 12F));
                puff(nx, groundUnder(r, c), nz, r.vx[c] * 0.6F + dice.between(-3F, 3F), -dice.between(2F, 5F),
                        r.vz[c] * 0.6F + dice.between(-3F, 3F), 10F, 26F);
            }
        } else {
            rutOpen[body] = false;
        }
        if (down >= 2 && trails && Math.abs(under - GROUND) < 1F) {
            roads.through(r, c, halfWide[c], dice); // a bank it drives into breaks
        }
        if (trunk[c] >= 0F) {
            trunk[c] = Math.min(1F, trunk[c] + 1F / TRUNK_FILLS);
        }
        if (sliding > 0F) {
            drifting(r, c, sliding);
        }
        lying(r, c, speed);
        if (hard) {
            arch[c] *= 0.3F;
            if (trunk[c] > 0.1F) {
                knockedOut(r, c);
            }
        }
        if (touching > 0 && speed > 6F) {
            flatten(r, c);
        }
        lastAir[c] = r.airTicks[c];
    }

    private static boolean onRamp(RaceView r, int c) {
        for (int w = 0; w < RaceView.WHEELS; w++) {
            if (r.onRamp[c * RaceView.WHEELS + w]) {
                return true;
            }
        }
        return false;
    }

    /** How high car {@code c}'s floor stands over the ground. */
    float clearance(int c) {
        return c >= 0 && c < clearance.length ? clearance[c] : 16F;
    }

    /** True if car {@code c} is near enough to a player for its marks to matter. */
    boolean marks(RaceView r, int c) {
        return c < humans || nearPlayer(r, c);
    }

    private boolean nearPlayer(RaceView r, int c) {
        for (int h = 0; h < humans; h++) {
            float dx = r.x[c] - r.x[h];
            float dz = r.z[c] - r.z[h];
            if (dx * dx + dz * dz < RUTS_WITHIN * RUTS_WITHIN) {
                return true;
            }
        }
        return false;
    }

    /**
     * Trail {@code at} (a wheel's, or a body's channel if {@code body}) goes
     * on to {@code (x, y, z)}, cut {@code cut} deep into snow standing
     * {@code top} over the ground there.
     */
    private void rut(int at, float x, float y, float z, float wide, float step, float cut, float top, boolean body) {
        if (!rutOpen[at]) {
            rutOpen[at] = true;
            lastX[at] = x;
            lastZ[at] = z;
            edgeLX[at] = Float.NaN;
            return;
        }
        float dx = x - lastX[at];
        float dz = z - lastZ[at];
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len < step) {
            return;
        }
        if (len > 600F) {
            // set down somewhere else (a reset): a new trail
            lastX[at] = x;
            lastZ[at] = z;
            edgeLX[at] = Float.NaN;
            return;
        }
        float half = wide / 2F;
        float ox = -dz / len * half;
        float oz = dx / len * half;
        int i = rutNext;
        rutNext = (rutNext + 1) % RUTS;
        if (!rutLive[i]) {
            ruts++;
        } else if (rutWide[i]) {
            channels--;
        }
        rutLive[i] = true;
        rutCut[i] = cut;
        rutTop[i] = top;
        rutWide[i] = body;
        rutUnder[i] = underNow;
        rutPressed[i] = !body && pressedNow;
        if (body) {
            channels++;
        }
        boolean joined = !Float.isNaN(edgeLX[at]);
        rutX[i * 4] = joined ? edgeLX[at] : lastX[at] + ox;
        rutZ[i * 4] = joined ? edgeLZ[at] : lastZ[at] + oz;
        rutX[i * 4 + 1] = joined ? edgeRX[at] : lastX[at] - ox;
        rutZ[i * 4 + 1] = joined ? edgeRZ[at] : lastZ[at] - oz;
        rutX[i * 4 + 2] = x - ox;
        rutZ[i * 4 + 2] = z - oz;
        rutX[i * 4 + 3] = x + ox;
        rutZ[i * 4 + 3] = z + oz;
        rutY[i] = y;
        rutTick[i] = tick;
        edgeLX[at] = x + ox;
        edgeLZ[at] = z + oz;
        edgeRX[at] = x - ox;
        edgeRZ[at] = z - oz;
        lastX[at] = x;
        lastZ[at] = z;
    }

    /** Car {@code c}'s wheels slide sideways, {@code sliding} in all: the snow they plough goes to the outside of the slide. */
    private void drifting(RaceView r, int c, float sliding) {
        drift[c] += sliding * 0.012F * (0.5F + 0.5F * depth);
        if (drift[c] < 1F) {
            return;
        }
        drift[c] -= 1F;
        // sideways to the car's heading, the way it slides
        double yaw = Math.toRadians(r.xz[c]);
        float hx = (float) -Math.sin(yaw);
        float hz = (float) Math.cos(yaw);
        float along = r.vx[c] * hx + r.vz[c] * hz;
        float sx = r.vx[c] - along * hx;
        float sz = r.vz[c] - along * hz;
        float side = (float) Math.sqrt(sx * sx + sz * sz);
        if (side < 0.5F) {
            // sliding on the spot: to the car's right or left, as the wheels slip
            sx = hz;
            sz = -hx;
            side = 1F;
        }
        float out = halfWide[c] + DRIFT_ASIDE + dice.between(0F, 25F);
        heap(r.x[c] + sx / side * out + hx * dice.between(-30F, 30F), groundUnder(r, c),
                r.z[c] + sz / side * out + hz * dice.between(-30F, 30F), 26F, 9F);
    }

    /** A car on its side or roof, sliding: it pushes snow ahead of it and leaves it where it stops. */
    private void lying(RaceView r, int c, float speed) {
        double roll = Math.toRadians(r.xy[c]);
        double pitch = Math.toRadians(r.zy[c]);
        boolean down = (r.capsized[c] || Math.cos(roll) * Math.cos(pitch) < LYING) && r.y[c] > GROUND - 100F
                && Math.abs(r.vy[c]) < 9F;
        if (down && speed > 3F) {
            pushed[c] = Math.min(1F, pushed[c] + speed * 0.0016F * (0.5F + 0.5F * depth));
            if (dice.next() < 0.6F) {
                float lead = halfWide[c] * 0.8F / Math.max(1F, speed);
                puff(r.x[c] + r.vx[c] * lead, GROUND, r.z[c] + r.vz[c] * lead, r.vx[c] * 0.5F + dice.between(-3F, 3F),
                        -dice.between(2F, 5F), r.vz[c] * 0.5F + dice.between(-3F, 3F), 10F, 30F);
            }
        } else if (pushed[c] > 0F) {
            if (pushed[c] > 0.12F) {
                // where it stopped (or got back on its wheels): the snow it pushed stays
                float lead = halfWide[c] * 0.9F;
                float vx = carV[c * 3];
                float vz = carV[c * 3 + 2];
                float v = (float) Math.sqrt(vx * vx + vz * vz);
                float ax = v > 0.5F ? vx / v : 0F;
                float az = v > 0.5F ? vz / v : 1F;
                heap(r.x[c] + ax * lead, GROUND, r.z[c] + az * lead, 26F + 36F * pushed[c], 9F + 15F * pushed[c]);
                if (pushed[c] > 0.5F) {
                    sound(r.x[c], r.y[c], r.z[c], 0.3F + 0.4F * pushed[c]);
                }
            }
            pushed[c] = 0F;
        }
    }

    /** A hard landing: the snow in car {@code c}'s open back is thrown out, in lumps that stay where they land. */
    private void knockedOut(RaceView r, int c) {
        float load = trunk[c];
        trunk[c] = 0F;
        r.toWorld(c, trunkX[c], trunkY[c], trunkZ[c], p);
        int n = 2 + (int) (load * 2.5F);
        for (int k = 0; k < n; k++) {
            float ox = dice.between(-90F, 90F);
            float oz = dice.between(-90F, 90F);
            heap(p[0] + ox - r.vx[c] * 2F, groundUnder(r, c), p[2] + oz - r.vz[c] * 2F, 14F + 12F * load,
                    5F + 6F * load);
            lumps++;
        }
        for (int k = 0; k < 10; k++) {
            puff(p[0], p[1], p[2], r.vx[c] * 0.5F + dice.between(-6F, 6F), -dice.between(3F, 9F),
                    r.vz[c] * 0.5F + dice.between(-6F, 6F), 12F, 36F);
        }
        sound(p[0], p[1], p[2], 0.5F + 0.4F * load);
    }

    /** Each ram shakes snow off both cars. */
    private void rams(RaceView r) {
        for (int k = 0; k < r.rams; k++) {
            if (Math.abs(r.ramPush[k]) < RAM_FROM) {
                continue;
            }
            shaken(r, r.ramCar[k]);
            shaken(r, r.ramOther[k]);
            // and a burst out of the gap between them, thrown hard
            int wa = r.ramCar[k] * RaceView.WHEELS + r.ramWheel[k];
            int wb = r.ramOther[k] * RaceView.WHEELS + r.ramOtherWheel[k];
            float hard = Math.min(1F, Math.abs(r.ramPush[k]) / 12F);
            float x = (r.wheelX[wa] + r.wheelX[wb]) / 2F;
            float y = Math.max(r.wheelY[wa], r.wheelY[wb]);
            float z = (r.wheelZ[wa] + r.wheelZ[wb]) / 2F;
            float vx = (r.vx[r.ramCar[k]] + r.vx[r.ramOther[k]]) * 0.25F;
            float vz = (r.vz[r.ramCar[k]] + r.vz[r.ramOther[k]]) * 0.25F;
            for (int n = 0; n < 3 + (int) (6F * hard); n++) {
                puff(x, y, z, vx + dice.between(-8F, 8F) * (0.5F + hard), -dice.between(3F, 8F + 6F * hard),
                        vz + dice.between(-8F, 8F) * (0.5F + hard), 10F, 30F + 20F * hard);
            }
            for (int c : new int[] {r.ramCar[k], r.ramOther[k]}) {
                if (c >= 0 && c < atScreen.length) {
                    atScreen[c] += 1 + (int) (2F * hard);
                }
            }
        }
    }

    private void shaken(RaceView r, int c) {
        if (c < 0 || c >= cars) {
            return;
        }
        float had = arch[c] + Math.max(0F, trunk[c]);
        arch[c] *= 0.4F;
        if (trunk[c] > 0F) {
            trunk[c] *= 0.6F;
        }
        int n = 3 + (int) (had * 4F);
        for (int k = 0; k < n; k++) {
            puff(r.x[c] + dice.between(-40F, 40F), r.y[c] - dice.between(0F, 30F), r.z[c] + dice.between(-40F, 40F),
                    r.vx[c] * 0.6F + dice.between(-5F, 5F), -dice.between(1F, 6F),
                    r.vz[c] * 0.6F + dice.between(-5F, 5F), 9F, 26F);
        }
    }

    /** The wheels of car {@code c} run through the heaps: each is flattened and spreads. */
    private void flatten(RaceView r, int c) {
        for (int i = 0; i < HEAPS; i++) {
            if (!heapLive[i] || tick - heapTick[i] < HEAP_SETTLES) {
                continue;
            }
            float dx = heapX[i] - r.x[c];
            float dz = heapZ[i] - r.z[c];
            float reach = heapR[i] + halfWide[c] + 80F;
            if (dx * dx + dz * dz > reach * reach) {
                continue;
            }
            for (int w = 0; w < RaceView.WHEELS; w++) {
                int at = c * RaceView.WHEELS + w;
                float wx = heapX[i] - r.wheelX[at];
                float wz = heapZ[i] - r.wheelZ[at];
                if (r.contact[at] && wx * wx + wz * wz < heapR[i] * heapR[i] * 0.7F) {
                    for (int k = 0; k < 3; k++) {
                        puff(heapX[i], heapY[i] - heapH[i] * 0.5F, heapZ[i], r.vx[c] * 0.4F + dice.between(-5F, 5F),
                                -dice.between(2F, 6F), r.vz[c] * 0.4F + dice.between(-5F, 5F), 10F, 30F);
                    }
                    for (int k = 0; k < 2 && heapH[i] > 6F; k++) {
                        Weather.lump(heapX[i] + dice.between(-12F, 12F), heapY[i] - heapH[i] * 0.6F,
                                heapZ[i] + dice.between(-12F, 12F), r.vx[c] * 0.5F + dice.between(-5F, 5F),
                                -dice.between(4F, 9F), r.vz[c] * 0.5F + dice.between(-5F, 5F),
                                dice.between(7F, 13F));
                    }
                    // a soft thump only when it is hit hard (the owner, 2026-12-02), as a drift or a bank: the car
                    // running squarely into it, at most once a second
                    if (heapH[i] > 5F) {
                        float apart = (float) Math.sqrt(dx * dx + dz * dz);
                        float into = apart > 1F ? (r.vx[c] * dx + r.vz[c] * dz) / apart : r.groundSpeed(c);
                        if (thump(r, c, into, 0.2F + 0.012F * heapH[i])) {
                            heapThumps++;
                        }
                    }
                    heapH[i] *= 0.5F;
                    heapR[i] = Math.min(HEAP_WIDEST, heapR[i] * 1.1F);
                    heapTick[i] = tick;
                    if (heapH[i] < 2.5F) {
                        heapLive[i] = false;
                        heaps--;
                    }
                    break;
                }
            }
        }
    }

    /** Snow lands at {@code (x, z)} on ground at height {@code y}: a heap {@code r} wide and {@code h} high, or more of one already there. */
    void heap(float x, float y, float z, float r, float h) {
        for (int i = 0; i < HEAPS; i++) {
            float dx = heapX[i] - x;
            float dz = heapZ[i] - z;
            if (heapLive[i] && dx * dx + dz * dz < HEAP_JOINS * HEAP_JOINS && Math.abs(heapY[i] - y) < 20F) {
                heapR[i] = Math.min(HEAP_WIDEST, heapR[i] + r * 0.16F);
                heapH[i] = Math.min(HEAP_HIGHEST, heapH[i] + h * 0.22F);
                heapTick[i] = tick;
                return;
            }
        }
        int i = heapNext;
        heapNext = (heapNext + 1) % HEAPS;
        if (!heapLive[i]) {
            heaps++;
        }
        heapLive[i] = true;
        heapX[i] = x;
        heapY[i] = y;
        heapZ[i] = z;
        heapR[i] = Math.min(HEAP_WIDEST, r);
        heapH[i] = Math.min(HEAP_HIGHEST, h);
        heapTick[i] = tick;
    }

    static float groundUnder(RaceView r, int c) {
        float sum = 0F;
        int n = 0;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            if (r.contact[at] && !r.onRamp[at]) {
                sum += r.wheelY[at];
                n++;
            }
        }
        return n > 0 ? sum / n : GROUND;
    }

    /** A cloud of powder: it hangs, thins and blows off with the wind. */
    void powder(float x, float y, float z, float vx, float vy, float vz, float from, float to, float cover) {
        int i = puffs.add(x, y - 5F, z, vx, vy, vz, dice.between(8F, 13F), from, to, LIT, cover, 0.08F, 0F, false);
        puffs.water(i);
        thrown++;
    }

    /** The snow's own dice, for the bed. */
    Dice dice() {
        return dice;
    }

    void puff(float x, float y, float z, float vx, float vy, float vz, float from, float to) {
        int i = puffs.add(x, y - 3F, z, vx, vy, vz, dice.between(9F, 16F), from, to, LIT, 0.34F, 0.1F, -0.25F,
                false);
        puffs.water(i); // not smoke: the weather does not beat it down
        thrown++;
    }

    /**
     * Car {@code c} broke a drift, a bank or a heap running into it at {@code into} units a tick: a soft thump
     * at {@code gain} if it hit it hard, and not again while it ploughs on. True if it was heard.
     */
    boolean thump(RaceView r, int c, float into, float gain) {
        if (into > THUMP_INTO && tick - thumpedAt[c] >= THUMP_EVERY) {
            thumpedAt[c] = tick;
            sound(r.x[c], r.y[c], r.z[c], gain);
            return true;
        }
        return false;
    }

    void sound(float x, float y, float z, float gain) {
        if (Features.hooks().sound3d()) {
            Sound3D.pointSound(x, y, z, WeatherSounds.HIT, gain, dice.between(0.9F, 1.1F));
        }
        heard++;
    }

    /* ------------------------------------------------------------ blasts */

    /**
     * The explosions since the last tick: each throws the snow around it
     * outwards. The trails and heaps inside the blast are gone, a ring of
     * heaps lies round its edge and powder flies; the snow under it stays
     * white.
     */
    private void blasts() {
        int now = Weather.blasts();
        if (now < seenBlasts) {
            seenBlasts = now;
        }
        for (int n = Math.max(seenBlasts, now - Weather.BLASTS); n < now; n++) {
            int slot = n % Weather.BLASTS;
            float x = Weather.blastX(slot);
            float y = Weather.blastGround(slot);
            float z = Weather.blastZ(slot);
            float reach = BLAST_THROWS * Math.max(0.5F, Weather.blastSize(slot));
            int dug = Craters.SEEN.at(x, z, 1F);
            // a crater dug in the race: its bowl and lip are bare of what lay there, the heaps thrown onto its crest
            float from = dug >= 0 ? Craters.CREST * Craters.SEEN.size(dug) : reach * 0.85F;
            float to = dug >= 0 ? Craters.LIP_END * Craters.SEEN.size(dug) : reach * 1.1F;
            sweep(x, z, dug >= 0 ? to : reach * 0.8F);
            float turn = dice.between(0F, 6.2831855F);
            for (int k = 0; k < BLAST_HEAPS; k++) {
                double a = turn + 2D * Math.PI * k / BLAST_HEAPS;
                float out = dice.between(from, to);
                float hx = x + (float) Math.cos(a) * out;
                float hz = z + (float) Math.sin(a) * out;
                heap(hx, dug >= 0 ? Craters.SEEN.ground(hx, hz) : y, hz, dice.between(40F, 70F),
                        dice.between(12F, 22F));
            }
            for (int k = 0; k < 14; k++) {
                double a = 2D * Math.PI * k / 14D;
                float out = dice.between(6F, 14F);
                puff(x + (float) Math.cos(a) * reach * 0.5F, y, z + (float) Math.sin(a) * reach * 0.5F,
                        (float) Math.cos(a) * out, -dice.between(4F, 10F), (float) Math.sin(a) * out, 18F, 50F);
            }
        }
        seenBlasts = now;
    }

    /** The heaps, trails and imprints within {@code r} of {@code (x, z)} are thrown out: the snow there is fresh again. */
    private void sweep(float x, float z, float r) {
        for (int i = 0; i < HEAPS; i++) {
            float dx = heapX[i] - x;
            float dz = heapZ[i] - z;
            if (heapLive[i] && dx * dx + dz * dz < r * r) {
                heapLive[i] = false;
                heaps--;
            }
        }
        for (int i = 0; i < RUTS; i++) {
            float dx = rutX[i * 4] - x;
            float dz = rutZ[i * 4] - z;
            if (rutLive[i] && dx * dx + dz * dz < r * r) {
                rutLive[i] = false;
                ruts--;
                if (rutWide[i]) {
                    channels--;
                }
            }
        }
        bed.sweep(x, z, r);
    }

    /* ------------------------------------------------------------ drawing */

    /**
     * Queues what the snow shows: the trails and the bare ground as one
     * ground item ({@code groundItem}), each heap by its distance (from
     * {@code heapBase}), the snow on each car after the car (from
     * {@code carBase}), the puffs (from {@code puffBase}).
     */
    void queue(DrawQueue queue, int fieldItem, int roadItem, int groundItem, int heapBase, int carBase, int puffBase,
            int bedItem, int driftBase, int wheelBase, int bankBase) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        eye.from(queue);
        drawnHeaps = 0;
        drawnSides = 0;
        drawnPushed = 0;
        if (!on) {
            return;
        }
        for (int c = 0; c < cars; c++) {
            int at = c * 12;
            if (!near(pose[at], pose[at + 2], 5000F)) {
                continue;
            }
            if (arch[c] > 0.08F) {
                queue.after(c, carBase + c * CAR_PARTS); // on the outside of the side that faces the eye
            }
            if (trunk[c] > 0.05F) {
                // a part of the car: among its polygons, after the floor it lies on, so the cab and the walls cover it
                float ly = trunkY[c] - trunkWall[c] * 0.5F;
                queue.within(c, trunkPlane[c], pose[at] + pose[at + 3] * trunkX[c] + pose[at + 6] * ly
                        + pose[at + 9] * trunkZ[c], pose[at + 1] + pose[at + 4] * trunkX[c] + pose[at + 7] * ly
                        + pose[at + 10] * trunkZ[c], pose[at + 2] + pose[at + 5] * trunkX[c] + pose[at + 8] * ly
                        + pose[at + 11] * trunkZ[c], carBase + c * CAR_PARTS + 1);
            }
            if (pushed[c] > 0.05F) {
                queue.within(c, -1, pose[at], GROUND - 10F, pose[at + 2], carBase + c * CAR_PARTS + 2);
            }
        }
        field.queue(queue, fieldItem); // the bed's top first: the trails are cut into it
        roads.queue(queue, roadItem, bankBase); // the road's snow beside it, and the banks by their distance
        if (ruts > 0) {
            queue.ground(groundItem);
        }
        bed.queue(queue, bedItem, driftBase, wheelBase);
        for (int i = 0; i < HEAPS; i++) {
            if (heapLive[i] && near(heapX[i], heapZ[i], SEEN)) {
                // pulled a little towards the eye, so the road under it is drawn first
                // (beside or under a car it is drawn as a part of the car, so it does not show through it)
                queue.near(eyeX + (heapX[i] - eyeX) * 0.97F, eyeY + (heapY[i] - lift(heapY[i]) - eyeY) * 0.97F,
                        eyeZ + (heapZ[i] - eyeZ) * 0.97F, heapBase + i);
            }
        }
        puffs.queue(queue, puffBase);
    }

    private boolean near(float x, float z, float far) {
        float dx = x - eyeX;
        float dz = z - eyeZ;
        return dx * dx + dz * dz < far * far;
    }

    /**
     * Draws the trails near enough to see, each the farthest first: the
     * channels' floors, the wheels' trails (along those floors, or cut into
     * the bed), then the channels' walls and berms, so that a berm covers
     * the ruts behind it.
     */
    void drawGround(Canvas canvas) {
        drawnRuts = 0;
        canvas.dither(1F);
        drawnRelief = 0;
        drawnBack = 0;
        int white = groundShown();
        int far = Rgb.mix(white, SnowRoads.DEEP_SHADOW, 0.7F);
        int cuts = 0;
        for (int pass = 0; pass < 2; pass++) {
            long[] near = pass == 0 ? cutOrder : order;
            int count = 0;
            for (int i = 0; i < RUTS; i++) {
                if (!rutLive[i] || rutWide[i] != (pass == 0)) {
                    continue;
                }
                int age = tick - rutTick[i];
                if (age >= RUT_FILLS) {
                    rutLive[i] = false;
                    ruts--;
                    if (rutWide[i]) {
                        channels--;
                    }
                    continue;
                }
                float dx = rutX[i * 4] - eyeX;
                float dz = rutZ[i * 4] - eyeZ;
                float d = dx * dx + dz * dz;
                float seen = rutWide[i] ? SEEN : WHEEL_SEEN;
                if (d > seen * seen || dx * eye.look[0] + dz * eye.look[2] < -RUT_STEP_MOST * 2F) {
                    continue; // too far, or behind the eye
                }
                float relief = rutWide[i] ? RELIEF : WHEEL_RELIEF;
                if (d < relief * relief) {
                    // near: drawn as a cut once all are known, the farthest first
                    near[count++] = (long) Float.floatToIntBits(d) << 32 | i;
                    continue;
                }
                float left = 1F - age / (float) RUT_FILLS;
                for (int k = 0; k < 4; k++) {
                    cx[k] = rutX[i * 4 + k];
                    cy[k] = rutY[i] - rutTop[i] - 0.3F;
                    cz[k] = rutZ[i * 4 + k];
                }
                canvas.color(canvas.fog(far, cx[0], cy[0], cz[0]));
                canvas.dither((rutWide[i] ? 0.5F : 1F) * RUT_COVER * left);
                eye.world(canvas, cx, cy, cz, 4);
                drawnRuts++;
            }
            java.util.Arrays.sort(near, 0, count);
            if (pass == 0) {
                cuts = count;
            }
            // the channels' floors now, their walls and berms after the wheels' trails; a wheel's trail all at once
            relief(canvas, near, count, white, pass == 0 ? CUT_FLOOR : CUT_FLOOR | CUT_SIDES);
        }
        relief(canvas, cutOrder, cuts, white, CUT_SIDES);
        canvas.dither(1F);
    }

    /** Draws parts {@code parts} of the {@code count} trail pieces in {@code near}, the farthest first. */
    private void relief(Canvas canvas, long[] near, int count, int white, int parts) {
        for (int n = count - 1; n >= 0; n--) {
            int i = (int) near[n];
            boolean chunky = Float.intBitsToFloat((int) (near[n] >>> 32)) < CHUNKY * CHUNKY;
            relief(canvas, i, 1F - (tick - rutTick[i]) / (float) RUT_FILLS, white, chunky, parts);
            if ((parts & CUT_SIDES) != 0) {
                drawnRuts++;
            }
        }
    }

    /** The trail pieces near the eye, by their distance from it, for the frame being drawn: the wheels', the channels'. */
    private final long[] order = new long[RUTS];
    private final long[] cutOrder = new long[RUTS];
    /** Parts of a trail piece drawn as a cut: its floor, its walls and berms. */
    private static final int CUT_FLOOR = 1;
    private static final int CUT_SIDES = 2;

    /** The snow's white as it is shown on this stage (the field's). */
    private int groundShown() {
        return field.white();
    }

    /** How high the bed stands over ground at height {@code y}: its level on the flat ground, nothing in a crater or up on a piece. */
    float lift(float y) {
        return Math.abs(y - GROUND) < 1F ? SnowField.level(SnowBed.deep(depth)) : 0F;
    }

    /** Trail pieces of the last frame drawn as cuts with walls. */
    int drawnRelief;

    /**
     * Parts {@code parts} of trail piece {@code i} near the eye, {@code left}
     * of it not yet filled in by the snowfall (1 to 0), cut into the snow at
     * its edges (the bed's level, or a channel's packed floor for a wheel's
     * rut in it): its floor sunk as deep as it was cut ({@link #CUT_FLOOR}),
     * and ({@link #CUT_SIDES}) a steep wall down to it inside each edge and
     * outside each edge a berm of the snow it pushed aside, each face lit by
     * its slope; a face turned from the eye is left out. A body's channel
     * has tall berms ({@link #BERM_HIGH}) standing in blocks, more of them
     * when it is {@code chunky} (near the eye), its walls in the trench's
     * shade; a rut pressed into a channel's floor has dark walls and no
     * berms; a wheel's rut in the bed has low berms, its crest higher in one
     * place than another. The side farther from the eye is drawn first, so
     * the nearer berm covers what lies behind it.
     */
    private void relief(Canvas canvas, int i, float left, int white, boolean chunky, int parts) {
        int at = i * 4;
        // corners 0 and 3 are one edge, 1 and 2 the other; across the trail from the first to the second
        float ax = rutX[at + 1] - rutX[at];
        float az = rutZ[at + 1] - rutZ[at];
        float bx = rutX[at + 2] - rutX[at + 3];
        float bz = rutZ[at + 2] - rutZ[at + 3];
        float al = (float) Math.sqrt(ax * ax + az * az);
        float bl = (float) Math.sqrt(bx * bx + bz * bz);
        if (al < 1F || bl < 1F) {
            return;
        }
        ax /= al;
        az /= al;
        bx /= bl;
        bz /= bl;
        float rise = rutTop[i];
        float top = rutY[i] - rise - 0.2F;
        float cut = Math.min(rutCut[i] * (0.35F + 0.65F * left), rise);
        float floorY = top + Math.max(cut, 0.6F);
        // steep walls in deep snow (thin snow still shows its edge); a channel's lean out to a lip past its edge
        float wall = Math.min(Math.max(cut * 0.35F, 2.5F), Math.min(al, bl) * 0.3F);
        boolean channel = rutWide[i];
        boolean pressed = rutPressed[i];
        float lip = channel ? cut * LIP_OUT : 0F;
        if ((parts & CUT_FLOOR) != 0) {
            float deep = Math.min(1F, cut / SnowField.level(SnowBed.THIN + SnowBed.DEEPENS)); // of the deepest
            int packed = roads.packed();
            // the floor: a body packs the snow down, a wheel presses a dark rut into that; a wheel presses through
            // to what lies under thin snow
            int floor = channel ? packed
                    : pressed ? Rgb.mix(white, TRENCH, RUT_SHADE)
                            : rise <= PACK ? Rgb.mix(white, SnowRoads.DEEP_SHADOW, 0.6F)
                                    : Rgb.mix(Rgb.mix(rutUnder[i], 0x000000, 0.15F), packed, 0.15F + 0.6F * deep);
            canvas.color(canvas.fog(floor, rutX[at], floorY, rutZ[at]));
            canvas.dither(Math.min(1F, (channel ? 0.85F : 0.92F) * (0.25F + 0.75F * left)));
            cx[0] = rutX[at] + ax * wall;
            cz[0] = rutZ[at] + az * wall;
            cx[1] = rutX[at + 1] - ax * wall;
            cz[1] = rutZ[at + 1] - az * wall;
            cx[2] = rutX[at + 2] - bx * wall;
            cz[2] = rutZ[at + 2] - bz * wall;
            cx[3] = rutX[at + 3] + bx * wall;
            cz[3] = rutZ[at + 3] + bz * wall;
            cy[0] = cy[1] = cy[2] = cy[3] = floorY;
            eye.world(canvas, cx, cy, cz, 4);
        }
        if ((parts & CUT_SIDES) == 0) {
            return;
        }
        canvas.dither(Math.min(1F, 0.3F + 0.7F * left));
        int lit = SnowField.lit(white);
        // a channel's walls and a rut's in its floor in the trench's shade
        boolean deepShade = channel || pressed;
        int shade = deepShade ? TRENCH : Rgb.mix(white, SnowRoads.DEEP_SHADOW, 0.85F);
        int bermShade = channel ? Rgb.mix(white, SnowField.SHADOW, BLOCK_SHADE) : SnowRoads.heapShade(white);
        int inner = Rgb.mix(white, SnowField.SHADOW, INNER_SHADE);
        float berm = channel ? Math.min(cut * BERM_HIGH, BERM_MOST) : Math.min(cut * 0.5F, 2.5F);
        float bermWide = channel ? Math.min(Math.max(cut * BERM_OUT, BERM_LEAST_WIDE), BERM_MOST_WIDE)
                : Math.min(Math.max(cut * 2.2F, 4F), 12F);
        // the side farther from the eye first
        float m0x = (rutX[at] + rutX[at + 3]) / 2F - eyeX;
        float m0z = (rutZ[at] + rutZ[at + 3]) / 2F - eyeZ;
        float m1x = (rutX[at + 1] + rutX[at + 2]) / 2F - eyeX;
        float m1z = (rutZ[at + 1] + rutZ[at + 2]) / 2F - eyeZ;
        int first = m0x * m0x + m0z * m0z >= m1x * m1x + m1z * m1z ? 0 : 1;
        int blocks = 1;
        if (channel && chunky) {
            float length = Math.max(dist(rutX[at], rutZ[at], rutX[at + 3], rutZ[at + 3]),
                    dist(rutX[at + 1], rutZ[at + 1], rutX[at + 2], rutZ[at + 2]));
            blocks = Math.max(1, Math.min(4, Math.round(length / CHUNK)));
        }
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? first : 1 - first;
            float way = side == 0 ? 1F : -1F; // inwards across the trail from this edge
            int p = side == 0 ? at : at + 1;
            int q = side == 0 ? at + 3 : at + 2;
            // the wall: from the lip at the snow's top down to the floor's edge
            face(canvas, rutX[p] - way * ax * lip, top, rutZ[p] - way * az * lip, rutX[p] + way * ax * wall, floorY,
                    rutZ[p] + way * az * wall, rutX[q] + way * bx * wall, floorY, rutZ[q] + way * bz * wall,
                    rutX[q] - way * bx * lip, top, rutZ[q] - way * bz * lip, lit, shade, deepShade ? WALL_OPEN : 1F);
            if (pressed) {
                continue; // the channel's floor was packed down: nothing pushed aside
            }
            if (!channel) {
                // a low berm up from the edge to its crest and down outside it to the snow's top again, each
                // corner's crest as high and as far out as it is at that place
                // (the eye on the trail's side of this edge sees the berm from inside)
                boolean inside = ((eyeX - rutX[p]) * ax + (eyeZ - rutZ[p]) * az) * way > 0F;
                bermChunk(canvas, p, q, way, ax, az, bx, bz, top, berm, bermWide, inside, lit, bermShade);
                continue;
            }
            // a channel's berm in blocks along it, the farther end's first
            float e0x = (rutX[p] - eyeX) * (rutX[p] - eyeX) + (rutZ[p] - eyeZ) * (rutZ[p] - eyeZ);
            float e1x = (rutX[q] - eyeX) * (rutX[q] - eyeX) + (rutZ[q] - eyeZ) * (rutZ[q] - eyeZ);
            for (int k = 0; k < blocks; k++) {
                int b = e0x >= e1x ? k : blocks - 1 - k;
                bermBlock(canvas, p, q, way, split(p, b, blocks), split(p, b + 1, blocks), ax, az, bx, bz, top, berm,
                        bermWide, lip, lit, inner, bermShade);
            }
        }
        drawnRelief++;
    }

    /**
     * A wheel's low berm along the edge from corner {@code p} to {@code q}: a
     * steep face up from the edge, a top that falls a little outwards, and a
     * slope down to the snow's top outside, each corner as high and as far
     * out as it is at that place; the faces farther from the eye first
     * ({@code inside}: the eye is on the trail's side).
     */
    private void bermChunk(Canvas canvas, int p, int q, float way, float ax, float az, float bx, float bz, float top,
            float berm, float bermWide, boolean inside, int lit, int shade) {
        float x0 = rutX[p];
        float z0 = rutZ[p];
        float x1 = rutX[q];
        float z1 = rutZ[q];
        // out from the trail, across it, at each end
        float o0x = -way * ax;
        float o0z = -way * az;
        float o1x = -way * bx;
        float o1z = -way * bz;
        int r0x = Math.round(x0);
        int r0z = Math.round(z0);
        int r1x = Math.round(x1);
        int r1z = Math.round(z1);
        float h0 = berm * (0.6F + 0.8F * Fall.hash(r0x, r0z, 51));
        float h1 = berm * (0.6F + 0.8F * Fall.hash(r1x, r1z, 51));
        // the top's inner and outer edges: how far out, and the outer one's height
        float i0 = bermWide * (0.05F + 0.07F * Fall.hash(r0x, r0z, 53));
        float i1 = bermWide * (0.05F + 0.07F * Fall.hash(r1x, r1z, 53));
        float c0 = bermWide * (0.4F + 0.22F * Fall.hash(r0x, r0z, 52));
        float c1 = bermWide * (0.4F + 0.22F * Fall.hash(r1x, r1z, 52));
        float d0 = h0 * (0.7F + 0.25F * Fall.hash(r0x, r0z, 54));
        float d1 = h1 * (0.7F + 0.25F * Fall.hash(r1x, r1z, 54));
        bermCorner(0, x0, top, z0);
        bermCorner(1, x0 + o0x * i0, top - h0, z0 + o0z * i0);
        bermCorner(2, x0 + o0x * c0, top - d0, z0 + o0z * c0);
        bermCorner(3, x0 + o0x * bermWide, top, z0 + o0z * bermWide);
        bermCorner(4, x1, top, z1);
        bermCorner(5, x1 + o1x * i1, top - h1, z1 + o1z * i1);
        bermCorner(6, x1 + o1x * c1, top - d1, z1 + o1z * c1);
        bermCorner(7, x1 + o1x * bermWide, top, z1 + o1z * bermWide);
        for (int m = 0; m < 3; m++) {
            int k = inside ? 2 - m : m; // seen from inside, the outer slope is the farther
            heapFace(canvas, k, k + 4, k + 5, lit, shade);
            heapFace(canvas, k, k + 5, k + 1, lit, shade);
        }
    }

    /** Where the edge from corner {@code p} is split before block {@code k} of {@code blocks}: unevenly, the same every frame. */
    private float split(int p, int k, int blocks) {
        if (k <= 0 || k >= blocks) {
            return k <= 0 ? 0F : 1F;
        }
        return (k + SPLIT_UNEVEN * (Fall.hash(Math.round(rutX[p]) + k * 7919, Math.round(rutZ[p]), 59) - 0.5F)) / blocks;
    }

    /**
     * One block of a channel's berm along the edge from corner {@code p} to
     * {@code q}, from share {@code t0} to {@code t1} of it, as in the
     * picture: standing on the snow's top from {@code lip} past the edge,
     * as high, as steep and as wide as its own place says (the same every
     * frame), a steep face up from the trench in its blue {@code inner}, a
     * flat top falling a little outwards, white as heaped snow's, a short
     * steep side down to the snow's top outside, and at each end a face, the
     * step to the next block. A block is convex, so of its faces only those
     * turned to the eye are drawn and none covers another.
     */
    private void bermBlock(Canvas canvas, int p, int q, float way, float t0, float t1, float ax, float az, float bx,
            float bz, float top, float berm, float bermWide, float lip, int lit, int inner, int shade) {
        // a crack between it and the next block
        float crack = (t1 - t0) * CRACK;
        t0 += crack;
        t1 -= crack;
        float ex0 = rutX[p] + (rutX[q] - rutX[p]) * t0;
        float ez0 = rutZ[p] + (rutZ[q] - rutZ[p]) * t0;
        float ex1 = rutX[p] + (rutX[q] - rutX[p]) * t1;
        float ez1 = rutZ[p] + (rutZ[q] - rutZ[p]) * t1;
        // the block's own numbers, from where its middle lies
        int mx = Math.round((ex0 + ex1) / 2F);
        int mz = Math.round((ez0 + ez1) / 2F);
        float high = berm * (BLOCK_LEAST + (1F - BLOCK_LEAST) * Fall.hash(mx, mz, 51));
        for (int e = 0; e < 2; e++) {
            float t = e == 0 ? t0 : t1;
            float ex = e == 0 ? ex0 : ex1;
            float ez = e == 0 ? ez0 : ez1;
            // out from the trail, across it, as it turns from one end to the other
            float ox = -way * (ax + (bx - ax) * t);
            float oz = -way * (az + (bz - az) * t);
            // its top falls towards the trail's newer end, so the step up to the next block faces back along it;
            // each end as steep and as wide as its own (a block lies askew)
            float h = e == 0 ? high : high * SAW * (0.8F + 0.4F * Fall.hash(mx, mz, 55));
            float in = h * BERM_LEAN * (0.6F + 0.8F * Fall.hash(mx, mz, e == 0 ? 53 : 56));
            float out = in + bermWide * (TOP_LEAST + TOP_MORE * Fall.hash(mx, mz, e == 0 ? 52 : 57));
            float low = h * (0.75F + 0.2F * Fall.hash(mx, mz, e == 0 ? 54 : 58));
            float foot = out + low * 0.4F;
            int b = e * 4;
            bermCorner(b, ex + ox * lip, top, ez + oz * lip);
            bermCorner(b + 1, ex + ox * (lip + in), top - h, ez + oz * (lip + in));
            bermCorner(b + 2, ex + ox * (lip + out), top - low, ez + oz * (lip + out));
            bermCorner(b + 3, ex + ox * (lip + foot), top, ez + oz * (lip + foot));
        }
        // its middle, for which way each face turns
        float mx4 = 0F;
        float my4 = 0F;
        float mz4 = 0F;
        for (int k = 0; k < 8; k++) {
            mx4 += bx4[k] / 8F;
            my4 += by4[k] / 8F;
            mz4 += bz4[k] / 8F;
        }
        blockFace(canvas, 0, 4, 5, 1, mx4, my4, mz4, lit, inner, INNER_OPEN); // up from the trench
        blockFace(canvas, 1, 5, 6, 2, mx4, my4, mz4, lit, shade, 1F); // the top
        blockFace(canvas, 2, 6, 7, 3, mx4, my4, mz4, lit, shade, 1F); // down to the snow outside
        blockFace(canvas, 0, 1, 2, 3, mx4, my4, mz4, lit, shade, 1F); // the steps to the next blocks
        blockFace(canvas, 4, 7, 6, 5, mx4, my4, mz4, lit, shade, 1F);
    }

    /* a berm's corners: across at its first end (0 to 3), then at its second (4 to 7) */
    private final float[] bx4 = new float[8];
    private final float[] by4 = new float[8];
    private final float[] bz4 = new float[8];

    private void bermCorner(int k, float x, float y, float z) {
        bx4[k] = x;
        by4[k] = y;
        bz4[k] = z;
    }


    /**
     * A face of a berm block through its corners {@code a, b, c, d}, turned
     * away from the block's middle {@code (mx, my, mz)}: lit by its slope as
     * heaped snow ({@link SnowField#heaped}), only {@code open} of that where
     * little light reaches; none if it is turned from the eye.
     */
    private void blockFace(Canvas canvas, int a, int b, int c, int d, float mx, float my, float mz, int lit,
            int shade, float open) {
        float ux = bx4[c] - bx4[a];
        float uy = by4[c] - by4[a];
        float uz = bz4[c] - bz4[a];
        float vx = bx4[d] - bx4[b];
        float vy = by4[d] - by4[b];
        float vz = bz4[d] - bz4[b];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6F) {
            return;
        }
        float px = (bx4[a] + bx4[b] + bx4[c] + bx4[d]) / 4F;
        float py = (by4[a] + by4[b] + by4[c] + by4[d]) / 4F;
        float pz = (bz4[a] + bz4[b] + bz4[c] + bz4[d]) / 4F;
        if ((px - mx) * nx + (py - my) * ny + (pz - mz) * nz < 0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if ((eyeX - px) * nx + (eyeY - py) * ny + (eyeZ - pz) * nz <= 0F) {
            drawnBack++;
            return;
        }
        float facing = SnowField.heaped(SnowField.facingOut(nx / len, -ny / len, nz / len), -ny / len) * open;
        canvas.color(canvas.fog(Rgb.mix(shade, lit, facing), px, py, pz));
        cx[0] = bx4[a];
        cy[0] = by4[a];
        cz[0] = bz4[a];
        cx[1] = bx4[b];
        cy[1] = by4[b];
        cz[1] = bz4[b];
        cx[2] = bx4[c];
        cy[2] = by4[c];
        cz[2] = bz4[c];
        cx[3] = bx4[d];
        cy[3] = by4[d];
        cz[3] = bz4[d];
        eye.world(canvas, cx, cy, cz, 4);
    }

    /** A face of a wheel's berm through its corners {@code a, b, c}, lit as heaped snow; none if turned from the eye. */
    private void heapFace(Canvas canvas, int a, int b, int c, int lit, int shade) {
        face(canvas, bx4[a], by4[a], bz4[a], bx4[b], by4[b], bz4[b], bx4[c], by4[c], bz4[c], lit, shade);
    }

    private static float dist(float x0, float z0, float x1, float z1) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * A face of a trail through four corners, lit by its slope as the bed's
     * facets are and only {@code open} of that where little light reaches;
     * none if it is turned from the eye.
     */
    private void face(Canvas canvas, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2,
            float z2, float x3, float y3, float z3, int lit, int shade, float open) {
        // its normal, either way, and whether the eye is on the side of it that faces up
        float ux = x1 - x0;
        float uy = y1 - y0;
        float uz = z1 - z0;
        float vx = x3 - x0;
        float vy = y3 - y0;
        float vz = z3 - z0;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        if (ny > 0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if ((eyeX - x0) * nx + (eyeY - y0) * ny + (eyeZ - z0) * nz <= 0F) {
            drawnBack++;
            return;
        }
        float facing = SnowField.facing(1F, x0, -y0, z0, x1, -y1, z1, x3, -y3, z3) * open;
        canvas.color(canvas.fog(Rgb.mix(shade, lit, facing), x0, y0, z0));
        cx[0] = x0;
        cy[0] = y0;
        cz[0] = z0;
        cx[1] = x1;
        cy[1] = y1;
        cz[1] = z1;
        cx[2] = x2;
        cy[2] = y2;
        cz[2] = z2;
        cx[3] = x3;
        cy[3] = y3;
        cz[3] = z3;
        eye.world(canvas, cx, cy, cz, 4);
    }

    /** A face of a berm through three corners, lit by its slope as heaped snow ({@link SnowField#heaped}); none if it is turned from the eye. */
    private void face(Canvas canvas, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2,
            float z2, int lit, int shade) {
        float ux = x1 - x0;
        float uy = y1 - y0;
        float uz = z1 - z0;
        float vx = x2 - x0;
        float vy = y2 - y0;
        float vz = z2 - z0;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        if (ny > 0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if ((eyeX - x0) * nx + (eyeY - y0) * ny + (eyeZ - z0) * nz <= 0F) {
            drawnBack++;
            return;
        }
        float up = -ny / (float) Math.sqrt(nx * nx + ny * ny + nz * nz + 1e-12F);
        float facing = SnowField.heaped(SnowField.facing(1F, x0, -y0, z0, x1, -y1, z1, x2, -y2, z2), up);
        canvas.color(canvas.fog(Rgb.mix(shade, lit, facing), x0, y0, z0));
        cx[0] = x0;
        cy[0] = y0;
        cz[0] = z0;
        cx[1] = x1;
        cy[1] = y1;
        cz[1] = z1;
        cx[2] = x2;
        cy[2] = y2;
        cz[2] = z2;
        eye.world(canvas, cx, cy, cz, 3);
    }

    /** Faces of the trails left out in the last frame as turned from the eye. */
    int drawnBack;

    /** Draws heap {@code i}. */
    void drawHeap(Canvas canvas, int i) {
        if (i < 0 || i >= HEAPS || !heapLive[i]) {
            return;
        }
        // seen from (ex, ey, ez) in the heap's own numbers: x and z as the world's, up positive; on the bed's top
        float foot = heapY[i] - lift(heapY[i]);
        mound(canvas, -1, heapX[i], foot, heapZ[i], heapR[i], heapR[i], heapH[i], eyeX - heapX[i], foot - eyeY,
                eyeZ - heapZ[i], i, 0F, 0F, 0F);
        drawnHeaps++;
    }

    /** Items a car: the snow in its wheel arches, in its open back, and what it pushes lying on its side. */
    static final int CAR_PARTS = 4;

    /** Draws item {@code item} of the snow on a car ({@link #CAR_PARTS} a car). */
    void drawCar(Canvas canvas, int item) {
        int c = item / CAR_PARTS;
        int part = item % CAR_PARTS;
        if (c < 0 || c >= cars) {
            return;
        }
        int at = c * 12;
        // the eye in the car's own numbers
        float dx = eyeX - pose[at];
        float dy = eyeY - pose[at + 1];
        float dz = eyeZ - pose[at + 2];
        float ex = dx * pose[at + 3] + dy * pose[at + 4] + dz * pose[at + 5];
        float ey = dx * pose[at + 6] + dy * pose[at + 7] + dz * pose[at + 8];
        float ez = dx * pose[at + 9] + dy * pose[at + 10] + dz * pose[at + 11];
        if (part == 2 && pushed[c] > 0.05F) {
            // the heap it pushes: in the world, ahead of it the way it slides, moving with it
            float vx = carV[c * 3];
            float vz = carV[c * 3 + 2];
            float v = (float) Math.sqrt(vx * vx + vz * vz);
            if (v > 0.5F) {
                float lead = halfWide[c] * 0.9F;
                float hx = pose[at] + vx / v * lead;
                float hz = pose[at + 2] + vz / v * lead;
                float r = 24F + 34F * pushed[c];
                float foot = GROUND - lift(GROUND);
                mound(canvas, -1, hx, foot, hz, r, r, 8F + 14F * pushed[c], eyeX - hx, foot - eyeY, eyeZ - hz,
                        200 + c, vx, 0F, vz);
            }
        }
        if (part == 1 && trunk[c] > 0.05F) {
            // it fills from the floor up to the top of the walls around it, and heaps up over them
            float fill = trunk[c];
            float foot = trunkY[c] - trunkWall[c] * Math.min(1F, fill * 1.5F);
            float high = 0.55F * Math.min(trunkWide[c], trunkLong[c]) * (0.3F + 0.7F * fill);
            mound(canvas, c, trunkX[c], foot, trunkZ[c], trunkWide[c] * (0.6F + 0.3F * fill),
                    trunkLong[c] * (0.6F + 0.3F * fill), high, ex - trunkX[c], foot - ey, ez - trunkZ[c],
                    300 + c, 0F, 0F, 0F);
        }
        if (part == 0 && arch[c] > 0.08F && shapes != null && c < shapes.length && shapes[c] != null) {
            arches(canvas, c, shapes[c], ex);
        }
    }

    /** The cars' models, for where their wheels are. */
    private CarShape[] shapes;
    private int humans = 1;

    /**
     * Snow packed over each wheel on the side of car {@code c} that faces
     * the eye: a thin crescent above the tyre, in the plane of the wheel's
     * outer face.
     */
    private void arches(Canvas canvas, int c, CarShape s, float ex) {
        float full = arch[c];
        int at = c * 12;
        canvas.color(canvas.fog(LIT, pose[at], pose[at + 1], pose[at + 2]));
        canvas.dither(1F);
        for (int w = 0; w < RaceView.WHEELS; w++) {
            float r = s.wheelRadius[w];
            if (r <= 0F) {
                continue;
            }
            float out = s.hubX[w] < 0F ? -1F : 1F;
            if (out * ex < Math.abs(s.hubX[w])) {
                continue; // the far side's are behind the car
            }
            float x = s.hubX[w] + out * (s.wheelHalfWidth[w] + 0.6F);
            float inner = r * 1.03F;
            float outer = r * (1.08F + 0.2F * full);
            // from 50 degrees ahead of the top to 50 behind it, thickest at the top
            for (int k = 0; k < 4; k++) {
                double a = Math.toRadians(-50D + k * 100D / 3D);
                float thick = k == 0 || k == 3 ? 0.35F : 1F;
                cx[k] = x;
                cy[k] = s.hubY[w] - (float) Math.cos(a) * (inner + (outer - inner) * thick);
                cz[k] = s.hubZ[w] + (float) Math.sin(a) * (inner + (outer - inner) * thick);
                cx[7 - k] = x;
                cy[7 - k] = s.hubY[w] - (float) Math.cos(a) * inner;
                cz[7 - k] = s.hubZ[w] + (float) Math.sin(a) * inner;
            }
            canvas.onCar(c, cx, cy, cz, 8);
        }
    }

    /**
     * A mound of snow: a six-sided base {@code rx} by {@code rz}, a ring
     * at 55% of that at 70% of its height {@code h}, and a peak; only the
     * sides turned to the eye are drawn, so nothing of it covers another
     * part (it bulges nowhere inwards). Its middle is at {@code (x, y, z)}:
     * in the world, or with {@code car} not -1 on that car, in its numbers
     * (up is towards lesser y in both). The eye is at {@code (ex, up, ez)}
     * from its middle, {@code up} above its foot. In the world it moves
     * {@code (vx, vy, vz)} a tick.
     */
    void mound(Canvas canvas, int car, float x, float y, float z, float rx, float rz, float h, float ex,
            float up, float ez, int seed, float vx, float vy, float vz) {
        float fogX = car < 0 ? x : pose[car * 12];
        float fogY = car < 0 ? y : pose[car * 12 + 1];
        float fogZ = car < 0 ? z : pose[car * 12 + 2];
        float turn = Fall.hash(seed, 3, 7) * 1.05F;
        for (int k = 0; k < SIDES; k++) {
            double a0 = turn + 2D * Math.PI * k / SIDES;
            double a1 = turn + 2D * Math.PI * (k + 1) / SIDES;
            double am = (a0 + a1) / 2D;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos(am);
            float nz = (float) Math.sin(am);
            // lit from one side of the world, the way the sector faces
            float lit = 0.5F + 0.5F * (nx * 0.6F - nz * 0.8F);
            // the lower side: a steep band; outward normal (nx * 0.7 h, 0.45 r, nz * 0.7 h) or so
            float r = (rx + rz) / 2F;
            float mx = nx * rx * 0.78F;
            float mz = nz * rz * 0.78F;
            if ((ex - mx) * nx * 0.7F * h + (up - 0.35F * h) * 0.45F * r + (ez - mz) * nz * 0.7F * h > 0F) {
                corner(0, x + c0 * rx, y, z + s0 * rz);
                corner(1, x + c1 * rx, y, z + s1 * rz);
                corner(2, x + c1 * rx * 0.55F, y - h * 0.7F, z + s1 * rz * 0.55F);
                corner(3, x + c0 * rx * 0.55F, y - h * 0.7F, z + s0 * rz * 0.55F);
                canvas.color(canvas.fog(Rgb.mix(SHADE, LIT, 0.15F + 0.6F * lit), fogX, fogY, fogZ));
                emit(canvas, car, 4, vx, vy, vz);
            }
            // the top: a shallow triangle to the peak; outward normal (nx * 0.3 h, 0.55 r, nz * 0.3 h) or so
            mx = nx * rx * 0.3F;
            mz = nz * rz * 0.3F;
            if ((ex - mx) * nx * 0.3F * h + (up - 0.85F * h) * 0.55F * r + (ez - mz) * nz * 0.3F * h > 0F) {
                corner(0, x + c0 * rx * 0.55F, y - h * 0.7F, z + s0 * rz * 0.55F);
                corner(1, x + c1 * rx * 0.55F, y - h * 0.7F, z + s1 * rz * 0.55F);
                corner(2, x, y - h, z);
                canvas.color(canvas.fog(Rgb.mix(SHADE, LIT, 0.55F + 0.45F * lit), fogX, fogY, fogZ));
                emit(canvas, car, 3, vx, vy, vz);
            }
        }
    }

    private void corner(int k, float x, float y, float z) {
        cx[k] = x;
        cy[k] = y;
        cz[k] = z;
    }

    private void emit(Canvas canvas, int car, int n, float vx, float vy, float vz) {
        if (car >= 0) {
            canvas.onCar(car, cx, cy, cz, n);
        } else if (vx != 0F || vy != 0F || vz != 0F) {
            canvas.moving(cx, cy, cz, vx, vy, vz, n);
            drawnPushed++;
        } else {
            canvas.world(cx, cy, cz, n);
            drawnSides++;
        }
    }

    void drawPuff(Canvas canvas, int item) {
        puffs.draw(canvas, item);
    }

    /* -------------------------------------------------------- for checks */

    /** Heap {@code n} of those lying (in no order): its place, width and height into {@code out[0..4]}; false past the last. */
    boolean heapAt(int n, float[] out) {
        for (int i = 0; i < HEAPS; i++) {
            if (heapLive[i] && n-- == 0) {
                out[0] = heapX[i];
                out[1] = heapY[i];
                out[2] = heapZ[i];
                out[3] = heapR[i];
                out[4] = heapH[i];
                return true;
            }
        }
        return false;
    }

    /** For the checks: the heaps lying between {@code from} and {@code to} away from {@code (x, z)}. */
    int heapsBetween(float x, float z, float from, float to) {
        int n = 0;
        for (int i = 0; i < HEAPS; i++) {
            float dx = heapX[i] - x;
            float dz = heapZ[i] - z;
            float d = dx * dx + dz * dz;
            if (heapLive[i] && d >= from * from && d < to * to) {
                n++;
            }
        }
        return n;
    }

}
