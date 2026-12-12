package nfm.lit.features.weather;

import nfm.lit.features.Rgb;

import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.CarShape;
import nfm.lit.features.Dice;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;
import nfm.lit.features.Weather;

/**
 * The snow as a bed over the whole map (weather, "Snow is a bed over the
 * whole map"): it lies everywhere, a few units deep at the start and
 * deeper as the race goes on, and the cars change it. Looks only.
 * <ul>
 * <li>Drifts: the bed's own ({@link SnowField#top}). A car that runs into a
 * crest breaks it: a burst of powder and lumps, a thump if it hit it hard,
 * and the snow it pressed fills in with the snowfall ({@link SnowPress}).
 * <li>The snow at a car's nose: a car whose floor is lower than the bed is
 * deep pushes a wave of snow ahead of it.
 * <li>Spindrift: streamers of loose snow the wind drives low over the
 * bed, more of them in a gust.
 * </ul>
 * What the wheels and bodies press into it is {@link SnowPress}'s.
 */
final class SnowBed {

    /**
     * How deep the bed is, units (60 to a metre): {@code THIN} and as much of {@code DEEPENS} as the snow's
     * depth, its top on the whole about 28 cm up when a race starts and 36 cm at its cap, the crests 40 cm (the owner,
     * 2026-12-01: "accumulate during the race"; 2026-12-03, picked "Deep like the picture", which lifted the
     * cap of about ten centimetres).
     */
    static final float THIN = 14F;
    static final float DEEPENS = 10F;

    /** The bed's depth in units for the snow's depth 0 to 1. */
    static float deep(float depth) {
        return THIN + DEEPENS * Math.max(0F, Math.min(1F, depth));
    }

    /** Corners of a shape drawn at once. */
    static final int CORNERS = 12;
    private static final float GROUND = 250F;

    /* ------------------------------------------------------------ drifts */

    /**
     * A car runs into a drift where it comes within {@link #CREST_ZONE} of the drift's way across of its crest
     * and the crest stands at least {@link #HITS} over the car's floor; a crest is broken in pieces
     * {@link #DRIFT_PIECE} long, each heard once until the snowfall has built it up again ({@link #REGROWS}).
     */
    static final float CREST_ZONE = 0.12F;
    static final float HITS = 6F;
    static final float DRIFT_PIECE = 300F;
    static final int REGROWS = 19 * 45;
    /** Drifts broken kept, the latest: every car breaks them, so enough for seven cars' 45 seconds. */
    private static final int FLAT = 512;

    private final long[] flatKey = new long[FLAT];
    private final int[] flatTick = new int[FLAT];
    private int flats;
    /** Drifts cars have broken since the race started. */
    int flattened;

    /* --------------------------------------------------------- spindrift */

    private static final int STREAMERS = 150;
    /** A streamer's shards: this many, and this many more in a full gust; each leaves the crest this many ticks after the one before. */
    static final int SHARDS_LEAST = 2;
    static final int SHARDS_MORE = 5;
    static final float SHARD_GAP = 3F;
    /** They fly this far to either side of the streamer's line, hop this high off the crest, the hop dying over this far. */
    static final float SHARD_SPREAD = 26F;
    static final float SHARD_HOP = 10F;
    static final float SHARD_HOP_LONG = 140F;
    /** A shard is about this big (half to one and a half times), a small speck as concept B's, none nearer the eye than {@link #SHARD_NEAR}. */
    static final float SHARD_SIZE = 4F;
    static final float SHARD_NEAR = 160F;
    private static final float STREAM_SIDE = 4200F;
    private static final float STREAM_MIDDLE = 1300F;
    private static final float STREAM_FAR = 3000F;

    /* ----------------------------------------------------------- the cars */

    /** Nearer than this to the eye the wave at a car's nose is drawn. */
    static final float ABOUT_CARS = 3000F;
    /** A car cutting more than this into the bed, units (by its speed), pushes a wave of snow at its nose. */
    private static final float PLOUGHS = 0.5F;

    private final Snow snow;
    private int cars;
    private float deep = THIN;
    private int tick;
    private float windX = 1F;
    private float windZ;
    private Gusts gusts;
    private int[] lastAir = new int[0];
    /* each car after the last tick, for what is drawn about it */
    private float[] carX = new float[0];
    private float[] carY = new float[0];
    private float[] carZ = new float[0];
    private float[] carVX = new float[0];
    private float[] carVZ = new float[0];
    private float[] headX = new float[0];
    private float[] headZ = new float[0];
    private float[] halfWide = new float[0];
    private float[] noseZ = new float[0];
    private float[] tailZ = new float[0];
    /** How deep the car's body cuts into the bed while it ploughs, units; 0 while it does not. */
    float[] plough = new float[0];

    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];
    private final float[] cx = new float[CORNERS];
    private final float[] cy = new float[CORNERS];
    private final float[] cz = new float[CORNERS];
    private final float[] mx = new float[4];
    private final float[] my = new float[4];
    private final float[] mz = new float[4];
    private final float[] px = new float[16];
    private final float[] py = new float[16];
    private final float[] pz = new float[16];

    int drawnFaces;
    int drawnNoses;
    int drawnStreamers;
    /** Shards drawn in the last frame. */
    int drawnShards;
    /** For the checks: how much snow the streamers drawn in the last frame show blown off the bed (each one's share seen, added up). */
    float blownOff;
    /* a streamer's way, as the wind blew when it rose, and the drift it rose from ({@link SnowField#ridgeAt}) */
    private final float[] streamWay = new float[2];
    private final float[] ridge = new float[4];
    /* a shard's place now and a tick on */
    private final float[] at = new float[3];
    private final float[] next = new float[3];

    SnowBed(Snow snow) {
        this.snow = snow;
    }

    /** A race starts in snow: each car's outline, and where the stage's pieces leave no room for a drift. */
    void start(RaceView r, float windX, float windZ, Gusts gusts) {
        float wind = (float) Math.sqrt(windX * windX + windZ * windZ);
        this.windX = wind < 1e-3F ? 1F : windX / wind;
        this.windZ = wind < 1e-3F ? 0F : windZ / wind;
        this.gusts = gusts;
        tick = r.tick;
        cars = r.cars;
        flats = 0;
        flattened = 0;
        if (carX.length < cars) {
            lastAir = new int[cars];
            carX = new float[cars];
            carY = new float[cars];
            carZ = new float[cars];
            carVX = new float[cars];
            carVZ = new float[cars];
            headX = new float[cars];
            headZ = new float[cars];
            halfWide = new float[cars];
            noseZ = new float[cars];
            tailZ = new float[cars];
            plough = new float[cars];
        }
        for (int c = 0; c < cars; c++) {
            CarShape s = r.shape[c];
            lastAir[c] = 0;
            plough[c] = 0F;
            boolean sized = s != null && s.maxX > s.minX && s.maxZ > s.minZ;
            halfWide[c] = sized ? (s.maxX - s.minX) / 2F : 40F;
            noseZ[c] = sized ? s.maxZ : 80F;
            tailZ[c] = sized ? s.minZ : -80F;
        }
        place(r);
    }

    void stop() {
        cars = 0;
    }

    /* -------------------------------------------------------------- tick */

    /** One tick of a race in snow lying {@code deepNow} units deep. */
    void tick(RaceView r, float deepNow) {
        if (r.cars != cars) {
            return; // the snow starts over first
        }
        tick = r.tick;
        deep = deepNow;
        Dice dice = snow.dice();
        for (int c = 0; c < cars; c++) {
            car(r, c, dice, snow.seen(r, c));
            lastAir[c] = r.airTicks[c];
        }
        place(r);
    }

    /** Car {@code c} goes on; {@code seen}: near a player, so what it throws up is drawn. */
    private void car(RaceView r, int c, Dice dice, boolean seen) {
        float speed = r.groundSpeed(c);
        // a hard landing throws lumps about (the body presses its shape: SnowPress)
        if (seen && r.grounded[c] && lastAir[c] >= Snow.HARD_LANDING) {
            for (int k = 0; k < 3; k++) {
                Weather.lump(r.x[c] + dice.between(-60F, 60F), Snow.groundUnder(r, c) - 8F,
                        r.z[c] + dice.between(-60F, 60F), r.vx[c] * 0.4F + dice.between(-7F, 7F),
                        -dice.between(5F, 11F), r.vz[c] * 0.4F + dice.between(-7F, 7F), dice.between(8F, 14F));
            }
        }
        if (r.grounded[c] && speed > 3F) {
            through(r, c, dice, seen);
        }
    }

    /** True if car {@code c} lies on its side or roof on the ground. */
    static boolean lying(RaceView r, int c) {
        double roll = Math.toRadians(r.xy[c]);
        double pitch = Math.toRadians(r.zy[c]);
        return (r.capsized[c] || Math.cos(roll) * Math.cos(pitch) < Snow.LYING) && r.y[c] > GROUND - 100F
                && Math.abs(r.vy[c]) < 9F;
    }

    /** Each car's place and what stands in the bed, after the tick. */
    private void place(RaceView r) {
        for (int c = 0; c < cars; c++) {
            double yaw = Math.toRadians(r.xz[c]);
            carX[c] = r.x[c];
            carY[c] = Snow.groundUnder(r, c);
            carZ[c] = r.z[c];
            carVX[c] = r.vx[c];
            carVZ[c] = r.vz[c];
            headX[c] = (float) -Math.sin(yaw);
            headZ[c] = (float) Math.cos(yaw);
            int touching = 0;
            for (int w = 0; w < RaceView.WHEELS; w++) {
                int at = c * RaceView.WHEELS + w;
                touching += r.contact[at] && !r.onRamp[at] && !r.wasted[c] ? 1 : 0;
            }
            // the snow pushed ahead of the nose, the more where the snow stands above the car's floor
            float cut = snow.field.height(r.x[c], r.z[c]) - snow.clearance(c);
            float speed = r.groundSpeed(c);
            plough[c] = touching >= 2 && cut > 1F && speed > 4F ? cut * Math.min(1F, speed / 20F) : 0F;
        }
    }

    /* ------------------------------------------------------------ drifts */

    private static long key(int ix, int iz) {
        return CellMap.key(ix, iz);
    }

    /** How much of its height the drift piece {@code key} has now: 0 just broken, back to 1 as the snow builds it up. */
    private float grown(long key) {
        for (int n = flats - 1; n >= Math.max(0, flats - FLAT); n--) {
            if (flatKey[n % FLAT] == key) {
                return Math.min(1F, (tick - flatTick[n % FLAT]) / (float) REGROWS);
            }
        }
        return 1F;
    }

    /** Car {@code c} drives on: the crest of the drift it runs into, if it stands over its floor, is broken (bursting, if {@code seen}). */
    private void through(RaceView r, int c, Dice dice, boolean seen) {
        float x = r.x[c];
        float z = r.z[c];
        SnowField.ridgeAt(x, z, ridge);
        if (Math.abs(ridge[0] - ridge[2]) > CREST_ZONE || snow.field.road(x, z) || snow.field.overBump(x, z)) {
            return; // not at a crest, or on the road's packed snow, or over a hump of the road
        }
        float high = snow.field.bed(x, z) - snow.clearance(c);
        if (high < HITS) {
            return;
        }
        long key = key((int) ridge[1], (int) Math.floor(ridge[3] / DRIFT_PIECE));
        float had = grown(key);
        if (had < 0.25F) {
            return;
        }
        flatKey[flats % FLAT] = key;
        flatTick[flats % FLAT] = tick;
        flats++;
        flattened++;
        if (!seen) {
            return;
        }
        // it bursts: powder, and lumps thrown the way the car goes
        high = Math.min(high, 30F) * had;
        float y = Snow.groundUnder(r, c);
        for (int k = 0; k < 6; k++) {
            float at = dice.between(-1F, 1F) * halfWide[c];
            float px = x + headZ[c] * at;
            float pz = z - headX[c] * at;
            snow.powder(px, y - high * 0.5F, pz, r.vx[c] * 0.4F + dice.between(-4F, 4F), -dice.between(2F, 6F),
                    r.vz[c] * 0.4F + dice.between(-4F, 4F), 14F, 50F + high, 0.3F);
            if (k < 4 && high > 5F) {
                Weather.lump(x + dice.between(-40F, 40F), y - high * 0.6F, z + dice.between(-40F, 40F),
                        r.vx[c] * 0.6F + dice.between(-6F, 6F), -dice.between(4F, 10F),
                        r.vz[c] * 0.6F + dice.between(-6F, 6F), dice.between(8F, 15F));
            }
        }
        // a soft thump only when it is hit hard (the owner, 2026-12-02): a fast car squarely through a full drift
        snow.thump(r, c, into(r.vx[c], r.vz[c]), 0.2F + 0.012F * high);
    }

    /** How fast a car moving {@code vx, vz} runs into the drifts: across their crests, with the wind. */
    static float into(float vx, float vz) {
        return Math.abs(vx * SnowField.downwindX() + vz * SnowField.downwindZ());
    }

    /* ------------------------------------------------------------ drawing */

    /**
     * Queues the bed: the spindrift as one ground item ({@code groundItem}),
     * and the wave at the nose of each car near the eye that ploughs
     * ({@code wheelBase} and the car), among the car's own polygons.
     */
    void queue(DrawQueue queue, int groundItem, int wheelBase) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        queue.look(look);
        drawnFaces = 0;
        drawnNoses = 0;
        drawnStreamers = 0;
        drawnShards = 0;
        blownOff = 0F;
        if (cars == 0) {
            return;
        }
        queue.ground(groundItem);
        for (int c = 0; c < cars; c++) {
            float rx = carX[c] - eyeX;
            float rz = carZ[c] - eyeZ;
            float far = (float) Math.sqrt(rx * rx + rz * rz);
            if (far > ABOUT_CARS || far < 1F) {
                continue;
            }
            if (plough[c] > PLOUGHS) {
                float forwards = carVX[c] * headX[c] + carVZ[c] * headZ[c] >= 0F ? 1F : -1F;
                float reach = forwards > 0F ? noseZ[c] + 14F : tailZ[c] - 14F;
                queue.within(c, -1, carX[c] + headX[c] * reach, carY[c] - 8F, carZ[c] + headZ[c] * reach,
                        wheelBase + c);
            }
        }
    }

    private boolean near(float x, float z, float far) {
        float dx = x - eyeX;
        float dz = z - eyeZ;
        return dx * dx + dz * dz < far * far;
    }

    /** Draws the cars' shapes in the bed, and the spindrift over it. */
    void drawGround(Canvas canvas) {
        spindrift(canvas);
        canvas.dither(1F);
    }


    /**
     * Shards of snow the wind tears off the drifts' crests and drives low over the bed, as concept B's (the owner,
     * 2026-12-12: "the snow particles perhaps could be enhanced that are occurring due to the wind"; picked concept
     * B): each streamer, where and when from the tick alone, is a flight of {@link #SHARDS_LEAST} to
     * {@link #SHARDS_LEAST} + {@link #SHARDS_MORE} small triangles that leave the crest upwind of it one after
     * another and run downwind, hopping a little over the lee, for a few seconds; in a lull few streamers and
     * small flights, in a gust many and big ones, each running the way the wind blew when it rose ({@link Gusts}:
     * what is heard is what is seen).
     */
    private void spindrift(Canvas canvas) {
        if (eyeY >= GROUND - 4F || gusts == null) {
            return;
        }
        float gust = gusts.at(tick);
        float blowing = 0.12F + 0.88F * gust;
        float midX = eyeX + look[0] * STREAM_MIDDLE;
        float midZ = eyeZ + look[2] * STREAM_MIDDLE;
        float slope = 0.72F * 16F / 9F * 1.6F;
        int flight = SHARDS_LEAST + Math.round(SHARDS_MORE * gust);
        for (int s = 0; s < STREAMERS; s++) {
            int period = 50 + s % 37;
            int since = tick + s * 13;
            int age = since % period;
            int round = since / period;
            float pace = 22F + 16F * Fall.hash(s, round, 33);
            gusts.way(tick - age, windX, windZ, streamWay);
            float wayX = streamWay[0];
            float wayZ = streamWay[1];
            // where it rose: on the crest upwind of the place it was dealt
            float x = midX + wrap(Fall.hash(s, round, 31) * STREAM_SIDE - mod(midX), STREAM_SIDE);
            float z = midZ + wrap(Fall.hash(s, round, 32) * STREAM_SIDE - mod(midZ), STREAM_SIDE);
            SnowField.ridgeAt(x, z, ridge);
            float back = (ridge[0] >= ridge[2] ? ridge[0] - ridge[2] : ridge[0] + 1F - ridge[2]) * SnowField.DRIFT_GAP;
            x -= SnowField.downwindX() * back;
            z -= SnowField.downwindZ() * back;
            float rx = x - eyeX;
            float rz = z - eyeZ;
            float far = rx * look[0] + (GROUND - eyeY) * look[1] + rz * look[2];
            if (far < 90F || far > STREAM_FAR || Math.abs(rx * look[3] + rz * look[5]) > far * slope) {
                continue;
            }
            float shows = (float) Math.sin(Math.PI * (age + 0.5F) / period) * blowing * (1F - far / STREAM_FAR);
            if (shows < 0.08F) {
                continue;
            }
            float crest = snow.field.bed(x, z);
            canvas.color(snow.field.show(canvas, Snow.LIT, x, GROUND - crest, z));
            canvas.dither(Math.min(1F, 0.55F * shows + 0.2F));
            int drawn = 0;
            for (int k = 0; k < flight; k++) {
                // each leaves the crest a little after the one before, off to one side of it
                float flown = pace * (age - k * SHARD_GAP);
                if (flown < 0F) {
                    continue;
                }
                float side = (Fall.hash(s, round * 16 + k, 36) - 0.5F) * 2F * SHARD_SPREAD;
                shard(x, z, crest, wayX, wayZ, side, flown, at);
                float ahead = (at[0] - eyeX) * look[0] + (at[1] - eyeY) * look[1] + (at[2] - eyeZ) * look[2];
                if (ahead < SHARD_NEAR || ahead > STREAM_FAR
                        || Math.abs((at[0] - eyeX) * look[3] + (at[2] - eyeZ) * look[5]) > ahead * slope) {
                    continue; // flown out of the picture
                }
                shard(x, z, crest, wayX, wayZ, side, flown + pace, next);
                float size = SHARD_SIZE * (0.5F + Fall.hash(s, round * 16 + k, 37));
                float spin = 6.2831855F * Fall.hash(s, round * 16 + k, 38);
                float tilt = Fall.hash(s, round * 16 + k, 39);
                for (int c = 0; c < 3; c++) {
                    double turn = spin + c * 2.0943951F;
                    float u = size * (float) Math.cos(turn);
                    float w = size * (float) Math.sin(turn);
                    mx[c] = at[0] + u * wayX - w * (1F - tilt) * wayZ;
                    my[c] = at[1] - w * tilt;
                    mz[c] = at[2] + u * wayZ + w * (1F - tilt) * wayX;
                }
                canvas.moving(mx, my, mz, next[0] - at[0], next[1] - at[1], next[2] - at[2], 3);
                drawn++;
            }
            drawnShards += drawn;
            drawnStreamers += drawn > 0 ? 1 : 0;
            blownOff += drawn > 0 ? shows : 0F;
        }
    }

    /**
     * Where a shard that left the crest at {@code (x, z)}, {@code crest} high, flying {@code (wayX, wayZ)}, {@code
     * side} to one side of its streamer, is when it has flown {@code flown}: into {@code out} (x, y, z). A hop over
     * the lee, up off the crest and dying away, then low over the bed it flies over.
     */
    private void shard(float x, float z, float crest, float wayX, float wayZ, float side, float flown, float[] out) {
        float sx = x + wayX * flown - wayZ * side;
        float sz = z + wayZ * flown + wayX * side;
        float hop = SHARD_HOP * (float) Math.exp(-flown / SHARD_HOP_LONG);
        float under = snow.field.bed(sx, sz);
        float floor = Math.max(under, crest - flown * 0.25F);
        out[0] = sx;
        out[1] = GROUND - floor - 3F - hop;
        out[2] = sz;
    }

    private static float mod(float v) {
        float m = v % STREAM_SIDE;
        return m < 0F ? m + STREAM_SIDE : m;
    }

    private static float wrap(float v, float side) {
        float m = v % side;
        float half = side / 2F;
        return m < -half ? m + side : m >= half ? m - side : m;
    }

    /** Draws drift {@code i} of those queued for the frame. */
    /** Draws the wave of snow at car {@code c}'s nose, if it ploughs. */
    void drawAbout(Canvas canvas, int c) {
        if (c < 0 || c >= cars) {
            return;
        }
        if (plough[c] > PLOUGHS) {
            float forwards = carVX[c] * headX[c] + carVZ[c] * headZ[c] >= 0F ? 1F : -1F;
            float out = (forwards > 0F ? noseZ[c] : -tailZ[c]) + 8F;
            float x = carX[c] + headX[c] * forwards * out;
            float z = carZ[c] + headZ[c] * forwards * out;
            // across the nose: as wide as the car, higher the deeper it cuts
            ridge(canvas, x, carY[c], z, headZ[c], -headX[c], halfWide[c] * 1.05F, 14F + plough[c] * 0.9F,
                    Math.min(30F, plough[c] + 5F), carVX[c], carVZ[c]);
            drawnNoses++;
        }
    }

    /**
     * A ridge of snow: its middle at {@code (x, y, z)} on the ground (y NaN: standing on the bed), its
     * crest along {@code (ax, az)}, half its length {@code l} and width
     * {@code w}, {@code h} high; sides in three stretches to each side of the
     * crest (short ones: the game leaves out a polygon that reaches the
     * eye) and two ends running out to points. Only the faces turned to the eye are
     * drawn, each lit by the way it faces; it moves {@code (vx, 0, vz)} a
     * tick.
     */
    private void ridge(Canvas canvas, float x, float y, float z, float ax, float az, float l, float w, float h,
            float vx, float vz) {
        float nx = -az;
        float nz = ax;
        point(0, x, y, z, ax, az, nx, nz, -l, 0F, 0F);
        point(1, x, y, z, ax, az, nx, nz, l, 0F, 0F);
        // four stations along it: to each side its foot, between them its crest, highest off the middle
        for (int k = 0; k < STATIONS; k++) {
            point(2 + 3 * k, x, y, z, ax, az, nx, nz, ALONG[k] * l, WIDE[k] * w, 0F);
            point(3 + 3 * k, x, y, z, ax, az, nx, nz, ALONG[k] * l, -WIDE[k] * w, 0F);
            point(4 + 3 * k, x, y, z, ax, az, nx, nz, ALONG[k] * l, 0F, HIGH[k] * h);
        }
        for (int k = 0; k + 1 < STATIONS; k++) {
            face(canvas, 2 + 3 * k, 5 + 3 * k, 7 + 3 * k, 4 + 3 * k, vx, vz);
            face(canvas, 6 + 3 * k, 3 + 3 * k, 4 + 3 * k, 7 + 3 * k, vx, vz);
        }
        int last = 3 * (STATIONS - 1);
        face(canvas, 0, 2, 4, -1, vx, vz);
        face(canvas, 0, 4, 3, -1, vx, vz);
        face(canvas, 1, 4 + last, 2 + last, -1, vx, vz);
        face(canvas, 1, 3 + last, 4 + last, -1, vx, vz);
    }

    private static final int STATIONS = 4;
    private static final float[] ALONG = {-0.64F, -0.22F, 0.22F, 0.64F};
    private static final float[] WIDE = {0.8F, 1F, 1F, 0.76F};
    private static final float[] HIGH = {0.55F, 1F, 0.92F, 0.5F};


    private void point(int k, float x, float y, float z, float ax, float az, float nx, float nz, float along,
            float across, float up) {
        px[k] = x + ax * along + nx * across;
        pz[k] = z + az * along + nz * across;
        // on the bed: as the bed is drawn at its middle, and the waves' rise and fall from there to each point
        py[k] = y - up;
    }

    /** One face of a shape that bulges nowhere inwards, if it is turned to the eye: its corners {@code a, b, c} and {@code e} (-1 for three). */
    private void face(Canvas canvas, int a, int b, int c, int e, float vx, float vz) {
        float ux = px[b] - px[a];
        float uy = py[b] - py[a];
        float uz = pz[b] - pz[a];
        float wx = px[c] - px[a];
        float wy = py[c] - py[a];
        float wz = pz[c] - pz[a];
        float nx = uy * wz - uz * wy;
        float ny = uz * wx - ux * wz;
        float nz = ux * wy - uy * wx;
        if (ny > 0F) {
            // every face of these looks up (towards lesser y)
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if ((eyeX - px[a]) * nx + (eyeY - py[a]) * ny + (eyeZ - pz[a]) * nz <= 0F) {
            return;
        }
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-4F) {
            return;
        }
        // lit as the bed's own facets are (the same light, shades and steepening), so a drift is a swell of
        // the bed and not a white pillow laid on it
        float f = SnowField.facing(SnowField.SHOWS, px[a], GROUND - py[a], pz[a], px[b], GROUND - py[b], pz[b],
                px[c], GROUND - py[c], pz[c]);
        float far = (float) Math.sqrt((px[a] - eyeX) * (px[a] - eyeX) + (pz[a] - eyeZ) * (pz[a] - eyeZ));
        int rgb = Rgb.mix(SnowField.shade(SnowField.WHITE), SnowField.lit(SnowField.WHITE),
                SnowField.LEVEL + (f - SnowField.LEVEL) * SnowField.soft(far));
        canvas.color(snow.field.show(canvas, rgb, px[a], py[a], pz[a]));
        canvas.dither(1F);
        int n = e < 0 ? 3 : 4;
        cx[0] = px[a];
        cy[0] = py[a];
        cz[0] = pz[a];
        cx[1] = px[b];
        cy[1] = py[b];
        cz[1] = pz[b];
        cx[2] = px[c];
        cy[2] = py[c];
        cz[2] = pz[c];
        if (e >= 0) {
            cx[3] = px[e];
            cy[3] = py[e];
            cz[3] = pz[e];
        }
        if (vx != 0F || vz != 0F) {
            canvas.moving(cx, cy, cz, vx, 0F, vz, n);
        } else {
            canvas.world(cx, cy, cz, n);
        }
        drawnFaces++;
    }
}
