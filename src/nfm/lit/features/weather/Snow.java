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
 * <li>Trails: every wheel on the ground presses a rut into the snow by its
 * load, and a body lower than the snow presses it under itself
 * ({@link SnowPress}); the snow pushed aside heaps beside a rut, more to
 * the way the wheel slides; the snowfall fills them in again.
 * <li>Heaps: low mounds of snow, real shapes with sides and a top
 * ({@link #mound}). A car sliding on its side or roof pushes a growing
 * heap along and leaves it where it stops; a blast throws them. A wheel
 * through a heap flattens it.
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

    /** Ticks of snowfall that fill a trail in again ({@link SnowPress}). */
    static final int RUT_FILLS = 19 * 60;
    /** Only the cars within this of a player leave trails (their rear wheels'; a player's car all four). */
    static final float RUTS_WITHIN = 9000F;
    /** Farther than this from the eye heaps are not drawn. */
    static final float SEEN = 7000F;
    /** The light comes from this way across the ground (as the heaps are lit). */
    static final float LIGHT_X = 0.6F;
    static final float LIGHT_Z = -0.8F;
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
    /** Faster than this a car's rear wheels throw a plume of powder, units a tick, and the speed at which it is fullest. */
    static final float PLUME_FROM = 30F;
    static final float PLUME_FULL = 130F;

    /**
     * How a wheel's load is worked out, 0 (light) to 1 (all the car's
     * weight): {@code BASE_LOAD} standing; more on the outside of a corner
     * ({@code LEAN_LOAD} for each unit a tick the car turns across itself),
     * on the front under braking ({@code PITCH_LOAD} for each unit a tick it
     * slows), and on every wheel in the tick it lands ({@code LANDING_LOAD}
     * a tick in the air, at most {@code LANDING_MOST}). A tyre presses
     * {@link SnowPress#SOFT} of the snow under it the less the lighter it is.
     */
    static final float BASE_LOAD = 0.45F;
    static final float LEAN_LOAD = 0.08F;
    static final float PITCH_LOAD = 0.05F;
    static final float LANDING_LOAD = 0.04F;
    static final float LANDING_MOST = 0.55F;
    /** A wheel sliding across this fast (units a tick) slides fully: the snow it pushes goes all the more to that side. */
    static final float SLIDE_FULL = 14F;

    /* ------------------------------------------------------------- heaps */

    static final int HEAPS = 160;
    /** A heap's widest and highest, units. */
    static final float HEAP_WIDEST = 62F;
    static final float HEAP_HIGHEST = 24F;
    /** A wheel sliding sideways faster than this throws snow aside, units a tick. */
    static final float DRIFT_FROM = 4F;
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

    /** The bed's own colour as it lies on the ground now (the stage's ground under snow). */
    int groundRgb = LIT;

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
    final SnowPress press = new SnowPress(field);
    /* per wheel: whether it pressed last tick, to where, and its floor there */
    private boolean[] wheelOn = new boolean[0];
    private float[] wheelLastX = new float[0];
    private float[] wheelLastZ = new float[0];
    private float[] wheelFloor = new float[0];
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
    /** Drawn in the last frame: heaps. */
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
        java.util.Arrays.fill(heapLive, false);
        heapNext = 0;
        heaps = 0;
        seenBlasts = Weather.blasts();
        thrown = 0;
        lumps = 0;
        heard = 0;
        plumes = 0;
        cars = r.cars;
        shapes = r.shape;
        humans = Math.max(1, Math.min(r.humans, r.cars));
        if (pushed.length < cars) {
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
        }
        if (wheelOn.length < cars * RaceView.WHEELS) {
            wheelOn = new boolean[cars * RaceView.WHEELS];
            wheelLastX = new float[cars * RaceView.WHEELS];
            wheelLastZ = new float[cars * RaceView.WHEELS];
            wheelFloor = new float[cars * RaceView.WHEELS];
        }
        java.util.Arrays.fill(wheelOn, false);
        if (bodyOn.length < cars) {
            bodyOn = new boolean[cars];
            bodyX = new float[cars];
            bodyZ = new float[cars];
            profile = new float[cars][];
            profileX0 = new float[cars];
            profileBins = new int[cars];
        }
        java.util.Arrays.fill(bodyOn, false);
        press.clear();
        for (int c = 0; c < cars; c++) {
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
            profile(c, s);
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
        press.tick(tick, SnowBed.deep(deep));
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
        int touching = 0;
        boolean trails = c < humans || nearPlayer(r, c);
        // only the flat ground has the bed to press (a stage's piece above it, or a crater, has a thin layer)
        boolean presses = trails && !r.wasted[c] && (r.grounded[c] || SnowBed.lying(r, c))
                && Math.abs(groundUnder(r, c) - GROUND) < 1F && !field.overBump(r.x[c], r.z[c]);
        double yaw = Math.toRadians(r.xz[c]);
        float acrossX = (float) Math.cos(yaw);
        float acrossZ = (float) Math.sin(yaw);
        float headX = -acrossZ;
        float headZ = acrossX;
        // where the weight goes: the car's change of velocity this tick, across it (a corner) and along it (braking)
        float ax = r.vx[c] - carV[c * 3];
        float az = r.vz[c] - carV[c * 3 + 2];
        float aSide = ax * acrossX + az * acrossZ;
        float aLong = ax * headX + az * headZ;
        float landing = landed ? Math.min(LANDING_MOST, lastAir[c] * LANDING_LOAD) : 0F;
        boolean frontPressed = false;
        for (int w = 0; w < RaceView.WHEELS; w++) {
            int at = c * RaceView.WHEELS + w;
            if (!r.contact[at] || r.wasted[c]) {
                wheelOn[at] = false;
                continue;
            }
            touching++;
            float x = r.wheelX[at];
            float y = r.wheelY[at];
            float z = r.wheelZ[at];
            if (presses && !r.onRamp[at] && Math.abs(y - GROUND) < 1F && !(w < 2 && c >= humans)) {
                float side = (x - r.x[c]) * acrossX + (z - r.z[c]) * acrossZ;
                float load = BASE_LOAD + LEAN_LOAD * (side < 0F ? aSide : -aSide)
                        + PITCH_LOAD * (w < 2 ? -aLong : aLong) + landing;
                load = Math.max(0F, Math.min(1F, load));
                float bed = field.height(x, z);
                float floor = bed * SnowPress.SOFT * (1F - load);
                float x0 = wheelOn[at] ? wheelLastX[at] : x;
                float z0 = wheelOn[at] ? wheelLastZ[at] : z;
                float f0 = wheelOn[at] ? wheelFloor[at] : floor;
                // the snow it pushes aside, more to the way it slides
                float sideways = r.wheelVX[at] * acrossX + r.wheelVZ[at] * acrossZ;
                float slide = Math.min(1F, Math.abs(r.slipSide[at]) / SLIDE_FULL);
                float pushed = SnowPress.HEAP_SHARE * Math.max(0F, bed - floor);
                float out = pushed * (1F + SnowPress.SLIDE_MORE * slide);
                float in = pushed * (1F - SnowPress.SLIDE_LESS * slide);
                // pressed on to where it will be a tick on, so the rut reaches it in every frame between ticks
                press.wheel(x0, z0, x + r.wheelVX[at], z + r.wheelVZ[at], tyre[c] / 2F, f0, floor,
                        sideways >= 0F ? out : in, sideways >= 0F ? in : out, acrossX, acrossZ);
                wheelOn[at] = true;
                wheelLastX[at] = x + r.wheelVX[at];
                wheelLastZ[at] = z + r.wheelVZ[at];
                wheelFloor[at] = floor;
                frontPressed |= w < 2;
            } else {
                wheelOn[at] = false;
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
        // the body presses the snow only where it is lower than the snow: now, and a tick on
        float bedHere = field.height(r.x[c], r.z[c]);
        boolean upright = !SnowBed.lying(r, c);
        if (presses && shapes[c] != null && clearanceNow(r, c) < SnowBed.deep(depth) + 1F) {
            if (upright && profileBins[c] > 1) {
                plough(r, c);
            } else {
                body(r, c);
            }
            if (speed > 10F && dice.next() < 0.06F + 0.006F * (bedHere - clearance[c])) {
                // ploughing: now and then a lump breaks off the snow at its nose
                float side = dice.between(-1F, 1F) * halfWide[c];
                float nx = r.x[c] + r.vx[c] * 2.5F + acrossX * side;
                float nz = r.z[c] + r.vz[c] * 2.5F + acrossZ * side;
                Weather.lump(nx, GROUND - 6F, nz, r.vx[c] * 0.8F + dice.between(-4F, 4F), -dice.between(3F, 8F),
                        r.vz[c] * 0.8F + dice.between(-4F, 4F), dice.between(7F, 12F));
                puff(nx, GROUND, nz, r.vx[c] * 0.6F + dice.between(-3F, 3F), -dice.between(2F, 5F),
                        r.vz[c] * 0.6F + dice.between(-3F, 3F), 10F, 26F);
            }
        }
        if (!presses || !upright) {
            bodyOn[c] = false;
        }
        if (frontPressed && speed > 1F) {
            // the snow pressed ahead of its leading end lies under a lid until it gets there
            boolean forward = r.vx[c] * headX + r.vz[c] * headZ >= 0F;
            float reach = forward ? nose[c] : tail[c];
            float mx = r.x[c] + headX * reach;
            float mz = r.z[c] + headZ * reach;
            float half = halfWide[c] + tyre[c] * 0.5F;
            press.lid(mx - acrossX * half, mz - acrossZ * half, mx + acrossX * half, mz + acrossZ * half, r.vx[c],
                    r.vz[c]);
        }
        // its shadow on the snow it stands on: the top under its middle, no higher than its floor
        float topHere = press.top(r.x[c], r.z[c], bedHere);
        shadowOn[c] = presses ? Math.min(topHere, Math.max(0F, clearance[c] - 1F)) + SHADOW_OVER
                : bedUnder(r, c, trails) + SHADOW_OVER;
        if (touching >= 2 && trails && Math.abs(groundUnder(r, c) - GROUND) < 1F) {
            roads.through(r, c, halfWide[c], dice); // a bank it drives into breaks
        }
        if (trunk[c] >= 0F) {
            trunk[c] = Math.min(1F, trunk[c] + 1F / TRUNK_FILLS);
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

    /* a body polygon placed in the world */
    private final float[] px = new float[Canvas.MAX_CORNERS];
    private final float[] py = new float[Canvas.MAX_CORNERS];
    private final float[] pz = new float[Canvas.MAX_CORNERS];

    /** How high car {@code c}'s lowest body point stands over the ground now (as it leans). */
    private float clearanceNow(RaceView r, int c) {
        CarShape s = shapes != null && c < shapes.length ? shapes[c] : null;
        if (s == null || s.planes == 0) {
            return clearance[c];
        }
        axes(r, c);
        float lowest = -Float.MAX_VALUE;
        for (int i = 0; i < s.planes; i++) {
            for (int k = s.first[i]; s.wheel[i] < 0 && k < s.first[i] + s.count[i]; k++) {
                lowest = Math.max(lowest, axisY[0] + axisY[1] * s.x[k] + axisY[2] * s.y[k] + axisY[3] * s.z[k]);
            }
        }
        return lowest == -Float.MAX_VALUE ? clearance[c] : GROUND - lowest;
    }

    /* the car's place and axes now: world = o + x * ex + y * ey + z * ez, as x, y and z rows */
    private final float[] axisX = new float[4];
    private final float[] axisY = new float[4];
    private final float[] axisZ = new float[4];

    private void axes(RaceView r, int c) {
        r.toWorld(c, 0F, 0F, 0F, p);
        axisX[0] = p[0];
        axisY[0] = p[1];
        axisZ[0] = p[2];
        for (int a = 0; a < 3; a++) {
            r.toWorld(c, a == 0 ? 1F : 0F, a == 1 ? 1F : 0F, a == 2 ? 1F : 0F, q);
            axisX[a + 1] = q[0] - p[0];
            axisY[a + 1] = q[1] - p[1];
            axisZ[a + 1] = q[2] - p[2];
        }
    }

    /** Across each car's body, every {@link #PROFILE_STEP} units from its side: the lowest it reaches (the most y, the car's own), anywhere along it. */
    static final float PROFILE_STEP = 3F;
    private float[][] profile = new float[0][];
    private float[] profileX0 = new float[0];
    private int[] profileBins = new int[0];
    /* per car: whether its body pressed last tick, and where its middle was to be by now */
    private boolean[] bodyOn = new boolean[0];
    private float[] bodyX = new float[0];
    private float[] bodyZ = new float[0];
    /* the heights a body's lowest reaches across it this tick, over the ground */
    private float[] lowAcross = new float[0];

    /** Car {@code c}'s profile across ({@link #profile}): each polygon's corners and edges, a point every unit or two. */
    private void profile(int c, CarShape s) {
        profileBins[c] = 0;
        if (s == null || s.planes == 0 || s.maxX <= s.minX) {
            return;
        }
        int bins = 1 + (int) Math.ceil((s.maxX - s.minX) / PROFILE_STEP);
        float[] low = new float[bins];
        java.util.Arrays.fill(low, Float.NaN);
        for (int i = 0; i < s.planes; i++) {
            int n = s.count[i];
            for (int k = 0; s.wheel[i] < 0 && k < n; k++) {
                int a = s.first[i] + k;
                int b = s.first[i] + (k + 1) % n;
                int steps = 1 + (int) (Math.abs(s.x[b] - s.x[a]) / (PROFILE_STEP * 0.5F));
                for (int m = 0; m <= steps; m++) {
                    float f = m / (float) steps;
                    float x = s.x[a] + (s.x[b] - s.x[a]) * f;
                    float y = s.y[a] + (s.y[b] - s.y[a]) * f;
                    int bin = Math.round((x - s.minX) / PROFILE_STEP);
                    if (Float.isNaN(low[bin]) || y > low[bin]) {
                        low[bin] = y;
                    }
                }
            }
        }
        profile[c] = low;
        profileX0[c] = s.minX;
        profileBins[c] = bins;
    }

    /**
     * Car {@code c}, on its wheels, sweeps its body's lowest across it along
     * its way, from where its middle was to be by now to where it will be a
     * tick on ({@link #clearanceNow} worked out its axes).
     */
    private void plough(RaceView r, int c) {
        int bins = profileBins[c];
        if (lowAcross.length < bins) {
            lowAcross = new float[bins];
        }
        float[] across = lowAcross;
        float[] low = profile[c];
        for (int b = 0; b < bins; b++) {
            float lx = profileX0[c] + b * PROFILE_STEP;
            across[b] = Float.isNaN(low[b]) ? Float.NaN
                    : GROUND - (axisY[0] + axisY[1] * lx + axisY[2] * low[b]) - SnowPress.BODY_UNDER;
        }
        float rx = axisX[1];
        float rz = axisZ[1];
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        float hx = axisX[3];
        float hz = axisZ[3];
        float hl = (float) Math.sqrt(hx * hx + hz * hz);
        if (rl < 1e-3F || hl < 1e-3F) {
            return;
        }
        float x1 = r.x[c] + r.vx[c];
        float z1 = r.z[c] + r.vz[c];
        float x0 = bodyOn[c] ? bodyX[c] : r.x[c];
        float z0 = bodyOn[c] ? bodyZ[c] : r.z[c];
        press.plough(x0, z0, x1, z1, hx / hl, hz / hl, rx / rl, rz / rl, tail[c], nose[c], across,
                profileX0[c], PROFILE_STEP, bins);
        bodyOn[c] = true;
        bodyX[c] = x1;
        bodyZ[c] = z1;
    }

    /**
     * Car {@code c}'s body, not on its wheels, presses the snow: each of its
     * polygons (not its wheels') with a corner lower than the snow can stand
     * ({@link #clearanceNow} worked out its axes), as it lies.
     */
    private void body(RaceView r, int c) {
        float dx = 0F;
        float dz = 0F;
        CarShape s = shapes[c];
        float under = GROUND - SnowBed.deep(depth) * (1F + SnowPress.HEAP_MOST) - 1F;
        for (int i = 0; i < s.planes; i++) {
            if (s.wheel[i] >= 0 || s.count[i] < 3) {
                continue;
            }
            int n = Math.min(s.count[i], px.length);
            boolean low = false;
            for (int k = 0; k < n; k++) {
                int at = s.first[i] + k;
                px[k] = axisX[0] + axisX[1] * s.x[at] + axisX[2] * s.y[at] + axisX[3] * s.z[at] + dx;
                py[k] = axisY[0] + axisY[1] * s.x[at] + axisY[2] * s.y[at] + axisY[3] * s.z[at];
                pz[k] = axisZ[0] + axisZ[1] * s.x[at] + axisZ[2] * s.y[at] + axisZ[3] * s.z[at] + dz;
                low |= py[k] > under;
            }
            if (low) {
                press.body(px, py, pz, n);
            }
        }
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
        press.sweep(x, z, r);
    }

    /* ------------------------------------------------------------ drawing */

    /**
     * Queues what the snow shows: the trails and the bare ground as one
     * ground item ({@code groundItem}), each heap by its distance (from
     * {@code heapBase}), the snow on each car after the car (from
     * {@code carBase}), the puffs (from {@code puffBase}).
     */
    void queue(DrawQueue queue, int fieldItem, int roadItem, int heapBase, int carBase, int puffBase, int bedItem,
            int driftBase, int wheelBase, int bankBase) {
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

    /* ------------------------------------------------------------ holes */


    /**
     * Draws the bed's top round the eye with the snow the cars pressed near
     * it cut out of it ({@link SnowPress#holes}), then that snow: no bed
     * lies over a rut, and nothing of the bed is in front of a rut's floor
     * and walls.
     */
    void drawField(Canvas canvas) {
        field.clearHoles();
        press.holes(eye);
        field.draw(canvas, eye); // the holes stay for the frame: the road's ruts, drawn next, are not over them
        press.draw(canvas, eye);
    }

    /** How high the bed stands over ground at height {@code y}: its level on the flat ground, nothing in a crater or up on a piece. */
    float lift(float y) {
        return Math.abs(y - GROUND) < 1F ? SnowField.level(SnowBed.deep(depth)) : 0F;
    }



    /* a channel floor's points across, from wall foot to wall foot: shares of the width and how deep each lies */
    private final float[] across = new float[8];

    /** A berm block's corners across it at each end: the floor, the bevel's foot, the top's two edges, the bed outside. */
    private static final int BLOCK_ACROSS = 5;

    /* a berm's corners: across it at its first end, then at its second (a wheel's berm 4 each, a block 5) */
    private final float[] bx4 = new float[2 * BLOCK_ACROSS];
    private final float[] by4 = new float[2 * BLOCK_ACROSS];
    private final float[] bz4 = new float[2 * BLOCK_ACROSS];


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
