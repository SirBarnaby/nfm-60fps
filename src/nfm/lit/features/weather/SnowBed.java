package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import java.util.HashSet;
import java.util.Set;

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
 * <li>A car's shape pressed into it: where a car lands, comes to rest on
 * its side or roof, is wasted, or stood a while as the snow fell around
 * it, its own outline stays as a hollow with walls.
 * <li>Drifts: low ridges the wind has blown up, all over the map, on the
 * road and far off it, higher as the bed deepens. A car through one
 * flattens it; the snowfall builds it up again.
 * <li>The snow about a car: its wheels stand in the bed, snow banked
 * around each, and a car whose floor is lower than the bed is deep pushes
 * a wave of snow ahead of its nose.
 * <li>Spindrift: streamers of loose snow the wind drives low over the
 * bed, more of them in a gust.
 * </ul>
 * The trails and the channel a body cuts are {@link Snow}'s.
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

    /* ---------------------------------------------------------- imprints */

    static final int IMPRINTS = 192;
    /** Corners of a car's outline. */
    static final int CORNERS = 12;
    private static final float GROUND = 250F;

    private final boolean[] printLive = new boolean[IMPRINTS];
    int imprints;

    /* ------------------------------------------------------------ drifts */

    /** One drift, or none, in every square of this size all over the map. */
    static final float CELL = 900F;
    /** Farther than this from the eye a drift is not drawn; at most this many in a frame. */
    static final float DRIFTS_SEEN = 4300F;
    static final int DRIFTS = 96;
    /** A drift's height at the snow's cap, units, and the ticks of snowfall that build a flattened one up again. */
    static final float DRIFT_HIGH = 18F;
    static final int REGROWS = 19 * 45;
    private static final int FLAT = 256;
    private static final int DEEP_SHADE = 0x93a2ba;

    private final Set<Long> blocked = new HashSet<>();
    private final long[] flatKey = new long[FLAT];
    private final int[] flatTick = new int[FLAT];
    private int flats;
    /** Drifts cars have flattened since the race started. */
    int flattened;

    /* the drifts of the frame being drawn */
    private final float[] dX = new float[DRIFTS];
    private final float[] dZ = new float[DRIFTS];
    private final float[] dAX = new float[DRIFTS];
    private final float[] dAZ = new float[DRIFTS];
    private final float[] dLong = new float[DRIFTS];
    private final float[] dWide = new float[DRIFTS];
    private final float[] dHigh = new float[DRIFTS];
    private int queuedDrifts;

    /* --------------------------------------------------------- spindrift */

    private static final int STREAMERS = 150;
    private static final float STREAM_SIDE = 4200F;
    private static final float STREAM_MIDDLE = 1300F;
    private static final float STREAM_FAR = 3000F;

    /* ----------------------------------------------------------- the cars */

    /** Nearer than this to the eye the snow about a car's wheels and nose is drawn. */
    static final float ABOUT_CARS = 3000F;
    /** Items per car: one for each wheel, one for the wave at its nose. */
    static final int PER_CAR = 8;
    private static final int NOSE = 4;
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
    private int[] stood = new int[0];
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
    private float[] wheelX = new float[0];
    private float[] wheelY = new float[0];
    private float[] wheelZ = new float[0];

    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];
    private final float[] p = new float[3];
    private final float[] cx = new float[CORNERS];
    private final float[] cy = new float[CORNERS];
    private final float[] cz = new float[CORNERS];
    private final float[] mx = new float[4];
    private final float[] my = new float[4];
    private final float[] mz = new float[4];
    private final float[] px = new float[16];
    private final float[] py = new float[16];
    private final float[] pz = new float[16];
    private final float[] hx = new float[16];
    private final float[] hz = new float[16];
    /* four corners of an imprint's floor cut out of the bed */
    private final float[] qx = new float[4];
    private final float[] qz = new float[4];

    int drawnDrifts;
    int drawnFaces;
    int drawnNoses;
    int drawnStreamers;
    /** For the checks: how much snow the streamers drawn in the last frame show blown off the bed (each one's share seen, added up). */
    float blownOff;
    /* a streamer's way, as the wind blew when it rose */
    private final float[] streamWay = new float[2];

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
        queuedDrifts = 0;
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
        block(r);
        place(r);
    }

    void stop() {
        cars = 0;
        imprints = 0;
        queuedDrifts = 0;
        java.util.Arrays.fill(printLive, false);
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
            if (snow.marks(r, c)) {
                car(r, c, dice);
            }
            lastAir[c] = r.airTicks[c];
        }
        place(r);
    }

    private void car(RaceView r, int c, Dice dice) {
        float speed = r.groundSpeed(c);
        // a hard landing throws lumps about (the body presses its shape: SnowPress)
        if (r.grounded[c] && lastAir[c] >= Snow.HARD_LANDING) {
            for (int k = 0; k < 3; k++) {
                Weather.lump(r.x[c] + dice.between(-60F, 60F), Snow.groundUnder(r, c) - 8F,
                        r.z[c] + dice.between(-60F, 60F), r.vx[c] * 0.4F + dice.between(-7F, 7F),
                        -dice.between(5F, 11F), r.vz[c] * 0.4F + dice.between(-7F, 7F), dice.between(8F, 14F));
            }
        }
        if (r.grounded[c] && speed > 3F) {
            through(r, c, dice);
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
            float cut = deep - snow.clearance(c);
            float speed = r.groundSpeed(c);
            plough[c] = touching >= 2 && cut > 1F && speed > 4F ? cut * Math.min(1F, speed / 20F) : 0F;
        }
    }

    /* ------------------------------------------------------------ drifts */

    private static long key(int ix, int iz) {
        return (long) ix << 32 ^ iz & 0xffffffffL;
    }

    /** The drift in square {@code (ix, iz)} into {@code out}: its middle x and z, half its length and width, its share of the full height, its turn from the wind; false if the square has none. */
    static boolean drift(int ix, int iz, float[] out) {
        if (Fall.hash(ix, iz, 21) > 0.72F) {
            return false;
        }
        out[0] = (ix + 0.2F + 0.6F * Fall.hash(ix, iz, 22)) * CELL;
        out[1] = (iz + 0.2F + 0.6F * Fall.hash(ix, iz, 23)) * CELL;
        out[2] = 120F + 130F * Fall.hash(ix, iz, 24);
        out[3] = 62F + 50F * Fall.hash(ix, iz, 25);
        out[4] = 0.55F + 0.45F * Fall.hash(ix, iz, 26);
        out[5] = (Fall.hash(ix, iz, 27) - 0.5F) * 0.7F;
        return true;
    }

    private final float[] d = new float[6];

    /** The squares whose drift would lie in or against one of the stage's pieces: no drift there. */
    private void block(RaceView r) {
        blocked.clear();
        float room = 340F;
        for (int i = 0; i < r.pieces; i++) {
            if (r.pieceXY[i] == 0 && r.pieceZY[i] == 0 && r.pieceY[i] == GROUND) {
                continue; // level with the ground: the bed lies over it
            }
            float x0 = r.pieceX[i] - r.pieceRadX[i] - room;
            float x1 = r.pieceX[i] + r.pieceRadX[i] + room;
            float z0 = r.pieceZ[i] - r.pieceRadZ[i] - room;
            float z1 = r.pieceZ[i] + r.pieceRadZ[i] + room;
            int ix1 = (int) Math.floor(x1 / CELL);
            int iz1 = (int) Math.floor(z1 / CELL);
            for (int ix = (int) Math.floor(x0 / CELL); ix <= ix1; ix++) {
                for (int iz = (int) Math.floor(z0 / CELL); iz <= iz1; iz++) {
                    if (drift(ix, iz, d) && d[0] > x0 && d[0] < x1 && d[1] > z0 && d[1] < z1) {
                        blocked.add(key(ix, iz));
                    }
                }
            }
        }
    }

    /** How much of its height the drift in square {@code key} has now: 0 just flattened, back to 1 as the snow builds it up. */
    private float grown(long key) {
        for (int n = flats - 1; n >= Math.max(0, flats - FLAT); n--) {
            if (flatKey[n % FLAT] == key) {
                return Math.min(1F, (tick - flatTick[n % FLAT]) / (float) REGROWS);
            }
        }
        return 1F;
    }

    /** How high a drift of {@code share} of the full height stands in a bed {@code deepNow} units deep. */
    static float driftHigh(float share, float deepNow) {
        return DRIFT_HIGH * share * (0.3F + 0.7F * (deepNow - THIN) / DEEPENS);
    }

    /** Car {@code c} drives on: the drift in its square, if it is on it, is flattened. */
    private void through(RaceView r, int c, Dice dice) {
        int ix = (int) Math.floor(r.x[c] / CELL);
        int iz = (int) Math.floor(r.z[c] / CELL);
        long key = key(ix, iz);
        if (!drift(ix, iz, d) || blocked.contains(key)) {
            return;
        }
        float turn = lying(d);
        float ax = (float) Math.cos(turn);
        float az = (float) Math.sin(turn);
        float dx = r.x[c] - d[0];
        float dz = r.z[c] - d[1];
        float along = dx * ax + dz * az;
        float across = -dx * az + dz * ax;
        if (Math.abs(along) > d[2] + 70F || Math.abs(across) > d[3] + halfWide[c] + 30F) {
            return;
        }
        float had = grown(key);
        if (had < 0.25F) {
            return;
        }
        flatKey[flats % FLAT] = key;
        flatTick[flats % FLAT] = tick;
        flats++;
        flattened++;
        // it bursts: powder, and lumps thrown the way the car goes
        float high = driftHigh(d[4], deep) * had;
        float y = Snow.groundUnder(r, c);
        for (int k = 0; k < 6; k++) {
            float at = dice.between(-0.7F, 0.7F) * d[2];
            float x = d[0] + ax * at;
            float z = d[1] + az * at;
            snow.powder(x, y - high * 0.5F, z, r.vx[c] * 0.4F + dice.between(-4F, 4F), -dice.between(2F, 6F),
                    r.vz[c] * 0.4F + dice.between(-4F, 4F), 14F, 50F + high, 0.3F);
            if (k < 4 && high > 5F) {
                Weather.lump(r.x[c] + dice.between(-40F, 40F), y - high * 0.6F, r.z[c] + dice.between(-40F, 40F),
                        r.vx[c] * 0.6F + dice.between(-6F, 6F), -dice.between(4F, 10F),
                        r.vz[c] * 0.6F + dice.between(-6F, 6F), dice.between(8F, 15F));
            }
        }
        // a soft thump only when it is hit hard (the owner, 2026-12-02): a fast car squarely through a full drift
        if (high > 5F) {
            snow.thump(r, c, into(r.vx[c], r.vz[c], d), 0.2F + 0.012F * high);
        }
    }

    /** Which way drift {@code d} (as {@link #drift} gives it) lies along its length, radians from the x axis. */
    float lying(float[] d) {
        return (float) Math.atan2(windZ, windX) + d[5];
    }

    /** How fast a car moving {@code vx, vz} runs into drift {@code d}: across its length. */
    float into(float vx, float vz, float[] d) {
        float turn = lying(d);
        return Math.abs(-vx * (float) Math.sin(turn) + vz * (float) Math.cos(turn));
    }

    /* ------------------------------------------------------------ drawing */

    /**
     * Queues the bed: the imprints and the spindrift as one ground item
     * ({@code groundItem}), the drifts by distance (from {@code driftBase}),
     * and about each car near the eye the snow at its wheels and nose (from
     * {@code wheelBase}, {@link #PER_CAR} a car): behind the car what is on
     * its far side, over it what is on the near side.
     */
    void queue(DrawQueue queue, int groundItem, int driftBase, int wheelBase) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        queue.look(look);
        drawnDrifts = 0;
        drawnFaces = 0;
        drawnNoses = 0;
        drawnStreamers = 0;
        blownOff = 0F;
        queuedDrifts = 0;
        if (cars == 0) {
            return;
        }
        queue.ground(groundItem);
        float windTurn = (float) Math.atan2(windZ, windX);
        float slope = 0.72F * queue.aspect() * 1.25F;
        int ix1 = (int) Math.floor((eyeX + DRIFTS_SEEN) / CELL);
        int iz1 = (int) Math.floor((eyeZ + DRIFTS_SEEN) / CELL);
        for (int ix = (int) Math.floor((eyeX - DRIFTS_SEEN) / CELL); ix <= ix1 && queuedDrifts < DRIFTS; ix++) {
            for (int iz = (int) Math.floor((eyeZ - DRIFTS_SEEN) / CELL); iz <= iz1 && queuedDrifts < DRIFTS; iz++) {
                if (!drift(ix, iz, d)) {
                    continue;
                }
                float rx = d[0] - eyeX;
                float rz = d[1] - eyeZ;
                float far = rx * rx + rz * rz;
                float ahead = rx * look[0] + rz * look[2];
                if (far > DRIFTS_SEEN * DRIFTS_SEEN || ahead < -d[2]
                        || Math.abs(rx * look[3] + rz * look[5]) > Math.max(0F, ahead) * slope + d[2] + 100F) {
                    continue;
                }
                long key = key(ix, iz);
                if (blocked.contains(key) || Craters.SEEN.near(d[0], d[1], d[2]) || snow.field.overBump(d[0], d[1])) {
                    continue; // a stage's piece in the way, a crater blown where it lay, or the snow over a hump
                }
                float high = driftHigh(d[4], deep) * grown(key);
                if (high < 2.5F) {
                    continue;
                }
                int i = queuedDrifts++;
                dX[i] = d[0];
                dZ[i] = d[1];
                dAX[i] = (float) Math.cos(windTurn + d[5]);
                dAZ[i] = (float) Math.sin(windTurn + d[5]);
                dLong[i] = d[2];
                dWide[i] = d[3];
                dHigh[i] = high;
                // pulled a little towards the eye, so the road under it is drawn first
                queue.at(eyeX + rx * 0.97F, eyeY + (GROUND - SnowField.level(deep) - eyeY) * 0.97F, eyeZ + rz * 0.97F,
                        driftBase + i);
            }
        }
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
                        wheelBase + c * PER_CAR + NOSE);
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
     * Streamers of loose snow driven low over the bed with the wind: each
     * a thin winding strip that runs a few seconds and fades, where and
     * when from the tick alone; in a lull few, in a gust many, each running
     * the way the wind blew when it rose ({@link Gusts}: what is heard is
     * what is seen).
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
        float y = GROUND - SnowField.level(deep) - 0.8F;
        for (int s = 0; s < STREAMERS; s++) {
            int period = 50 + s % 37;
            int since = tick + s * 13;
            int age = since % period;
            int round = since / period;
            float pace = 22F + 16F * Fall.hash(s, round, 33);
            gusts.way(tick - age, windX, windZ, streamWay);
            float wayX = streamWay[0];
            float wayZ = streamWay[1];
            float x = midX + wrap(Fall.hash(s, round, 31) * STREAM_SIDE + wayX * pace * age - mod(midX), STREAM_SIDE);
            float z = midZ + wrap(Fall.hash(s, round, 32) * STREAM_SIDE + wayZ * pace * age - mod(midZ), STREAM_SIDE);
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
            float length = 150F + 260F * Fall.hash(s, round, 34);
            float wide = (3.5F + 5F * Fall.hash(s, round, 35)) * (1F + far / 700F);
            canvas.color(snow.field.show(canvas, Snow.LIT, x, y, z));
            canvas.dither(0.3F * shows);
            // three stretches, winding a little from side to side
            float phase = s * 1.7F + tick * 0.21F;
            for (int k = 0; k < 3; k++) {
                float a0 = length * (k / 3F - 0.5F);
                float a1 = length * ((k + 1) / 3F - 0.5F);
                float s0 = (float) Math.sin(phase + k * 1.3F) * 16F;
                float s1 = (float) Math.sin(phase + (k + 1) * 1.3F) * 16F;
                float w0 = wide * (k == 0 ? 0.3F : 1F);
                float w1 = wide * (k == 2 ? 0.3F : 1F);
                streamer(0, x, z, wayX, wayZ, a0, s0 - w0, y);
                streamer(1, x, z, wayX, wayZ, a0, s0 + w0, y);
                streamer(2, x, z, wayX, wayZ, a1, s1 + w1, y);
                streamer(3, x, z, wayX, wayZ, a1, s1 - w1, y);
                canvas.moving(mx, my, mz, wayX * pace, 0F, wayZ * pace, 4);
            }
            drawnStreamers++;
            blownOff += shows;
        }
    }

    private void streamer(int k, float x, float z, float wayX, float wayZ, float along, float across, float y) {
        mx[k] = x + wayX * along - wayZ * across;
        my[k] = y;
        mz[k] = z + wayZ * along + wayX * across;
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
    void drawDrift(Canvas canvas, int i) {
        if (i < 0 || i >= queuedDrifts) {
            return;
        }
        onBed = true; // its feet and crest on the waves of the bed under them, not floating over a trough
        ridge(canvas, dX[i], GROUND - SnowField.level(deep), dZ[i], dAX[i], dAZ[i], dLong[i], dWide[i], dHigh[i], 0F,
                0F);
        onBed = false;
        drawnDrifts++;
    }

    /** Draws item {@code item} of a car's: the snow banked about one of its wheels, or the wave at its nose. */
    void drawAbout(Canvas canvas, int item) {
        int c = item / PER_CAR;
        int k = item % PER_CAR;
        if (c < 0 || c >= cars) {
            return;
        }
        if (k == NOSE && plough[c] > PLOUGHS) {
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
     * A ridge of snow: its middle at {@code (x, y, z)} on the ground, its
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

    /** The ridge being drawn stands on the bed's top under each of its points (a drift), not at one height. */
    private boolean onBed;

    private void point(int k, float x, float y, float z, float ax, float az, float nx, float nz, float along,
            float across, float up) {
        px[k] = x + ax * along + nx * across;
        pz[k] = z + az * along + nz * across;
        py[k] = (onBed ? GROUND - snow.field.height(px[k], pz[k]) : y) - up;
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
        // the bed's own colour where it lies level; whiter turned to the light, in shade turned from it
        float bright = Math.max(0F, Math.min(1F, 0.6F + 1.5F * (nx * Snow.LIGHT_X + nz * Snow.LIGHT_Z) / len));
        int base = Rgb.mix(snow.groundRgb, Snow.LIT, 0.35F);
        int rgb = bright >= 0.6F ? Rgb.mix(base, 0xffffff, (bright - 0.6F) / 0.4F * 0.85F)
                : Rgb.mix(base, DEEP_SHADE, (0.6F - bright) / 0.6F * 0.75F);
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
