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
    /**
     * After the ring, room for each car's newest piece of channel, from its
     * last piece to where the car is now, so a channel runs right up to the
     * car that cuts it; then each of those cars' wheels' newest piece of
     * trail, so a wheel's trail runs right up to the wheel. Between ticks
     * their far ends move on with the car ({@link Ahead#stretch}).
     */
    static final int BODY_HEADS = 16;
    static final int HEADS = BODY_HEADS * (1 + RaceView.WHEELS);
    /** A car whose middle lies within this share of a channel's half-width from its middle runs on in that channel. */
    static final float IN_CHANNEL = 0.5F;
    /** A car's own channel cut in the last this many ticks is not one it runs on in. */
    static final int OWN_RECENT = 40;
    /** A piece of channel with a corner within this far of a car is drawn among that car's polygons. */
    static final float BY_CAR = 450F;
    /** How far from the eye a car's polygons all are nearer than (a by-car side put this far and more is drawn before them). */
    private static final float BEHIND_CAR = 0x80000;
    /** Room in a frame for this many sides of channel drawn among the cars' polygons. */
    static final int BY_CARS = 384;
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
     * units over the ground, which leaves room under its floor for grooves
     * as deep as the picture's tyre ruts.
     */
    static final float CHANNEL_WIDE = 0.94F;
    static final float PACK = 8.5F;
    /**
     * A channel's berm stands this many times as high above the bed as the
     * channel is cut into it, at most {@link #BERM_MOST} units, and its white
     * tops reach out this many times as far, between {@link #BERM_LEAST_WIDE}
     * and {@link #BERM_MOST_WIDE}: the snow pushed aside, piled up beside
     * it. As in the picture, where the chunks along the cut's edge stand a
     * little above the bed, their tops about as high as a car's tail lights,
     * each top about half as wide as the car (set beside the car at the
     * picture's size, 2026-12-06: from the trench floor to the tallest
     * block's top about a third of the car's width).
     */
    static final float BERM_HIGH = 1.6F;
    static final float BERM_MOST = 22F;
    static final float BERM_OUT = 3.6F;
    static final float BERM_LEAST_WIDE = 18F;
    static final float BERM_MOST_WIDE = 44F;
    /**
     * A channel's walls are its berms' blocks' inner faces, each standing
     * from the floor, this far in from the channel's edge, up to the block's
     * top, leaning out this share of its height, as in the picture: the
     * trench's blue walls broken into the chunks of the cut (leaning, so the
     * game's chase camera, higher than the picture's, sees them).
     */
    static final float WALL_FOOT = 2F;
    static final float WALL_LEAN = 0.42F;
    /**
     * A channel's berm stands in blocks that meet, as in the picture: each
     * its inner face up from the trench floor, a flat white top between
     * these shares of the berm's reach wide, falling a little outwards, and
     * a short side down to the bed outside, leaning this share of its height.
     * How far the top reaches out is each joint's own (where one block ends
     * and the next starts), and the lean changes smoothly along the berm,
     * over about {@link #BERM_CELL} units of ground; so two blocks meet at the
     * same places on the floor and on the bed, with no gap, and the berm's
     * outline stays uneven.
     */
    static final float TOP_LEAST = 0.7F;
    static final float TOP_MORE = 0.3F;
    static final float OUTER_LEAN = 0.45F;
    static final float BERM_CELL = 90F;
    /**
     * A block stands between this share of the berm's height and all of it
     * at its back (the end the trail came from), each its own height, lean
     * and reach, and its top falls from there to this share of that at its
     * front over {@link #CHUNK} (less for a shorter block): a row of chunky
     * blocks of snow that meet with no gap, as in the picture, where below
     * each white top a step, facing back along the trench to the chase
     * camera, falls to the top of the block behind, in the trench's blue
     * this share of the way to white.
     */
    static final float BLOCK_LEAST = 0.55F;
    static final float FRONT_LOW = 0.45F;
    static final float STEP_LIT = 0.5F;
    /**
     * A block's top is rounded off towards the trench: a bevel from this
     * share of the block's height over the bed, across this share of its
     * top's reach, between its inner face and its top, as the chunks in the
     * picture are (white on top, lit by its slope on the bevel, the trench's
     * blue below).
     */
    static final float BEVEL_FROM = 0.8F;
    static final float BEVEL_WIDE = 0.3F;
    /**
     * How open to the sky a channel's walls are (1 in the open): down in the
     * trench little light reaches them, so they are its deep blue, as in the
     * picture.
     */
    static final float WALL_OPEN = 0.1F;
    /**
     * A channel's colours, from the picture (before the stage's light): its
     * walls its deep blue {@link #TRENCH} (a little deeper than the
     * picture's, which the falling snow's haze brings back to it), its
     * blocks' steps between that and white; its blocks' sides this far to
     * the bed's shadow, their tops white; its packed floor this far to the
     * bed's shadow (the picture's level snow), the shaded faces of its
     * grooves the picture's {@link #GROOVE}.
     */
    static final int TRENCH = 0x7d9fc8;
    static final int GROOVE = 0x87a7ca;
    static final float BLOCK_SHADE = 0.55F;
    static final float FLOOR_SHADE = 0.36F;
    /**
     * A tyre's groove in a channel's floor is a V this deep, units (no deeper
     * than to the ground), and at least this share of the channel wide each
     * side of its middle, as in the picture.
     */
    static final float GROOVE_DEEP = 9F;
    static final float GROOVE_WIDE = 0.11F;
    /**
     * In a channel the tyres press their ruts into its packed floor this
     * share of the way out from its middle to where they run, as in the
     * picture: a strip of floor between each rut and the wall.
     */
    static final float RUT_IN = 0.45F;
    /** At least this much of a channel's floor lies between a rut in it and the channel's edge (its wall leans in up to about 4.5). */
    static final float RUT_STRIP = 6F;
    /**
     * Nearer than this a channel's berms are drawn in blocks about
     * {@link #CHUNK} long (as long as a car is wide, as in the picture),
     * each between these shares of that long, and its own height.
     */
    static final float CHUNKY = 1300F;
    static final float CHUNK = 64F;
    static final float CHUNK_LEAST = 0.6F;
    static final float CHUNK_MOST = 1.4F;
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
    private final float[] rutX = new float[(RUTS + HEADS) * 4];
    private final float[] rutZ = new float[(RUTS + HEADS) * 4];
    private final float[] rutY = new float[RUTS + HEADS];
    private final int[] rutTick = new int[RUTS + HEADS];
    private final boolean[] rutLive = new boolean[RUTS + HEADS];
    /** How deep each piece is cut into the bed, units, and whether a body cut it (a channel) or a wheel. */
    private final float[] rutCut = new float[RUTS + HEADS];
    /** How high the snow stands at each piece's edges over its floor's ground: the bed's level, or a channel's packed floor. */
    private final float[] rutTop = new float[RUTS + HEADS];
    /** What lies under the bed there (the road's colour, the earth's): a wheel's trail through thin snow shows it. */
    private final int[] rutUnder = new int[RUTS + HEADS];
    private int underNow = UNDER;
    /** The bed's own colour as it lies on the ground now (the stage's ground under snow). */
    int groundRgb = LIT;
    private final boolean[] rutWide = new boolean[RUTS + HEADS];
    /** Whether a wheel's piece is pressed into a channel's packed floor, and whether the wheels now are. */
    private final boolean[] rutPressed = new boolean[RUTS + HEADS];
    /** A channel piece's berms a car has driven through (1 the side of corners 0 and 3, 2 the other): flattened. */
    private final byte[] rutFlat = new byte[RUTS + HEADS];
    private boolean pressedNow;
    /**
     * A channel's tyre grooves: how far each lies out from its middle and how
     * wide it is, as shares of the channel's width (the car's rear wheels'
     * as it cut the piece).
     */
    private final float[] rutGroove = new float[RUTS + HEADS];
    private final float[] rutGrooveHalf = new float[RUTS + HEADS];
    private float grooveNow;
    private float grooveHalfNow;
    /** The trail that cut each piece (a wheel's, or a body's: see {@link #rut}). */
    private final int[] rutCar = new int[RUTS + HEADS];
    /** The car each piece of channel is drawn by this frame, or -1: its walls and berms among that car's polygons. */
    private final int[] byCar = new int[RUTS + HEADS];
    private final float[] byCarFar = new float[RUTS + HEADS];
    /* the sides of channel queued among the cars' polygons this frame: which piece, which side, and whether drawn over the car */
    final int[] byPiece = new int[BY_CARS];
    final int[] bySide = new int[BY_CARS];
    final boolean[] byOver = new boolean[BY_CARS];
    int bySides;
    /* the live channel pieces near the eye this frame */
    private final int[] nearChannels = new int[RUTS + HEADS];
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
    /** How far over the ground each car's shadow lies after the last tick: on the snow it stands on ({@link #shadowAbove}). */
    private float[] shadowOn = new float[0];
    /* each car's place and axes after the last tick, and its velocity */
    private float[] pose = new float[0];
    private float[] carV = new float[0];
    private float[] halfWide = new float[0];
    /** How far each car's body reaches ahead of its middle and behind it (its tail, below 0). */
    private float[] nose = new float[0];
    private float[] tail = new float[0];
    private float[] tyre = new float[0];

    private int seenBlasts;

    final Particles puffs = new Particles(1400);

    {
        puffs.nearCars = true; // thrown up from under the wheels, against the cars: drawn among their polygons
    }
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
    /* the wind's push on the powder this tick, as it blows now */
    private final float[] powderPush = new float[2];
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
            shadowOn = new float[cars];
            thumpedAt = new int[cars];
            pose = new float[cars * 12];
            carV = new float[cars * 3];
            halfWide = new float[cars];
            nose = new float[cars];
            tail = new float[cars];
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
            shadowOn[c] = 0F;
            thumpedAt[c] = tick - THUMP_EVERY;
            CarShape s = r.shape[c];
            halfWide[c] = s != null && s.maxX > s.minX ? (s.maxX - s.minX) / 2F : 40F;
            boolean sized = s != null && s.maxZ > s.minZ;
            nose[c] = sized ? Math.max(0F, s.maxZ) : 80F;
            tail[c] = sized ? Math.min(0F, s.minZ) : -80F;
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
        field.start(r, roads, windX, windZ);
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
        roads.tick(r, SnowBed.deep(deep), field.white());
        place(r);
        // the powder drifts off with the wind, farther in a gust
        float blow = 2F + 8F * gusts.at(tick);
        gusts.way(tick, windX * blow, windZ * blow, powderPush);
        puffs.tick(powderPush[0], powderPush[1]);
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
        // its shadow on the snow it stands on (the game lays it on the stage's ground, under the bed, even in a
        // crater; on a raised piece it stays on the piece)
        shadowOn[c] = ploughs ? PACK + SHADOW_OVER : bedUnder(r, c, trails) + SHADOW_OVER;
        double yaw = Math.toRadians(r.xz[c]);
        float acrossX = (float) Math.cos(yaw);
        float acrossZ = (float) Math.sin(yaw);
        float rearOut = 0F;
        for (int w = 2; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            rearOut += Math.abs((r.wheelX[at] - r.x[c]) * acrossX + (r.wheelZ[at] - r.z[c]) * acrossZ) / 2F;
        }
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            if (!r.contact[at] || r.wasted[c]) {
                rutOpen[at] = false;
                wheelHead(at, 0F, 0F, 0F, 0F, 0F);
                continue;
            }
            touching++;
            float x = r.wheelX[at];
            float y = r.wheelY[at];
            float z = r.wheelZ[at];
            underNow = r.groundRgb[at] != 0 ? r.groundRgb[at] : UNDER;
            if (r.onRamp[at] || !trails || w < 2 && c >= humans) {
                rutOpen[at] = false;
                wheelHead(at, 0F, 0F, 0F, 0F, 0F);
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
                wheelHead(at, x - acrossX * in, y, z - acrossZ * in, tyre[c] / 2F, top);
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
            // its floor grooved where the rear tyres run, a strip in from its walls (as in the picture)
            float channelWide = halfWide[c] * 2F * CHANNEL_WIDE;
            float most = Math.max(0F, halfWide[c] * CHANNEL_WIDE - tyre[c] / 2F - RUT_STRIP);
            grooveNow = Math.min(rearOut * RUT_IN, most) / channelWide;
            grooveHalfNow = Math.min(0.22F, Math.max(tyre[c] / 2F, channelWide * GROOVE_WIDE) / channelWide);
            if (inChannel(body, r.x[c], r.z[c])) {
                // in a channel cut before (one ahead of it, or its own going back): it runs on in that one
                rutOpen[body] = false;
            } else {
                rut(body, r.x[c], under, r.z[c], halfWide[c] * 2F * CHANNEL_WIDE,
                        Math.max(RUT_STEP_LEAST * 2F, Math.min(RUT_STEP_MOST, speed * 2F)), cut, rise, true);
            }
            // the newest piece runs on to the car's nose (its tail, backing up), so it stands in the trench
            boolean forward = r.vx[c] * -acrossZ + r.vz[c] * acrossX >= 0F;
            float reach = forward ? nose[c] : tail[c];
            head(c, body, r.x[c] - acrossZ * reach, under, r.z[c] + acrossX * reach, halfWide[c] * CHANNEL_WIDE,
                    cut, rise);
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
            head(c, body, 0F, 0F, 0F, 0F, 0F, 0F);
        }
        if (down >= 2 && trails && Math.abs(under - GROUND) < 1F) {
            roads.through(r, c, halfWide[c], dice); // a bank it drives into breaks
        }
        if (down >= 1 && trails) {
            throughBerms(r, c);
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

    /**
     * A car's shadow lies this far over the snow it falls on: over its
     * channel's packed floor, or over the highest the bed stands under the
     * car, so the bed does not cover it.
     */
    static final float SHADOW_OVER = 1F;
    /**
     * A flat mark laid on the snow lies this far over it: the road's ruts,
     * a trail and a car's imprint drawn flat far off.
     */
    static final float MARK_OVER = 0.3F;

    /** How far over the ground car {@code c}'s shadow lies, on the snow it stood on after the last tick (0: on the ground). */
    float shadowAbove(int c) {
        return on && c >= 0 && c < shadowOn.length ? shadowOn[c] : 0F;
    }

    /**
     * The highest the snow's top stands under car {@code c}: the bed's at
     * its middle, and under its wheels too if it is near a player (the bed's
     * facets lean between their corners); on a road at least the road's
     * ruts, which lie over the bed's level.
     */
    private float bedUnder(RaceView r, int c, boolean near) {
        float most = field.height(r.x[c], r.z[c]);
        for (int w = 0; near && w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            most = Math.max(most, field.height(r.wheelX[at], r.wheelZ[at]));
        }
        return field.road(r.x[c], r.z[c]) ? Math.max(most, SnowField.level(SnowBed.deep(depth)) + MARK_OVER) : most;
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
        int i = rutNext;
        rutNext = (rutNext + 1) % RUTS;
        if (!rutLive[i]) {
            ruts++;
        } else if (rutWide[i]) {
            channels--;
        }
        if (body) {
            channels++;
        }
        piece(i, at, x, y, z, wide / 2F, cut, top, body);
        edgeLX[at] = rutX[i * 4 + 3];
        edgeLZ[at] = rutZ[i * 4 + 3];
        edgeRX[at] = rutX[i * 4 + 2];
        edgeRZ[at] = rutZ[i * 4 + 2];
        lastX[at] = x;
        lastZ[at] = z;
    }

    /**
     * Writes trail piece {@code i} of trail {@code at}: from where the trail
     * last got to (its edges, if it has a piece before) on to
     * {@code (x, y, z)}, {@code half} to either side.
     */
    private void piece(int i, int at, float x, float y, float z, float half, float cut, float top, boolean body) {
        float dx = x - lastX[at];
        float dz = z - lastZ[at];
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        float ox = -dz / len * half;
        float oz = dx / len * half;
        rutLive[i] = true;
        rutFlat[i] = 0;
        rutCut[i] = cut;
        rutTop[i] = top;
        rutWide[i] = body;
        rutUnder[i] = underNow;
        rutPressed[i] = !body && pressedNow;
        rutGroove[i] = body ? grooveNow : 0F;
        rutGrooveHalf[i] = body ? grooveHalfNow : 0F;
        rutCar[i] = at;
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
    }

    /**
     * Car {@code c}'s newest piece of channel (body trail {@code at}): from
     * its last piece to {@code (x, y, z)}, its nose, {@code half} to either
     * side, so the channel runs on past the car's front wheels and the car
     * stands in the hole cut for it; none while it cuts none ({@code half} 0)
     * or runs on in one cut before. When the trail lays its next piece (to
     * the car's middle) this one starts from there, its blocks laid from the
     * same start as that piece's.
     */
    private void head(int c, int at, float x, float y, float z, float half, float cut, float top) {
        if (c < BODY_HEADS) {
            head(RUTS + c, at, x, y, z, half, cut, top, true);
        }
    }

    /**
     * Wheel trail {@code at}'s newest piece: from its last piece to the
     * wheel at {@code (x, y, z)}, {@code half} to either side; none while it
     * leaves no trail ({@code half} 0).
     */
    private void wheelHead(int at, float x, float y, float z, float half, float top) {
        if (at < BODY_HEADS * RaceView.WHEELS) {
            head(RUTS + BODY_HEADS + at, at, x, y, z, half, top, top, false);
        }
    }

    private void head(int i, int at, float x, float y, float z, float half, float cut, float top, boolean body) {
        float dx = x - lastX[at];
        float dz = z - lastZ[at];
        if (half <= 0F || !rutOpen[at] || dx * dx + dz * dz < 1F) {
            rutLive[i] = false;
            return;
        }
        piece(i, at, x, y, z, half, cut, top, body);
    }

    /** The car whose newest piece trail piece {@code i} is, or -1 for a piece of the ring. */
    private static int headCar(int i) {
        if (i < RUTS) {
            return -1;
        }
        int h = i - RUTS;
        return h < BODY_HEADS ? h : (h - BODY_HEADS) / RaceView.WHEELS;
    }

    /**
     * The polygons drawn next are trail piece {@code i}'s: a car's newest piece moves its far end on with the
     * car between ticks; any other stays where it lies. {@link Ahead#still} after.
     */
    private void moveWithCar(int i) {
        int c = headCar(i);
        if (c < 0 || c * 3 + 2 >= carV.length) {
            eye.still();
            return;
        }
        int k = i * 4;
        eye.stretch((rutX[k] + rutX[k + 1]) / 2F, (rutZ[k] + rutZ[k + 1]) / 2F, (rutX[k + 2] + rutX[k + 3]) / 2F,
                (rutZ[k + 2] + rutZ[k + 3]) / 2F, carV[c * 3], carV[c * 3 + 1], carV[c * 3 + 2]);
    }

    /**
     * Car {@code c} on the ground drives through the berms of the channels it crosses or runs beside: each one
     * its body overlaps is flattened, so a berm never stands through a car (the owner, 2026-12-10: snow objects
     * "render somewhat bad. In front of other objects, they render": a car cutting across another's channel was
     * drawn with the berm standing through its body). A car running in a channel leaves its berms standing.
     */
    private void throughBerms(RaceView r, int c) {
        float x = r.x[c];
        float z = r.z[c];
        float along = Math.max(nose[c], tail[c]);
        float body = halfWide[c];
        float near = along + body + BERM_MOST_WIDE + RUT_STEP_MOST * 2F;
        for (int i = 0; i < RUTS; i++) {
            if (!rutLive[i] || !rutWide[i] || rutFlat[i] == 3) {
                continue;
            }
            int k = i * 4;
            float fx = x - rutX[k];
            float fz = z - rutZ[k];
            if (fx * fx + fz * fz > near * near) {
                continue;
            }
            float sx = (rutX[k] + rutX[k + 1]) / 2F;
            float sz = (rutZ[k] + rutZ[k + 1]) / 2F;
            float ux = (rutX[k + 3] + rutX[k + 2]) / 2F - sx;
            float uz = (rutZ[k + 3] + rutZ[k + 2]) / 2F - sz;
            float len2 = ux * ux + uz * uz;
            float dot = (x - sx) * ux + (z - sz) * uz;
            // beside this piece: along it from a car's length before its start to one past its end (no root yet)
            if (len2 < 1F || dot < 0F && dot * dot > along * along * len2
                    || dot > len2 && (dot - len2) * (dot - len2) > along * along * len2) {
                continue;
            }
            float ox = rutX[k] - rutX[k + 1];
            float oz = rutZ[k] - rutZ[k + 1];
            float wide = (float) Math.sqrt(ox * ox + oz * oz);
            if (wide < 1F) {
                continue;
            }
            float half = wide / 2F;
            float off = ((x - sx) * ox + (z - sz) * oz) / wide; // towards the side of corners 0 and 3
            float a = Math.abs(off);
            if (a < IN_CHANNEL * half || a - body > half + BERM_MOST_WIDE) {
                continue; // running in it, or clear of its berms
            }
            rutFlat[i] |= (byte) (off > 0F ? 1 : 2);
        }
    }

    /**
     * True if {@code (x, z)} lies well inside a piece of channel cut before
     * by another car, or by trail {@code at} itself more than
     * {@link #OWN_RECENT} ticks ago.
     */
    private boolean inChannel(int at, float x, float z) {
        for (int i = 0; i < RUTS; i++) {
            if (!rutLive[i] || !rutWide[i] || rutCar[i] == at && tick - rutTick[i] < OWN_RECENT) {
                continue;
            }
            int k = i * 4;
            float fx = x - rutX[k];
            float fz = z - rutZ[k];
            if (fx * fx + fz * fz > 360F * 360F) {
                continue;
            }
            // along the piece, from the middle of one end to the middle of the other
            float sx = (rutX[k] + rutX[k + 1]) / 2F;
            float sz = (rutZ[k] + rutZ[k + 1]) / 2F;
            float ux = (rutX[k + 3] + rutX[k + 2]) / 2F - sx;
            float uz = (rutZ[k + 3] + rutZ[k + 2]) / 2F - sz;
            float len2 = ux * ux + uz * uz;
            if (len2 < 1F) {
                continue;
            }
            float t = ((x - sx) * ux + (z - sz) * uz) / len2;
            if (t < 0F || t > 1F) {
                continue;
            }
            float half = (dist(rutX[k], rutZ[k], rutX[k + 1], rutZ[k + 1])
                    + dist(rutX[k + 3], rutZ[k + 3], rutX[k + 2], rutZ[k + 2])) / 4F;
            float side = Math.abs((x - sx) * uz - (z - sz) * ux) / (float) Math.sqrt(len2);
            if (side < half * IN_CHANNEL) {
                return true;
            }
        }
        return false;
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
            float from = dug >= 0 ? Craters.SEEN.mouth(dug) * 1.2F : reach * 0.85F;
            float to = dug >= 0 ? Craters.SEEN.reach(dug) * 0.9F : reach * 1.1F;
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

    /** True if any corner of trail piece {@code i} lies within {@code r} of {@code (x, z)}. */
    private boolean rutWithin(int i, float x, float z, float r) {
        for (int k = 0; k < 4; k++) {
            float dx = rutX[i * 4 + k] - x;
            float dz = rutZ[i * 4 + k] - z;
            if (dx * dx + dz * dz < r * r) {
                return true;
            }
        }
        return false;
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
            if (rutLive[i] && rutWithin(i, x, z, r)) {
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
            int bedItem, int driftBase, int wheelBase, int bankBase, int byCarBase) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        eye.from(queue);
        cutsKnown = false;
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
        byCars(queue, byCarBase);
        bed.queue(queue, bedItem, driftBase, wheelBase);
        for (int i = 0; i < HEAPS; i++) {
            if (heapLive[i] && near(heapX[i], heapZ[i], SEEN) && !field.overBump(heapX[i], heapZ[i])) {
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
     * Queues the walls and berms of the channel pieces by each car near the
     * eye among that car's polygons (from {@code base}): a side seen across
     * the trench (the eye past its other edge) before them all, as the car
     * in the trench is in front of it; any other after them all, so the
     * berms beside and behind a car cover its lower body and wheels, as the
     * car sits down in the trench (the owner, 2026-12-05: "give the snow
     * actual depth"); among themselves the farther first. A piece by two
     * cars goes with the nearer.
     */
    private void byCars(DrawQueue queue, int base) {
        bySides = 0;
        int count = 0;
        for (int i = 0; i < RUTS + HEADS; i++) {
            byCar[i] = -1;
            if (rutLive[i] && rutWide[i] && tick - rutTick[i] < RUT_FILLS && near(rutX[i * 4], rutZ[i * 4], RELIEF)) {
                nearChannels[count++] = i;
            }
        }
        if (count == 0) {
            return;
        }
        for (int c = 0; c < cars; c++) {
            int at = c * 12;
            float x = pose[at];
            float z = pose[at + 2];
            if (!near(x, z, RELIEF)) {
                continue;
            }
            for (int n = 0; n < count; n++) {
                int i = nearChannels[n];
                float best = Float.MAX_VALUE;
                for (int k = 0; k < 4; k++) {
                    float dx = rutX[i * 4 + k] - x;
                    float dz = rutZ[i * 4 + k] - z;
                    best = Math.min(best, dx * dx + dz * dz);
                }
                if (best < BY_CAR * BY_CAR && (byCar[i] < 0 || best < byCarFar[i])) {
                    byCar[i] = c;
                    byCarFar[i] = best;
                }
            }
        }
        for (int n = 0; n < count; n++) {
            int i = nearChannels[n];
            if (byCar[i] < 0) {
                continue;
            }
            if (bySides + 2 > BY_CARS) {
                byCar[i] = -1; // no room among the cars' polygons: its walls and berms are drawn with the trench's
                continue;
            }
            int at = i * 4;
            float up = rutY[i] - rutTop[i] - Math.min(rutCut[i] * BERM_HIGH, BERM_MOST) * 0.5F;
            float midX = (rutX[at] + rutX[at + 1] + rutX[at + 2] + rutX[at + 3]) / 4F;
            float midZ = (rutZ[at] + rutZ[at + 1] + rutZ[at + 2] + rutZ[at + 3]) / 4F;
            for (int side = 0; side < 2; side++) {
                // the middle of its berm: out from the middle of its edge, away from the other edge
                int p = side == 0 ? at : at + 1;
                int q = side == 0 ? at + 3 : at + 2;
                int p2 = side == 0 ? at + 1 : at;
                int q2 = side == 0 ? at + 2 : at + 3;
                float ex = (rutX[p] + rutX[q]) / 2F;
                float ez = (rutZ[p] + rutZ[q]) / 2F;
                float ox = ex - (rutX[p2] + rutX[q2]) / 2F;
                float oz = ez - (rutZ[p2] + rutZ[q2]) / 2F;
                float ol = (float) Math.sqrt(ox * ox + oz * oz) + 1e-3F;
                float dx = ex + ox / ol * BERM_LEAST_WIDE - eyeX;
                float dy = up - eyeY;
                float dz = ez + oz / ol * BERM_LEAST_WIDE - eyeZ;
                float far = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-3F;
                // seen across the trench (the eye past its other edge), the berm is behind what is in it: the car
                // covers it; else it covers the car's foot, as the car sits down in the trench (the picture's
                // berms over the car's corners); either way the farther sides first
                boolean across = ((eyeX - midX) * ox + (eyeZ - midZ) * oz) / ol < -ol / 2F;
                float put = across ? BEHIND_CAR + far : far / 16F;
                byPiece[bySides] = i;
                bySide[bySides] = side;
                byOver[bySides] = !across;
                queue.within(byCar[i], -1, eyeX + dx / far * put, eyeY + dy / far * put, eyeZ + dz / far * put,
                        base + bySides);
                bySides++;
            }
        }
    }

    /** Where across the world (x) by-car side {@code k} of this frame lies: the middle of its edge (for a check). */
    float bermSideX(int k) {
        int at = byPiece[k] * 4;
        return bySide[k] == 0 ? (rutX[at] + rutX[at + 3]) / 2F : (rutX[at + 1] + rutX[at + 2]) / 2F;
    }

    /** Draws side {@code item} of those queued among the cars' polygons this frame: its wall and its berm. */
    void drawByCar(Canvas canvas, int item) {
        if (item < 0 || item >= bySides) {
            return;
        }
        int i = byPiece[item];
        if (!rutLive[i]) {
            return;
        }
        float dx = rutX[i * 4] - eyeX;
        float dz = rutZ[i * 4] - eyeZ;
        moveWithCar(i);
        channel(canvas, i, 1F - (tick - rutTick[i]) / (float) RUT_FILLS, groundShown(),
                dx * dx + dz * dz < CHUNKY * CHUNKY, CUT_SIDES, 1 << bySide[item]);
        eye.still();
        canvas.dither(1F);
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
        float bedDeep = SnowBed.deep(depth);
        // the faces across the trenches' open ends first: the floors cover their feet
        cuts();
        for (int n = 0; n < cutCount; n++) {
            int i = cutNow[n];
            float dx = rutX[i * 4] - eyeX;
            float dz = rutZ[i * 4] - eyeZ;
            endOrder[n] = (long) Float.floatToIntBits(dx * dx + dz * dz) << 32 | i;
        }
        java.util.Arrays.sort(endOrder, 0, cutCount);
        endFaces(canvas, endOrder, cutCount, white);
        int cuts = 0;
        for (int pass = 0; pass < 2; pass++) {
            long[] near = pass == 0 ? cutOrder : order;
            int count = 0;
            for (int i = 0; i < RUTS + HEADS; i++) {
                if (!rutLive[i] || rutWide[i] != (pass == 0)) {
                    continue;
                }
                int age = tick - rutTick[i];
                if (age >= RUT_FILLS && i < RUTS) {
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
                // far off, a trail is a flat mark: over the bed's highest, which its facets reach here and there
                float over = Math.abs(rutY[i] - GROUND) < 1F ? Math.max(rutTop[i], bedDeep) : rutTop[i];
                for (int k = 0; k < 4; k++) {
                    cx[k] = rutX[i * 4 + k];
                    cy[k] = rutY[i] - over - MARK_OVER;
                    cz[k] = rutZ[i * 4 + k];
                }
                canvas.color(field.show(canvas, far, cx[0], cy[0], cz[0]));
                canvas.dither((rutWide[i] ? 0.5F : 1F) * RUT_COVER * left);
                moveWithCar(i);
                eye.world(canvas, cx, cy, cz, 4);
                eye.still();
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

    /* ------------------------------------------------------------ holes */

    /**
     * How far out past each edge a channel's hole in the bed reaches, under
     * its walls: they lean out from the floor and cross the bed's level 1 to
     * 3 units outside the edge, so with the bed cut this far they stand clear
     * of it from the floor up, and the bed meets each wall where the wall
     * comes up through it.
     */
    static final float HOLE_OUT = 4F;
    /** How far past a hole's sides its backing reaches, and past an open end of the trench (along it). */
    static final float BACKING_OUT = 1F;
    static final float BACKING_PAST_END = 30F;
    /** How high a hole's backing lies over the ground: the grooves' bottom. */
    static final float BACKING_UP = 0.5F;
    /** How far over the bed's top where it meets a trench's open end the face across the end reaches. */
    static final float END_OVER = 0.5F;

    /**
     * Draws the bed's top round the eye with the trench pieces near it cut
     * out of it (the owner, 2026-12-06: "Snow holes, then a depth test"):
     * every channel piece and every wheel's cut into the bed drawn as a cut
     * this frame makes a hole ({@link #cuts}), so no bed lies under a
     * trench, and nothing of the bed is in front of the trench's floor and
     * walls. Under each hole first a backing in the floor's colour, so a
     * pixel left between the trench's parts shows the floor, not the stage.
     * The cars' shapes pressed into the bed near the eye are cut out of it
     * the same way ({@link SnowBed#holes}).
     */
    void drawField(Canvas canvas) {
        field.clearHoles();
        if (ruts > 0) {
            cuts();
            holes(canvas);
        }
        bed.holes(canvas);
        field.draw(canvas, eye); // the holes stay for the frame: the road's ruts, drawn next, are not over them
    }

    /** Whether {@link #cuts} has been worked out for the frame being drawn ({@link #queue} starts each). */
    private boolean cutsKnown;
    /* the trail pieces drawn as cuts this frame, and whether each starts or ends open (no cut piece runs on there) */
    private final int[] cutNow = new int[RUTS + HEADS];
    private int cutCount;
    private final boolean[] openStart = new boolean[RUTS + HEADS];
    private final boolean[] openEnd = new boolean[RUTS + HEADS];
    /* the ends of the pieces near enough for their relief, sorted, to find which run on into which */
    private final long[] startsSorted = new long[RUTS + HEADS];
    private final long[] endsSorted = new long[RUTS + HEADS];
    private final float[] holeX = new float[4];
    private final float[] holeZ = new float[4];

    /**
     * The pieces drawn as cuts this frame, as {@link #drawGround} and
     * {@link #relief} pick them (live and not yet filled in, near enough for
     * their relief and not behind the eye, wide enough at both ends to draw,
     * a channel or a wheel's cut into the flat ground's bed; a rut pressed
     * into a channel's floor is not drawn), and which of them start or end
     * open: no live piece of the same kind (a channel's, a wheel's) near
     * enough for its relief runs on there, so the trench stops (where a
     * trail starts, where a car stopped cutting, at the car's nose, where the
     * cuts go on as flat marks farther out). Pieces behind the eye still run
     * the trench on. An open end inside another car's channel is not one:
     * the trench runs on in that one.
     */
    private void cuts() {
        if (cutsKnown) {
            return;
        }
        cutsKnown = true;
        cutCount = 0;
        int near = 0;
        for (int i = 0; i < RUTS + HEADS; i++) {
            if (!rutLive[i] || tick - rutTick[i] >= RUT_FILLS && i < RUTS || !rutWide[i] && rutPressed[i]) {
                continue;
            }
            int at = i * 4;
            float dx = rutX[at] - eyeX;
            float dz = rutZ[at] - eyeZ;
            float relief = rutWide[i] ? RELIEF : WHEEL_RELIEF;
            if (dx * dx + dz * dz >= relief * relief) {
                continue;
            }
            // a piece's start is the end before it, corner for corner (piece copies them); a kind's keys its own
            startsSorted[near] = edgeKey(at, at + 1, rutWide[i]);
            endsSorted[near++] = edgeKey(at + 3, at + 2, rutWide[i]);
            if (dx * eye.look[0] + dz * eye.look[2] >= -RUT_STEP_MOST * 2F
                    && (rutWide[i] || Math.abs(rutY[i] - GROUND) < 1F)
                    && dist(rutX[at], rutZ[at], rutX[at + 1], rutZ[at + 1]) >= 1F
                    && dist(rutX[at + 3], rutZ[at + 3], rutX[at + 2], rutZ[at + 2]) >= 1F) {
                cutNow[cutCount++] = i;
            }
        }
        java.util.Arrays.sort(startsSorted, 0, near);
        java.util.Arrays.sort(endsSorted, 0, near);
        for (int n = 0; n < cutCount; n++) {
            int i = cutNow[n];
            int at = i * 4;
            boolean wide = rutWide[i];
            openStart[i] = java.util.Arrays.binarySearch(endsSorted, 0, near, edgeKey(at, at + 1, wide)) < 0
                    && !inOtherChannel(i, (rutX[at] + rutX[at + 1]) / 2F, (rutZ[at] + rutZ[at + 1]) / 2F);
            openEnd[i] = java.util.Arrays.binarySearch(startsSorted, 0, near, edgeKey(at + 3, at + 2, wide)) < 0
                    && !inOtherChannel(i, (rutX[at + 3] + rutX[at + 2]) / 2F, (rutZ[at + 3] + rutZ[at + 2]) / 2F);
        }
    }

    /**
     * True if {@code (x, z)}, an end of piece {@code i}, lies inside a channel
     * piece drawn as a cut this frame that is not {@code i} and does not share
     * that end with it: the end opens into that channel.
     */
    private boolean inOtherChannel(int i, float x, float z) {
        for (int n = 0; n < cutCount; n++) {
            int j = cutNow[n];
            if (j == i || !rutWide[j]) {
                continue;
            }
            int k = j * 4;
            float fx = x - rutX[k];
            float fz = z - rutZ[k];
            if (fx * fx + fz * fz > 400F * 400F) {
                continue;
            }
            // inside the piece's outline, a little in from its edges and ends (the ends shared with i are its edges)
            float turn = winding(k);
            boolean inside = true;
            for (int e = 0; e < 4 && inside; e++) {
                int a = k + e;
                int b = k + (e + 1 & 3);
                float side = (rutX[b] - rutX[a]) * (z - rutZ[a]) - (rutZ[b] - rutZ[a]) * (x - rutX[a]);
                float len = dist(rutX[a], rutZ[a], rutX[b], rutZ[b]);
                // the corners turn one way (0, 1, 2, 3): inside is on the same side of every edge, by 2 units
                inside = len > 0F && side * turn > 2F * len;
            }
            if (inside) {
                return true;
            }
        }
        return false;
    }

    /** Which way trail piece {@code k}'s corners turn in (x, z): 1 or -1. */
    private float winding(int k) {
        float twice = 0F;
        for (int e = 0; e < 4; e++) {
            int a = k + e;
            int b = k + (e + 1 & 3);
            twice += rutX[a] * rutZ[b] - rutX[b] * rutZ[a];
        }
        return twice >= 0F ? 1F : -1F;
    }

    /**
     * Cuts the holes of this frame's cut pieces out of the bed ({@link #cuts}),
     * and draws the backing under each: a channel's outline widened
     * {@link #HOLE_OUT} past each edge, under its walls; a wheel's cut its
     * own outline (its walls lie inside its edges). Each backing lies
     * {@link #BACKING_UP} over the ground, {@link #BACKING_OUT} wider than
     * its hole and {@link #BACKING_PAST_END} longer past an open end, in the
     * floor's colour.
     */
    private void holes(Canvas canvas) {
        if (cutCount == 0) {
            return;
        }
        int floor = Rgb.mix(groundShown(), SnowField.SHADOW, FLOOR_SHADE);
        canvas.dither(1F);
        for (int n = 0; n < cutCount; n++) {
            int i = cutNow[n];
            float out = rutWide[i] ? HOLE_OUT : 0F;
            outline(i, out, 0F, 0F);
            field.hole(holeX, holeZ);
            outline(i, out + BACKING_OUT, openStart[i] ? BACKING_PAST_END : 0F, openEnd[i] ? BACKING_PAST_END : 0F);
            float y = rutY[i] - BACKING_UP;
            for (int k = 0; k < 4; k++) {
                cx[k] = holeX[k];
                cy[k] = y;
                cz[k] = holeZ[k];
            }
            canvas.color(field.show(canvas, floor, cx[0], y, cz[0]));
            moveWithCar(i);
            eye.world(canvas, cx, cy, cz, 4);
            eye.still();
        }
    }

    /**
     * Trail piece {@code i}'s outline into {@link #holeX}, {@link #holeZ}
     * (its corners in their order), each edge moved {@code out} outwards
     * across it, its start {@code back} back along it and its end
     * {@code past} on.
     */
    private void outline(int i, float out, float back, float past) {
        int at = i * 4;
        float ax = rutX[at + 1] - rutX[at];
        float az = rutZ[at + 1] - rutZ[at];
        float bx = rutX[at + 2] - rutX[at + 3];
        float bz = rutZ[at + 2] - rutZ[at + 3];
        float al = (float) Math.sqrt(ax * ax + az * az);
        float bl = (float) Math.sqrt(bx * bx + bz * bz);
        ax /= al;
        az /= al;
        bx /= bl;
        bz /= bl;
        // along the piece, from the middle of its start to the middle of its end
        float ux = (rutX[at + 3] + rutX[at + 2] - rutX[at] - rutX[at + 1]) / 2F;
        float uz = (rutZ[at + 3] + rutZ[at + 2] - rutZ[at] - rutZ[at + 1]) / 2F;
        float ul = (float) Math.sqrt(ux * ux + uz * uz) + 1e-6F;
        ux /= ul;
        uz /= ul;
        holeX[0] = rutX[at] - ax * out - ux * back;
        holeZ[0] = rutZ[at] - az * out - uz * back;
        holeX[1] = rutX[at + 1] + ax * out - ux * back;
        holeZ[1] = rutZ[at + 1] + az * out - uz * back;
        holeX[2] = rutX[at + 2] + bx * out + ux * past;
        holeZ[2] = rutZ[at + 2] + bz * out + uz * past;
        holeX[3] = rutX[at + 3] - bx * out + ux * past;
        holeZ[3] = rutZ[at + 3] - bz * out + uz * past;
    }

    /**
     * Draws the faces across the open ends of this frame's cut pieces, the
     * farthest first: each the snow the trench stops at, from under the
     * floor (the grooves' bottom) up to the bed's top where it meets the end,
     * as wide as the hole, in the trench's blue, turned into the trench; one
     * turned from the eye is left out. Drawn before the floors, which cover
     * its foot.
     */
    private void endFaces(Canvas canvas, long[] near, int count, int white) {
        int lit = SnowField.lit(white);
        canvas.dither(1F);
        for (int n = count - 1; n >= 0; n--) {
            int i = (int) near[n];
            moveWithCar(i);
            if (openEnd[i]) {
                endFace(canvas, i, true, lit);
            }
            if (openStart[i]) {
                endFace(canvas, i, false, lit);
            }
            eye.still();
        }
    }

    /** The face across piece {@code i}'s end ({@code end}) or its start, as {@link #endFaces} draws it. */
    private void endFace(Canvas canvas, int i, boolean end, int lit) {
        float out = rutWide[i] ? HOLE_OUT : 0F;
        outline(i, out, 0F, 0F);
        // across the end: from its first corner to its second; into the trench: back along it from the end
        int p = end ? 3 : 0;
        int q = end ? 2 : 1;
        float x0 = holeX[p];
        float z0 = holeZ[p];
        float x1 = holeX[q];
        float z1 = holeZ[q];
        float mx = (x0 + x1) / 2F;
        float mz = (z0 + z1) / 2F;
        float bed = Math.max(field.height(x0, z0), Math.max(field.height(x1, z1), field.height(mx, mz)));
        float topY = GROUND - bed - END_OVER;
        float footY = rutY[i] - BACKING_UP;
        if (footY <= topY) {
            return;
        }
        bermCorner(0, x0, footY, z0);
        bermCorner(1, x1, footY, z1);
        bermCorner(2, x1, topY, z1);
        bermCorner(3, x0, topY, z0);
        // a point beyond the face, out of the trench, so the face turns away from it: into the trench
        int at = i * 4;
        float ox = end ? (rutX[at + 3] + rutX[at + 2] - rutX[at] - rutX[at + 1]) : (rutX[at] + rutX[at + 1] - rutX[at + 3]
                - rutX[at + 2]);
        float oz = end ? (rutZ[at + 3] + rutZ[at + 2] - rutZ[at] - rutZ[at + 1]) : (rutZ[at] + rutZ[at + 1] - rutZ[at + 3]
                - rutZ[at + 2]);
        float ol = (float) Math.sqrt(ox * ox + oz * oz) + 1e-6F;
        blockFace(canvas, END_FACE, mx + ox / ol * 50F, (footY + topY) / 2F, mz + oz / ol * 50F, lit, TRENCH,
                WALL_OPEN, 0F);
    }

    /** The corners of a face across a trench's open end, as {@link #endFace} sets them. */
    private static final int[] END_FACE = {0, 1, 2, 3};

    /**
     * A key for the edge of a trail piece from corner {@code p} to corner
     * {@code q} of a channel ({@code wide}) or a wheel's trail: the same for
     * the same corners to the bit.
     */
    private long edgeKey(int p, int q, boolean wide) {
        long h = Float.floatToIntBits(rutX[p]);
        h = h * 0x9E3779B97F4A7C15L + Float.floatToIntBits(rutZ[p]);
        h = h * 0x9E3779B97F4A7C15L + Float.floatToIntBits(rutX[q]);
        h = h * 0x9E3779B97F4A7C15L + Float.floatToIntBits(rutZ[q]);
        h = h * 0x9E3779B97F4A7C15L + (wide ? 1 : 2);
        return h ^ h >>> 29;
    }

    /** Draws parts {@code parts} of the {@code count} trail pieces in {@code near}, the farthest first. */
    private void relief(Canvas canvas, long[] near, int count, int white, int parts) {
        for (int n = count - 1; n >= 0; n--) {
            int i = (int) near[n];
            boolean chunky = Float.intBitsToFloat((int) (near[n] >>> 32)) < CHUNKY * CHUNKY;
            moveWithCar(i);
            relief(canvas, i, 1F - (tick - rutTick[i]) / (float) RUT_FILLS, white, chunky, parts);
            eye.still();
            if ((parts & CUT_SIDES) != 0) {
                drawnRuts++;
            }
        }
    }

    /** The trail pieces near the eye, by their distance from it, for the frame being drawn: the wheels', the channels'. */
    private final long[] order = new long[RUTS + HEADS];
    private final long[] cutOrder = new long[RUTS + HEADS];
    private final long[] endOrder = new long[RUTS + HEADS];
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
     * of it not yet filled in by the snowfall (1 to 0). A body's channel is
     * drawn as {@link #channel}; a wheel's rut in the bed is cut into it at
     * its edges (the bed's level): its floor sunk as deep as it was cut
     * ({@link #CUT_FLOOR}), and ({@link #CUT_SIDES}) a steep wall down to it
     * inside each edge and outside each edge a low berm of the snow it pushed
     * aside, its crest higher in one place than another, each face lit by its
     * slope; a face turned from the eye is left out. A rut pressed into a
     * channel's floor is not drawn: the channel's floor has the tyres'
     * grooves. The side farther from the eye is drawn first, so the nearer
     * berm covers what lies behind it.
     */
    private void relief(Canvas canvas, int i, float left, int white, boolean chunky, int parts) {
        if (rutWide[i]) {
            // the walls and berms of a piece by a car are drawn among the car's polygons
            channel(canvas, i, left, white, chunky, parts, byCar[i] >= 0 ? 0 : 3);
            return;
        }
        if (rutPressed[i]) {
            return;
        }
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
        // steep walls in deep snow (thin snow still shows its edge)
        float wall = Math.min(Math.max(cut * 0.35F, 2.5F), Math.min(al, bl) * 0.3F);
        if ((parts & CUT_FLOOR) != 0) {
            float deep = Math.min(1F, cut / SnowField.level(SnowBed.THIN + SnowBed.DEEPENS)); // of the deepest
            int packed = roads.packed();
            // a wheel presses through to what lies under thin snow
            int floor = rise <= PACK ? Rgb.mix(white, SnowRoads.DEEP_SHADOW, 0.6F)
                    : Rgb.mix(Rgb.mix(rutUnder[i], 0x000000, 0.15F), packed, 0.15F + 0.6F * deep);
            canvas.color(field.show(canvas, floor, rutX[at], floorY, rutZ[at]));
            canvas.dither(Math.min(1F, 0.92F * (0.25F + 0.75F * left)));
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
        int shade = Rgb.mix(white, SnowRoads.DEEP_SHADOW, 0.85F);
        int bermShade = SnowRoads.heapShade(white);
        float berm = Math.min(cut * 0.5F, 2.5F);
        float bermWide = Math.min(Math.max(cut * 2.2F, 4F), 12F);
        // the side farther from the eye first
        int first = fartherSide(at);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? first : 1 - first;
            float way = side == 0 ? 1F : -1F; // inwards across the trail from this edge
            int p = side == 0 ? at : at + 1;
            int q = side == 0 ? at + 3 : at + 2;
            // the wall: from the snow's top at the edge down to the floor's edge
            face(canvas, rutX[p], top, rutZ[p], rutX[p] + way * ax * wall, floorY, rutZ[p] + way * az * wall,
                    rutX[q] + way * bx * wall, floorY, rutZ[q] + way * bz * wall, rutX[q], top, rutZ[q], lit, shade,
                    1F);
            // a low berm up from the edge to its crest and down outside it to the snow's top again, each
            // corner's crest as high and as far out as it is at that place
            // (the eye on the trail's side of this edge sees the berm from inside)
            boolean inside = ((eyeX - rutX[p]) * ax + (eyeZ - rutZ[p]) * az) * way > 0F;
            bermChunk(canvas, p, q, way, ax, az, bx, bz, top, berm, bermWide, inside, lit, bermShade);
        }
        drawnRelief++;
    }

    /** Which edge of trail piece {@code at} (its first corner) lies farther from the eye: 0 the first, 1 the second. */
    private int fartherSide(int at) {
        float m0x = (rutX[at] + rutX[at + 3]) / 2F - eyeX;
        float m0z = (rutZ[at] + rutZ[at + 3]) / 2F - eyeZ;
        float m1x = (rutX[at + 1] + rutX[at + 2]) / 2F - eyeX;
        float m1z = (rutZ[at + 1] + rutZ[at + 2]) / 2F - eyeZ;
        return m0x * m0x + m0z * m0z >= m1x * m1x + m1z * m1z ? 0 : 1;
    }

    /**
     * Parts {@code parts} of channel piece {@code i} near the eye, {@code left}
     * of it not yet filled in (1 to 0), as in the picture the owner picked
     * (2026-12-05: "give the snow actual depth... Try to make it 1:1"): its
     * floor ({@link #CUT_FLOOR}) packed down below the bed's top, the rear
     * tyres' grooves along it, each a V of two faces, one turned to the light
     * and one in shade; and ({@link #CUT_SIDES}) on each side its berm, a row
     * of chunky rounded blocks that meet with no gap, each its own height,
     * white on top, whose inner faces, from the floor up and leaning out a
     * little ({@link #WALL_LEAN}), are the trench's blue wall. It has
     * {@link #CHUNK}-long blocks when it is {@code chunky} (near the eye),
     * one a piece farther. The side farther from the eye first, so the
     * nearer berm covers what lies behind it; a face turned from the eye is
     * left out.
     */
    private void channel(Canvas canvas, int i, float left, int white, boolean chunky, int parts, int sides) {
        sides &= ~rutFlat[i]; // the berms a car drove through lie flat
        int at = i * 4;
        float ax = rutX[at + 1] - rutX[at];
        float az = rutZ[at + 1] - rutZ[at];
        float bx = rutX[at + 2] - rutX[at + 3];
        float bz = rutZ[at + 2] - rutZ[at + 3];
        float al = (float) Math.sqrt(ax * ax + az * az);
        float bl = (float) Math.sqrt(bx * bx + bz * bz);
        if (al < 1F || bl < 1F) {
            return;
        }
        float rise = rutTop[i];
        float top = rutY[i] - rise - 0.2F;
        float cut = Math.min(rutCut[i] * (0.35F + 0.65F * left), rise);
        float floorY = top + Math.max(cut, 0.6F);
        // the wall's foot a little in from the edge
        float foot = Math.min(WALL_FOOT, Math.min(al, bl) * 0.1F);
        if ((parts & CUT_FLOOR) != 0) {
            channelFloor(canvas, i, at, floorY, white);
        }
        if ((parts & CUT_SIDES) == 0 || sides == 0) {
            return;
        }
        ax /= al;
        az /= al;
        bx /= bl;
        bz /= bl;
        canvas.dither(1F);
        int lit = SnowField.lit(white);
        int bermShade = Rgb.mix(white, SnowField.SHADOW, BLOCK_SHADE);
        float berm = Math.min(cut * BERM_HIGH, BERM_MOST);
        float bermWide = Math.min(Math.max(cut * BERM_OUT, BERM_LEAST_WIDE), BERM_MOST_WIDE);
        int first = fartherSide(at);
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? first : 1 - first;
            if ((sides & 1 << side) == 0) {
                continue;
            }
            float way = side == 0 ? 1F : -1F; // inwards across the trail from this edge
            int p = side == 0 ? at : at + 1;
            int q = side == 0 ? at + 3 : at + 2;
            // the berm in blocks along it, each about CHUNK long, laid from the piece's start (so the piece
            // a car is cutting keeps its blocks as it grows, and they are the same once it is laid down),
            // the farther end's first
            float length = dist(rutX[p], rutZ[p], rutX[q], rutZ[q]);
            int blocks = chunky ? blocksAlong(p, length) : 1;
            if (blocks == 1) {
                blockAt[1] = 1F;
            }
            float e0 = (rutX[p] - eyeX) * (rutX[p] - eyeX) + (rutZ[p] - eyeZ) * (rutZ[p] - eyeZ);
            float e1 = (rutX[q] - eyeX) * (rutX[q] - eyeX) + (rutZ[q] - eyeZ) * (rutZ[q] - eyeZ);
            for (int k = 0; k < blocks; k++) {
                int b = e0 >= e1 ? k : blocks - 1 - k;
                bermBlock(canvas, p, q, way, blockAt[b], blockAt[b + 1], ax, az, bx, bz, top, floorY, foot, berm,
                        bermWide, lit, bermShade);
            }
        }
        drawnRelief++;
    }

    /* where along a berm edge its blocks start and end, as shares of it (the first 0, the last 1) */
    private final float[] blockAt = new float[MOST_BLOCKS + 1];
    private static final int MOST_BLOCKS = 8;

    /**
     * Lays the blocks of the berm along the edge from corner {@code p},
     * {@code length} long, into {@link #blockAt}, each between
     * {@link #CHUNK_LEAST} and {@link #CHUNK_MOST} of {@link #CHUNK} long,
     * its own (from the edge's start, the same every frame); returns how
     * many.
     */
    private int blocksAlong(int p, float length) {
        int rx = Math.round(rutX[p]);
        int rz = Math.round(rutZ[p]);
        blockAt[0] = 0F;
        float d = 0F;
        int n = 0;
        while (n < MOST_BLOCKS) {
            d += CHUNK * (CHUNK_LEAST + (CHUNK_MOST - CHUNK_LEAST) * Fall.hash(rx, rz + n, 57));
            n++;
            if (d >= length - 1F || n == MOST_BLOCKS) {
                blockAt[n] = 1F;
                break;
            }
            blockAt[n] = d / length;
        }
        return n;
    }

    /* a channel floor's points across, from wall foot to wall foot: shares of the width and how deep each lies */
    private final float[] across = new float[8];
    private final float[] sunk = new float[8];

    /**
     * Channel piece {@code i}'s floor at {@code floorY}, from one edge to the
     * other, under the walls'
     * feet, so wall and floor overlap instead of meeting at a line: packed
     * snow, and along it where the rear tyres ran a V-shaped groove
     * {@link #GROOVE_DEEP} deep (not through to the ground), its faces lit by
     * their slope. The pieces of a channel share their ends, so its floor
     * and grooves run on unbroken.
     */
    private void channelFloor(Canvas canvas, int i, int at, float floorY, int white) {
        int n = 0;
        float g = rutGroove[i];
        float h = rutGrooveHalf[i];
        across[n] = 0F;
        sunk[n++] = 0F;
        if (g - h > 0.02F && 0.5F - g - h > 0.01F) {
            float deep = Math.min(GROOVE_DEEP, Math.max(0F, rutY[i] - floorY - 0.5F));
            for (int k = -1; k <= 1; k += 2) {
                float c = 0.5F + k * g;
                int from = n;
                across[n] = c - h;
                sunk[n++] = 0F;
                across[n] = c;
                sunk[n++] = deep;
                across[n] = c + h;
                sunk[n++] = 0F;
                if (k > 0 && across[from] <= across[from - 1]) {
                    n = 1; // the grooves would meet: none
                    break;
                }
            }
        }
        across[n] = 1F;
        sunk[n++] = 0F;
        int floor = Rgb.mix(white, SnowField.SHADOW, FLOOR_SHADE);
        int grooveLit = Rgb.mix(white, SnowField.SHADOW, FLOOR_SHADE * 0.5F);
        int grooveShade = GROOVE;
        canvas.dither(1F);
        for (int k = 0; k + 1 < n; k++) {
            float u = across[k];
            float w = across[k + 1];
            float y0 = floorY + sunk[k];
            float y1 = floorY + sunk[k + 1];
            float sx0 = rutX[at] + (rutX[at + 1] - rutX[at]) * u;
            float sz0 = rutZ[at] + (rutZ[at + 1] - rutZ[at]) * u;
            float sx1 = rutX[at] + (rutX[at + 1] - rutX[at]) * w;
            float sz1 = rutZ[at] + (rutZ[at + 1] - rutZ[at]) * w;
            float ex1 = rutX[at + 3] + (rutX[at + 2] - rutX[at + 3]) * w;
            float ez1 = rutZ[at + 3] + (rutZ[at + 2] - rutZ[at + 3]) * w;
            float ex0 = rutX[at + 3] + (rutX[at + 2] - rutX[at + 3]) * u;
            float ez0 = rutZ[at + 3] + (rutZ[at + 2] - rutZ[at + 3]) * u;
            if (y0 == y1) {
                canvas.color(field.show(canvas, floor, sx0, y0, sz0));
                cx[0] = sx0;
                cz[0] = sz0;
                cx[1] = sx1;
                cz[1] = sz1;
                cx[2] = ex1;
                cz[2] = ez1;
                cx[3] = ex0;
                cz[3] = ez0;
                cy[0] = cy[1] = cy[2] = cy[3] = y0;
                eye.world(canvas, cx, cy, cz, 4);
            } else {
                face(canvas, sx0, y0, sz0, sx1, y1, sz1, ex1, y1, ez1, ex0, y0, ez0, grooveLit, grooveShade, 1F);
            }
        }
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

    /**
     * One block of a channel's berm along the edge from corner {@code p} to
     * {@code q}, from share {@code t0} to {@code t1} of it, as in the
     * picture: a chunk of snow, the same across all along it, highest at
     * its back ({@code t0}) and falling to {@link #FRONT_LOW} of that at its
     * front. Across it, from the trench: its inner face, in the trench's
     * blue, standing from the floor at {@code floorY}, {@code foot} in from
     * the edge, leaning out; a bevel rounding it off ({@link #BEVEL_FROM});
     * its top, falling a little outwards, white; a short steep side down to
     * the bed's top {@code top} outside; and at each end a face, the step to
     * the next block, in the trench's blue part of the way to white
     * ({@link #STEP_LIT}). Its height is its own place's, and how far out
     * each of its corners lies each end's own (the same every frame, and
     * the same for the next block there), so at each end it stands on the
     * floor and the bed where the next block does, and there is no gap. A
     * block is convex, so of its faces only those turned to the eye are
     * drawn and none covers another.
     */
    private void bermBlock(Canvas canvas, int p, int q, float way, float t0, float t1, float ax, float az, float bx,
            float bz, float top, float floorY, float foot, float berm, float bermWide, int lit, int shade) {
        // the block's own height, from where it starts (the same every frame, while the piece grows too)
        float sx = rutX[p] + (rutX[q] - rutX[p]) * t0;
        float sz = rutZ[p] + (rutZ[q] - rutZ[p]) * t0;
        float h = berm * (BLOCK_LEAST + (1F - BLOCK_LEAST) * Fall.hash(Math.round(sx), Math.round(sz), 51));
        float wall = floorY - top;
        // its top falls from its back to its front, the farther the longer it is
        float span = dist(rutX[p], rutZ[p], rutX[q], rutZ[q]) * (t1 - t0);
        float front = h * (1F - (1F - FRONT_LOW) * Math.min(1F, span / CHUNK));
        for (int e = 0; e < 2; e++) {
            float t = e == 0 ? t0 : t1;
            float he = e == 0 ? h : front;
            // at the edge's ends its corners themselves, which the pieces before and after share, so a joint
            // there is the same place to the last bit for both blocks (its top's reach below is drawn from it)
            float x = t <= 0F ? rutX[p] : t >= 1F ? rutX[q] : rutX[p] + (rutX[q] - rutX[p]) * t;
            float z = t <= 0F ? rutZ[p] : t >= 1F ? rutZ[q] : rutZ[p] + (rutZ[q] - rutZ[p]) * t;
            // out from the trail, across it, as it turns from one end to the other
            float ox = -way * (ax + (bx - ax) * t);
            float oz = -way * (az + (bz - az) * t);
            // how far out each corner lies is this end's, worked out for the berm as tall as it gets, not for the
            // block: the next block's end here lies just as far out, so the two stand on the floor and the bed
            // together and only their heights differ (the step between them). The lean changes smoothly along the
            // berm, the top's reach is each joint's own, so the berm's outline stays as uneven as the picture's
            int jx = Math.round(x);
            int jz = Math.round(z);
            float lean = WALL_LEAN * (0.7F + 0.6F * alongBerm(x, z, 53));
            float topWide = bermWide * (TOP_LEAST + TOP_MORE * Fall.hash(jx, jz, 52));
            float low = 0.75F + 0.2F * Fall.hash(jx, jz, 54);
            float from = (wall + berm) * lean - foot; // where the top would start without the bevel
            float bevel = (wall + berm * BEVEL_FROM) * lean - foot;
            float inner = from + topWide * BEVEL_WIDE;
            float outer = from + topWide;
            float reach = outer + berm * low * OUTER_LEAN;
            int b = e * BLOCK_ACROSS;
            bermCorner(b, x - ox * foot, floorY, z - oz * foot);
            bermCorner(b + 1, x + ox * bevel, top - he * BEVEL_FROM, z + oz * bevel);
            bermCorner(b + 2, x + ox * inner, top - he, z + oz * inner);
            bermCorner(b + 3, x + ox * outer, top - he * low, z + oz * outer);
            bermCorner(b + 4, x + ox * reach, top, z + oz * reach);
        }
        // its middle, for which way each face turns
        float mx = 0F;
        float my = 0F;
        float mz = 0F;
        for (int k = 0; k < 2 * BLOCK_ACROSS; k++) {
            mx += bx4[k] / (2 * BLOCK_ACROSS);
            my += by4[k] / (2 * BLOCK_ACROSS);
            mz += bz4[k] / (2 * BLOCK_ACROSS);
        }
        blockFace(canvas, BLOCK_FACES[0], mx, my, mz, lit, TRENCH, WALL_OPEN, 0F); // up from the trench floor
        blockFace(canvas, BLOCK_FACES[1], mx, my, mz, lit, shade, 1F, 0F); // the bevel
        blockFace(canvas, BLOCK_FACES[2], mx, my, mz, lit, shade, 1F, 1F); // the top
        blockFace(canvas, BLOCK_FACES[3], mx, my, mz, lit, shade, 1F, 0F); // down to the snow outside
        blockFace(canvas, BLOCK_FACES[4], mx, my, mz, lit, TRENCH, 0F, STEP_LIT); // the steps to the next blocks
        blockFace(canvas, BLOCK_FACES[5], mx, my, mz, lit, TRENCH, 0F, STEP_LIT);
    }

    /** A berm block's corners across it at each end: the floor, the bevel's foot, the top's two edges, the bed outside. */
    private static final int BLOCK_ACROSS = 5;
    /**
     * A berm block's faces, by their corners (across it at its first end 0
     * to 4, at its second 5 to 9): its inner face up from the trench floor,
     * the bevel, its top, its side down to the bed outside, and its two ends.
     */
    private static final int[][] BLOCK_FACES = {
        {0, 5, 6, 1}, {1, 6, 7, 2}, {2, 7, 8, 3}, {3, 8, 9, 4}, {0, 1, 2, 3, 4}, {5, 9, 8, 7, 6},
    };

    /** Smooth value noise over the ground, 0 to 1, about {@link #BERM_CELL} units across: the same at a place every frame. */
    private static float alongBerm(float x, float z, int seed) {
        float u = x / BERM_CELL;
        float v = z / BERM_CELL;
        int i = (int) Math.floor(u);
        int j = (int) Math.floor(v);
        float fu = u - i;
        float fv = v - j;
        fu = fu * fu * (3F - 2F * fu);
        fv = fv * fv * (3F - 2F * fv);
        float a = Fall.hash(i, j, seed);
        float b = Fall.hash(i + 1, j, seed);
        float c = Fall.hash(i, j + 1, seed);
        float d = Fall.hash(i + 1, j + 1, seed);
        return a + (b - a) * fu + (c - a) * fv + (a - b - c + d) * fu * fv;
    }

    /* a berm's corners: across it at its first end, then at its second (a wheel's berm 4 each, a block 5) */
    private final float[] bx4 = new float[2 * BLOCK_ACROSS];
    private final float[] by4 = new float[2 * BLOCK_ACROSS];
    private final float[] bz4 = new float[2 * BLOCK_ACROSS];

    private void bermCorner(int k, float x, float y, float z) {
        bx4[k] = x;
        by4[k] = y;
        bz4[k] = z;
    }


    /**
     * A face of a berm block through its corners {@code f}, turned away from
     * the block's middle {@code (mx, my, mz)}: lit by its slope as heaped
     * snow ({@link SnowField#heaped}), only {@code open} of that where little
     * light reaches, and at least {@code least}; none if it is turned from
     * the eye.
     */
    private void blockFace(Canvas canvas, int[] f, float mx, float my, float mz, int lit, int shade, float open,
            float least) {
        // its normal (Newell's, which holds for a face whose corners are not quite in a plane) and its middle
        float nx = 0F;
        float ny = 0F;
        float nz = 0F;
        float px = 0F;
        float py = 0F;
        float pz = 0F;
        for (int k = 0; k < f.length; k++) {
            int a = f[k];
            int b = f[(k + 1) % f.length];
            nx += (by4[a] - by4[b]) * (bz4[a] + bz4[b]);
            ny += (bz4[a] - bz4[b]) * (bx4[a] + bx4[b]);
            nz += (bx4[a] - bx4[b]) * (by4[a] + by4[b]);
            px += bx4[a] / f.length;
            py += by4[a] / f.length;
            pz += bz4[a] / f.length;
        }
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-6F) {
            return;
        }
        if ((px - mx) * nx + (py - my) * ny + (pz - mz) * nz < 0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if ((eyeX - px) * nx + (eyeY - py) * ny + (eyeZ - pz) * nz <= 0F) {
            drawnBack++;
            return;
        }
        float facing = Math.max(least,
                SnowField.heaped(SnowField.facingOut(nx / len, -ny / len, nz / len), -ny / len) * open);
        canvas.color(field.show(canvas, Rgb.mix(shade, lit, facing), px, py, pz));
        for (int k = 0; k < f.length; k++) {
            cx[k] = bx4[f[k]];
            cy[k] = by4[f[k]];
            cz[k] = bz4[f[k]];
        }
        eye.world(canvas, cx, cy, cz, f.length);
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
        canvas.color(field.show(canvas, Rgb.mix(shade, lit, facing), x0, y0, z0));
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
        canvas.color(field.show(canvas, Rgb.mix(shade, lit, facing), x0, y0, z0));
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

    /** For the checks: the channel pieces with a berm a car drove through. */
    int flattened() {
        int n = 0;
        for (int i = 0; i < RUTS; i++) {
            n += rutLive[i] && rutFlat[i] != 0 ? 1 : 0;
        }
        return n;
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
        canvas.color(field.show(canvas, LIT, pose[at], pose[at + 1], pose[at + 2]));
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
        mound(canvas, car, x, y, z, rx, rz, h, ex, up, ez, seed, vx, vy, vz, LIT, SHADE);
    }

    /** As {@link #mound(Canvas, int, float, float, float, float, float, float, float, float, float, int, float, float, float)}, lit from {@code shade} to {@code lit}. */
    void mound(Canvas canvas, int car, float x, float y, float z, float rx, float rz, float h, float ex,
            float up, float ez, int seed, float vx, float vy, float vz, int lit, int shade) {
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
            float light = 0.5F + 0.5F * (nx * 0.6F - nz * 0.8F);
            // the lower side: a steep band; outward normal (nx * 0.7 h, 0.45 r, nz * 0.7 h) or so
            float r = (rx + rz) / 2F;
            float mx = nx * rx * 0.78F;
            float mz = nz * rz * 0.78F;
            if ((ex - mx) * nx * 0.7F * h + (up - 0.35F * h) * 0.45F * r + (ez - mz) * nz * 0.7F * h > 0F) {
                corner(0, x + c0 * rx, y, z + s0 * rz);
                corner(1, x + c1 * rx, y, z + s1 * rz);
                corner(2, x + c1 * rx * 0.55F, y - h * 0.7F, z + s1 * rz * 0.55F);
                corner(3, x + c0 * rx * 0.55F, y - h * 0.7F, z + s0 * rz * 0.55F);
                canvas.color(field.show(canvas, Rgb.mix(shade, lit, 0.15F + 0.6F * light), fogX, fogY, fogZ));
                emit(canvas, car, 4, vx, vy, vz);
            }
            // the top: a shallow triangle to the peak; outward normal (nx * 0.3 h, 0.55 r, nz * 0.3 h) or so
            mx = nx * rx * 0.3F;
            mz = nz * rz * 0.3F;
            if ((ex - mx) * nx * 0.3F * h + (up - 0.85F * h) * 0.55F * r + (ez - mz) * nz * 0.3F * h > 0F) {
                corner(0, x + c0 * rx * 0.55F, y - h * 0.7F, z + s0 * rz * 0.55F);
                corner(1, x + c1 * rx * 0.55F, y - h * 0.7F, z + s1 * rz * 0.55F);
                corner(2, x, y - h, z);
                canvas.color(field.show(canvas, Rgb.mix(shade, lit, 0.55F + 0.45F * light), fogX, fogY, fogZ));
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
