package nfm.lit.features.physx;

import nfm.lit.features.Rgb;
import fallk.logmaster.HLogger;
import nfm.lit.features.Canvas;
import nfm.lit.features.CarShape;
import nfm.lit.features.CarLooks;
import nfm.lit.features.Ground;
import nfm.lit.features.Strewn;
import nfm.lit.features.Dice;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Feature;
import nfm.lit.features.RaceView;
import nfm.lit.features.Weather;

/**
 * PhysX (physx, "PhysX to try out", "PhysX is only visual"): loose pieces
 * in the race that NVIDIA PhysX moves. A hard hit knocks panels off a car
 * in its colours, a wasted car and every explosion throw chunks, and in
 * snow the lumps the cars break out of the bed tumble as blocks. They fall,
 * bounce off the ground, the stage's walls, floors and ramps, come to rest,
 * and a car that drives into them shoves them away.
 * <p>
 * Only a look: it reads the race's copy after real ticks and never writes
 * the race, so a race plays the same with it on. What the pieces do need
 * not come out the same twice ("its results of identicalness are not 100%
 * important"). Where PhysX's library is missing or will not load, the
 * extra says so once in the log and does nothing.
 */
public final class PhysxFeature implements Feature {

    public static final String ID = "physx";
    /** The one instance, in the extras' list. */
    public static final PhysxFeature FEATURE = new PhysxFeature();

    /** A hit this hard knocks a panel off, and one more for every this much harder; at most this many a hit. */
    static final float HIT_FROM = 60F;
    static final float HIT_MORE = 45F;
    static final int HIT_MOST = 5;
    /** Chunks a wasted car throws, and an explosion. */
    static final int WRECK_CHUNKS = 9;
    static final int BLAST_CHUNKS = 12;
    /** Ticks a piece lies before it goes, a lump of snow, and the last ticks over which either thins out. */
    static final int LIES = 19 * 28;
    static final int SNOW_LIES = 19 * 14;
    static final int FADES = 28;
    /** A piece asleep in PhysX this long after it was thrown lies with the race's others (while the race keeps them). */
    static final int SETTLED = 19 * 2;
    /** Farther than this from the eye a piece is not drawn. */
    static final float SEEN = 7000F;
    private static final int BURNT = 0x2b2a28;
    private static final int SNOW = 0xf2f5fa;
    private static final int BODIES = PhysWorld.BODIES;

    /** Why PhysX is off for good in this run, or null. */
    private static String unavailable;

    private PhysWorld world;
    private boolean show;
    private final Dice dice = new Dice(0L, "physx");
    private int tick;
    private int next;
    /** Loose pieces lying or flying now. */
    int count;
    /** Since the race started: pieces thrown by hits, by wrecks and blasts, and lumps of snow. */
    int panels;
    int chunks;
    int snowLumps;
    private final boolean[] live = new boolean[BODIES];
    private final int[] born = new int[BODIES];
    private final int[] lasts = new int[BODIES];
    private final int[] rgb = new int[BODIES];
    private final float[] halfX = new float[BODIES];
    private final float[] halfY = new float[BODIES];
    private final float[] halfZ = new float[BODIES];
    /** Each piece's shape. */
    private final PieceShape[] shape = new PieceShape[BODIES];
    /** Chunks thrown since the race started, of any kind: every other one is a shard, the rest wedges. */
    private int thrown;
    /** Each piece's place and turn after the last tick, and after the one before. */
    private final float[] now = new float[BODIES * 7];
    private final float[] was = new float[BODIES * 7];
    /** The frame is drawn with run-ahead: the pieces are shown from where they were a tick ago (DrawQueue.ahead). */
    private boolean behind;
    private boolean[] wasted = new boolean[0];
    private int[] bodyRgb = new int[0];
    private int[] trimRgb = new int[0];
    private int seenBlasts;
    private int seenLumps;

    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] out = new float[7];
    private final float[] p = new float[3];
    private final float[] cornerX = new float[PieceShape.MOST_CORNERS];
    private final float[] cornerY = new float[PieceShape.MOST_CORNERS];
    private final float[] cornerZ = new float[PieceShape.MOST_CORNERS];
    /* the corners at the drawn tick's other end */
    private final float[] otherX = new float[PieceShape.MOST_CORNERS];
    private final float[] otherY = new float[PieceShape.MOST_CORNERS];
    private final float[] otherZ = new float[PieceShape.MOST_CORNERS];
    private final float[] cx = new float[4];
    private final float[] cy = new float[4];
    private final float[] cz = new float[4];
    /* the piece's turn over the drawn tick: about this axis, by its length in radians */
    private final float[] spin = new float[3];
    /** Faces drawn in the last frame. */
    int drawnFaces;
    /* the faces of the piece being drawn, in the order they are drawn, and how far each is turned to the eye */
    private final int[] order = new int[PieceShape.MOST_FACES];
    private final float[] facing = new float[PieceShape.MOST_FACES];

    private PhysxFeature() {
    }

    /** A PhysX extra of its own, for the checks. */
    static PhysxFeature forCheck() {
        return new PhysxFeature();
    }

    @Override
    public String id() {
        return ID;
    }

    /** True while a PhysX scene stands for the race. */
    boolean running() {
        return world != null;
    }

    /** Why PhysX could not be started in this run, or null if it could (or was never asked). */
    static String unavailable() {
        return unavailable;
    }

    PhysWorld world() {
        return world;
    }

    @Override
    public void raceStarted(RaceView race) {
        close();
        tick = race.tick;
        next = 0;
        count = 0;
        panels = 0;
        chunks = 0;
        snowLumps = 0;
        handed = 0;
        thrown = 0;
        java.util.Arrays.fill(live, false);
        dice.reset(race.seed, "physx");
        show = Boolean.getBoolean("nfm.physx.show");
        seenBlasts = Weather.blasts();
        seenLumps = Weather.lumps();
        if (wasted.length < race.cars) {
            wasted = new boolean[race.cars];
            bodyRgb = new int[race.cars];
            trimRgb = new int[race.cars];
        }
        for (int c = 0; c < race.cars; c++) {
            wasted[c] = race.wasted[c];
            colours(race, c);
        }
        if (unavailable != null) {
            return;
        }
        try {
            world = new PhysWorld(race);
            HLogger.info("[extras] physx: PhysX " + PhysWorld.version() + " runs the loose pieces: " + race.cars
                    + " cars and " + world.pieces + " of the stage's " + race.pieces + " pieces stand in its scene");
        } catch (Throwable e) { // the library or its natives missing: the game goes on without
            unavailable = String.valueOf(e);
            world = null;
            HLogger.info("[extras] physx: PhysX could not be started, so this extra does nothing: " + e);
        }
    }

    /** Car {@code c}'s two colours: the one most of its panels have, and the next. */
    private void colours(RaceView race, int c) {
        bodyRgb[c] = 0x8a8f96;
        trimRgb[c] = 0x4a4d52;
        var s = race.shape[c];
        if (s == null) {
            return;
        }
        int best = 0;
        int second = 0;
        for (int i = 0; i < s.planes && i < 60; i++) {
            if (s.glass[i] || s.wheel[i] >= 0 || s.light[i] != 0) {
                continue;
            }
            int same = 0;
            for (int j = 0; j < s.planes && j < 60; j++) {
                same += s.rgb[j] == s.rgb[i] && !s.glass[j] && s.wheel[j] < 0 ? 1 : 0;
            }
            if (same > best) {
                if (bodyRgb[c] != s.rgb[i]) {
                    second = best;
                    trimRgb[c] = bodyRgb[c];
                }
                best = same;
                bodyRgb[c] = s.rgb[i];
            } else if (same > second && s.rgb[i] != bodyRgb[c]) {
                second = same;
                trimRgb[c] = s.rgb[i];
            }
        }
    }

    @Override
    public void afterTick(RaceView race) {
        if (world == null) {
            return;
        }
        tick = race.tick;
        try {
            hits(race);
            if (show && tick % 38 == 5 && race.cars > 0) {
                shown(race);
            }
            wrecks(race);
            blasts(race);
            lumps();
            for (int i = 0; i < BODIES; i++) {
                if (live[i] && (tick - born[i] >= lasts[i] || kept() && tick - born[i] >= SETTLED && world.resting(i))) {
                    keep(i);
                    world.drop(i);
                    live[i] = false;
                    count--;
                }
            }
            System.arraycopy(now, 0, was, 0, now.length);
            world.step(race);
            for (int i = 0; i < BODIES; i++) {
                if (live[i] && world.pose(i, out)) {
                    System.arraycopy(out, 0, now, i * 7, 7);
                }
            }
        } catch (Throwable e) {
            unavailable = String.valueOf(e);
            HLogger.info("[extras] physx: PhysX stopped, so this extra does nothing more: " + e);
            world = null;
        }
    }

    /** Each hard hit knocks panels off the corner hit, in the car's colours. */
    private void hits(RaceView race) {
        for (int h = 0; h < race.hits; h++) {
            int c = race.hitCar[h];
            float force = Math.abs(race.hitForce[h]);
            if (c < 0 || c >= race.cars || c >= bodyRgb.length || force < HIT_FROM) {
                continue;
            }
            int n = Math.min(HIT_MOST, 1 + (int) ((force - HIT_FROM) / HIT_MORE));
            int w = Math.max(0, Math.min(RaceView.WHEELS - 1, race.hitWheel[h]));
            int at = c * RaceView.WHEELS + w;
            race.toWorld(c, race.keyX[at], -18F, race.keyZ[at], p);
            float ox = p[0] - race.x[c];
            float oz = p[2] - race.z[c];
            float o = (float) Math.sqrt(ox * ox + oz * oz) + 1F;
            for (int k = 0; k < n; k++) {
                float out = dice.between(3F, 9F);
                // from just outside the corner: PhysX has the car as a box, and a piece born in it would end on its roof
                float clear = dice.between(38F, 52F);
                piece(p[0] + ox / o * clear + dice.between(-6F, 6F), p[1] - dice.between(0F, 20F),
                        p[2] + oz / o * clear + dice.between(-6F, 6F),
                        dice.between(11F, 30F), dice.between(1.6F, 3.2F), dice.between(8F, 20F),
                        race.vx[c] * 0.7F + ox / o * out + dice.between(-2F, 2F), -dice.between(4F, 12F),
                        race.vz[c] * 0.7F + oz / o * out + dice.between(-2F, 2F),
                        dice.next() < 0.7F ? bodyRgb[c] : trimRgb[c], LIES, false);
                panels++;
            }
        }
    }

    /** For a screenshot ({@code -Dnfm.physx.show=true}): panels and chunks thrown up ahead of the player's car. */
    private void shown(RaceView race) {
        race.toWorld(0, 0F, -30F, 420F, p);
        float x = p[0];
        float y = p[1];
        float z = p[2];
        for (int k = 0; k < 7; k++) {
            boolean panel = k < 4;
            piece(x + dice.between(-90F, 90F), y - dice.between(0F, 40F), z + dice.between(-60F, 60F),
                    dice.between(11F, panel ? 30F : 17F), panel ? dice.between(1.6F, 3.2F) : dice.between(8F, 15F),
                    dice.between(8F, 19F), race.vx[0] * 0.8F + dice.between(-3F, 3F), -dice.between(5F, 14F),
                    race.vz[0] * 0.8F + dice.between(-3F, 3F),
                    k == 5 ? BURNT : k % 2 == 0 ? bodyRgb[0] : trimRgb[0], LIES, false);
        }
    }

    /** A car wasted this tick throws chunks of itself, some burnt. */
    private void wrecks(RaceView race) {
        for (int c = 0; c < race.cars && c < wasted.length; c++) {
            if (race.wasted[c] && !wasted[c]) {
                CarShape s = race.shape[c];
                boolean sized = s != null && s.maxX > s.minX && s.maxZ > s.minZ;
                float wide = sized ? (s.maxX - s.minX) / 2F : 40F;
                float len = sized ? (s.maxZ - s.minZ) / 2F : 80F;
                for (int k = 0; k < WRECK_CHUNKS; k++) {
                    double way = dice.between(0F, 6.2832F);
                    float out = dice.between(3F, 11F);
                    boolean panel = dice.next() < 0.5F;
                    // from all round the car, outside the box PhysX has it as
                    race.toWorld(c, (float) Math.cos(way) * (wide * 1.42F + 22F), -dice.between(10F, 40F),
                            (float) Math.sin(way) * (len * 1.42F + 22F), p);
                    way = Math.atan2(p[2] - race.z[c], p[0] - race.x[c]);
                    piece(p[0], p[1], p[2], dice.between(10F, panel ? 32F : 17F),
                            panel ? dice.between(1.6F, 3.2F) : dice.between(8F, 15F), dice.between(8F, 19F),
                            race.vx[c] * 0.6F + (float) Math.cos(way) * out, -dice.between(6F, 16F),
                            race.vz[c] * 0.6F + (float) Math.sin(way) * out,
                            dice.next() < 0.4F ? BURNT : dice.next() < 0.7F ? bodyRgb[c] : trimRgb[c], LIES, false);
                    chunks++;
                }
            }
            wasted[c] = race.wasted[c];
        }
    }

    /** Each explosion since the last tick throws burnt chunks all round. */
    private void blasts(RaceView race) {
        int all = Weather.blasts();
        if (all < seenBlasts) {
            seenBlasts = all;
        }
        for (int n = Math.max(seenBlasts, all - Weather.BLASTS); n < all; n++) {
            int slot = n % Weather.BLASTS;
            float size = Math.max(0.5F, Weather.blastSize(slot));
            for (int k = 0; k < BLAST_CHUNKS; k++) {
                double way = 2D * Math.PI * (k + dice.next()) / BLAST_CHUNKS;
                float out = dice.between(6F, 18F) * size;
                piece(Weather.blastX(slot) + (float) Math.cos(way) * 30F,
                        Weather.blastGround(slot) - dice.between(8F, 30F),
                        Weather.blastZ(slot) + (float) Math.sin(way) * 30F, dice.between(8F, 17F),
                        dice.between(6F, 13F), dice.between(8F, 17F), (float) Math.cos(way) * out,
                        -dice.between(8F, 22F) * size, (float) Math.sin(way) * out,
                        dice.next() < 0.5F ? BURNT : Ground.RACE.rgb(Weather.blastX(slot), Weather.blastZ(slot), race.groundColor), LIES,
                        false);
                chunks++;
            }
        }
        seenBlasts = all;
    }

    /** The lumps the cars broke out of the snow since the last tick tumble as blocks. */
    private void lumps() {
        int all = Weather.lumps();
        if (all < seenLumps) {
            seenLumps = all;
        }
        for (int n = Math.max(seenLumps, all - Weather.LUMPS); n < all; n++) {
            int slot = n % Weather.LUMPS;
            float size = Weather.lump(slot, 6) / 2F;
            piece(Weather.lump(slot, 0), Weather.lump(slot, 1), Weather.lump(slot, 2), size,
                    size * dice.between(0.6F, 0.9F), size * dice.between(0.7F, 1F), Weather.lump(slot, 3),
                    Weather.lump(slot, 4), Weather.lump(slot, 5), SNOW, SNOW_LIES, true);
            snowLumps++;
        }
        seenLumps = all;
    }

    /** A new loose piece; the oldest makes way when all are out (lying on where it is, while the race keeps pieces). */
    void piece(float x, float y, float z, float hx, float hy, float hz, float vx, float vy, float vz, int color,
            int ticks, boolean snow) {
        int i = next;
        next = (next + 1) % BODIES;
        if (live[i]) {
            keep(i);
        }
        PieceShape kind = shapeOf(hx, hy, hz);
        world.spawn(i, kind, x, y, z, hx, hy, hz, vx, vy, vz, dice.between(-0.4F, 0.4F), dice.between(-0.4F, 0.4F),
                dice.between(-0.4F, 0.4F), snow);
        shape[i] = kind;
        if (!live[i]) {
            count++;
        }
        live[i] = true;
        born[i] = tick;
        lasts[i] = ticks;
        rgb[i] = color;
        halfX[i] = hx;
        halfY[i] = hy;
        halfZ[i] = hz;
        world.pose(i, out);
        System.arraycopy(out, 0, now, i * 7, 7);
        // it was where it came from a tick ago: no streak from elsewhere
        System.arraycopy(out, 0, was, i * 7, 7);
        was[i * 7] -= vx;
        was[i * 7 + 1] -= vy;
        was[i * 7 + 2] -= vz;
    }

    /**
     * The shape of a piece of half sizes {@code (hx, hy, hz)}: a plate if it is thin (a panel), else a wedge or
     * a shard in turn; a box only where PhysX could not make the shape.
     */
    private PieceShape shapeOf(float hx, float hy, float hz) {
        float least = Math.min(hx, Math.min(hy, hz));
        float most = Math.max(hx, Math.max(hy, hz));
        PieceShape kind = least < most * 0.35F ? PieceShape.PLATE : (thrown++ & 1) == 0 ? PieceShape.WEDGE
                : PieceShape.SHARD;
        return PhysWorld.made(kind) ? kind : PieceShape.BOX;
    }

    /** True while the race keeps the pieces that land ({@link Strewn}): a piece at rest is handed over rather than fading. */
    private static boolean kept() {
        return CarLooks.debris() != null;
    }

    /**
     * Piece {@code i} leaves PhysX and lies on where it is, for the rest of
     * the race, with every other piece that stays ({@link Strewn}): a block
     * as tall as its side that stands most upright, as wide as the others, on
     * three corners if it was a wedge, a shard or a plate.
     */
    private void keep(int i) {
        Strewn strewn = CarLooks.debris();
        if (strewn == null) {
            return;
        }
        int at = i * 7;
        float[] half = halves;
        half[0] = halfX[i];
        half[1] = halfY[i];
        half[2] = halfZ[i];
        int upright = 0;
        float most = -1F;
        for (int a = 0; a < 3; a++) {
            turn(now, at, a == 0 ? 1F : 0F, a == 1 ? 1F : 0F, a == 2 ? 1F : 0F, p);
            if (Math.abs(p[1]) > most) {
                most = Math.abs(p[1]);
                upright = a;
            }
        }
        int along = upright == 0 ? 1 : 0;
        int other = 3 - upright - along;
        if (half[other] > half[along]) {
            along = other;
        }
        turn(now, at, along == 0 ? 1F : 0F, along == 1 ? 1F : 0F, along == 2 ? 1F : 0F, p);
        float angle = (float) Math.atan2(p[2], p[0]);
        if (shape[i] == PieceShape.BOX) {
            strewn.dropBlock(now[at], now[at + 1], now[at + 2], half[along] * 2F, half[upright] * 2F, rgb[i], angle);
        } else {
            // a wedge, shard or plate lies on as a low block on three corners, not a box
            strewn.dropPrism(now[at], now[at + 1], now[at + 2], half[along] * 2F, half[upright] * 2F, rgb[i], angle);
        }
        handed++;
    }

    private final float[] halves = new float[3];

    /** Pieces handed over to lie with the race's others, since the race started. */
    int handed;

    /** Loose piece {@code n} of those live (in no order): its place into {@code out[0..2]}, true if it rests; null past the last. */
    Boolean pieceAt(int n, float[] out) {
        for (int i = 0; i < BODIES; i++) {
            if (live[i] && n-- == 0) {
                out[0] = now[i * 7];
                out[1] = now[i * 7 + 1];
                out[2] = now[i * 7 + 2];
                out[3] = Math.max(halfX[i], Math.max(halfY[i], halfZ[i]));
                out[4] = Math.min(halfX[i], Math.min(halfY[i], halfZ[i]));
                out[5] = Math.abs(now[i * 7 + 6]);
                return world != null && world.resting(i);
            }
        }
        return null;
    }

    /** For checks: the {@code n}th loose piece's shape, or null past the last. */
    PieceShape shapeAt(int n) {
        for (int i = 0; i < BODIES; i++) {
            if (live[i] && n-- == 0) {
                return shape[i];
            }
        }
        return null;
    }

    /**
     * For checks: how the {@code n}th loose piece lies on a floor at height {@code floor}: how many of its
     * corners are within {@code near} of it, into {@code out[0]}, and how far its lowest corner is above it
     * (below it: less than 0) into {@code out[1]}.
     */
    void onFloor(int n, float floor, float near, float[] out) {
        for (int i = 0; i < BODIES; i++) {
            if (live[i] && n-- == 0) {
                corners(i, now, otherX, otherY, otherZ);
                int on = 0;
                float lowest = Float.NEGATIVE_INFINITY;
                for (int k = 0; k < shape[i].corners(); k++) {
                    on += Math.abs(otherY[k] - floor) <= near ? 1 : 0;
                    lowest = Math.max(lowest, otherY[k]);
                }
                out[0] = on;
                out[1] = floor - lowest;
                return;
            }
        }
    }

    /** For checks: {@code (x, y, z)} in the {@code n}th loose piece's own frame, turned as the piece lies now. */
    void turned(int n, float x, float y, float z, float[] out) {
        for (int i = 0; i < BODIES; i++) {
            if (live[i] && n-- == 0) {
                turn(now, i * 7, x, y, z, out);
                return;
            }
        }
    }

    /**
     * For checks: {@code (x, y, z)} in the {@code n}th loose piece's own frame, in the world where the piece lies
     * now, or a tick ago if {@code before}, into {@code out}.
     */
    void placed(int n, boolean before, float x, float y, float z, float[] out) {
        float[] poses = before ? was : now;
        for (int i = 0; i < BODIES; i++) {
            if (live[i] && n-- == 0) {
                turn(poses, i * 7, x, y, z, out);
                out[0] += poses[i * 7];
                out[1] += poses[i * 7 + 1];
                out[2] += poses[i * 7 + 2];
                return;
            }
        }
    }

    @Override
    public void raceEnded(RaceView race) {
        close();
    }

    private void close() {
        if (world != null) {
            try {
                world.close();
            } catch (Throwable e) {
                unavailable = String.valueOf(e);
            }
            world = null;
        }
        java.util.Arrays.fill(live, false);
        count = 0;
    }

    /* ------------------------------------------------------------ drawing */

    @Override
    public void queue(DrawQueue queue) {
        drawnFaces = 0;
        if (world == null || count == 0) {
            return;
        }
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        behind = queue.ahead();
        for (int i = 0; i < BODIES; i++) {
            if (!live[i]) {
                continue;
            }
            float dx = now[i * 7] - eyeX;
            float dz = now[i * 7 + 2] - eyeZ;
            if (dx * dx + dz * dz < SEEN * SEEN) {
                queue.near(now[i * 7], now[i * 7 + 1], now[i * 7 + 2], i); // by a car: a part of it, not through it
            }
        }
    }

    @Override
    public void draw(Canvas canvas, int i) {
        if (i < 0 || i >= BODIES || !live[i]) {
            return;
        }
        // with run-ahead the frames move on from what is given: from where it was a tick ago to where it is,
        // never guessed past it (a tumbling piece guessed on was set right once a tick: "PhysX particles ...
        // seemingly framerate capped to 25", owner, 2026-12-01)
        float[] given = behind ? was : now;
        corners(i, given, cornerX, cornerY, cornerZ);
        corners(i, behind ? now : was, otherX, otherY, otherZ);
        int at = i * 7;
        int faces = facesShown(i, behind ? otherX : cornerX, behind ? otherY : cornerY, behind ? otherZ : cornerZ,
                behind ? cornerX : otherX, behind ? cornerY : otherY, behind ? cornerZ : otherZ);
        // between the ticks the piece moves on and turns on: its corners go round its middle, not straight
        // across from one tick's pose to the next (which bent their paths at every tick and shrank a fast
        // tumbling piece halfway through a tick: the seam probe, 2026-12-04)
        spinBetween(was, now, at, spin);
        float vx = now[at] - was[at];
        float vy = now[at + 1] - was[at + 1];
        float vz = now[at + 2] - was[at + 2];
        int left = lasts[i] - (tick - born[i]);
        canvas.dither(left >= FADES ? 1F : Math.max(0.05F, left / (float) FADES));
        int[][] all = shape[i].faces;
        float[] nowX = behind ? otherX : cornerX;
        float[] nowY = behind ? otherY : cornerY;
        float[] nowZ = behind ? otherZ : cornerZ;
        for (int n = 0; n < faces; n++) {
            int[] face = all[order[n]];
            // lit from above and from one side, as the snow's heaps are
            out(face, nowX, nowY, nowZ, p);
            float len = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]) + 1e-9F;
            float lit = Math.max(0F, Math.min(1F, 0.55F + (-0.35F * p[1] + 0.25F * (p[0] * 0.6F - p[2] * 0.8F)) / len));
            canvas.color(canvas.fog(Rgb.times(rgb[i], 0.5F + 0.5F * lit), now[at], now[at + 1], now[at + 2]));
            for (int k = 0; k < face.length; k++) {
                cx[k] = cornerX[face[k]];
                cy[k] = cornerY[face[k]];
                cz[k] = cornerZ[face[k]];
            }
            canvas.turning(cx, cy, cz, given[at], given[at + 1], given[at + 2], vx, vy, vz, spin[0], spin[1], spin[2],
                    face.length);
            drawnFaces++;
        }
        canvas.dither(1F);
    }

    /**
     * Which faces of piece {@code i} are drawn, into {@link #order}, and how many: each face turned
     * to the eye at either end of the tick drawn (corners {@code n*} at its end, {@code w*} at its start),
     * those turned away the most drawn first. A face of a tumbling piece then neither comes nor goes at a
     * tick: while it is turned away it lies behind the faces turned to the eye, drawn over it ("PhysX debris
     * flipping each tick", the seam probe, 2026-12-04).
     */
    private int facesShown(int i, float[] nx, float[] ny, float[] nz, float[] wx, float[] wy, float[] wz) {
        int faces = 0;
        int[][] all = shape[i].faces;
        for (int f = 0; f < all.length; f++) {
            // how far the eye is in front of the face's plane, at each end
            float end = inFront(all[f], nx, ny, nz);
            float start = inFront(all[f], wx, wy, wz);
            if (end <= 0F && start <= 0F) {
                continue;
            }
            float turned = end + start;
            int n = faces++;
            while (n > 0 && facing[n - 1] > turned) {
                facing[n] = facing[n - 1];
                order[n] = order[n - 1];
                n--;
            }
            facing[n] = turned;
            order[n] = f;
        }
        return faces;
    }

    /** How far the eye is in front of face {@code face} of the corners given (behind it: below 0). */
    private float inFront(int[] face, float[] x, float[] y, float[] z) {
        out(face, x, y, z, p);
        float len = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
        int c = face[0];
        float d = (eyeX - x[c]) * p[0] + (eyeY - y[c]) * p[1] + (eyeZ - z[c]) * p[2];
        return len > 0F ? d / len : d;
    }

    /**
     * Which way face {@code face} of the corners given points, out of the piece, into {@code out}: across its first
     * three corners, as long as twice their triangle is large.
     */
    private static void out(int[] face, float[] x, float[] y, float[] z, float[] out) {
        float ax = x[face[1]] - x[face[0]];
        float ay = y[face[1]] - y[face[0]];
        float az = z[face[1]] - z[face[0]];
        float bx = x[face[2]] - x[face[0]];
        float by = y[face[2]] - y[face[0]];
        float bz = z[face[2]] - z[face[0]];
        out[0] = ay * bz - az * by;
        out[1] = az * bx - ax * bz;
        out[2] = ax * by - ay * bx;
    }

    /** Piece {@code i}'s corners in the world, by the poses in {@code poses}. */
    private void corners(int i, float[] poses, float[] x, float[] y, float[] z) {
        int at = i * 7;
        PieceShape kind = shape[i];
        for (int k = 0; k < kind.corners(); k++) {
            turn(poses, at, kind.x[k] * halfX[i], kind.y[k] * halfY[i], kind.z[k] * halfZ[i], p);
            x[k] = poses[at] + p[0];
            y[k] = poses[at + 1] + p[1];
            z[k] = poses[at + 2] + p[2];
        }
    }

    /**
     * The turn from the pose at {@code from[at + 3..at + 6]} to the one at {@code to[at + 3..at + 6]}, the short
     * way round (PhysX turns a piece less than half a turn a tick), as an axis whose length is the angle in
     * radians, into {@code out}: zero if it did not turn.
     */
    static void spinBetween(float[] from, float[] to, int at, float[] out) {
        // the turn q with to = q from: to times from's inverse
        float ax = to[at + 3];
        float ay = to[at + 4];
        float az = to[at + 5];
        float aw = to[at + 6];
        float bx = -from[at + 3];
        float by = -from[at + 4];
        float bz = -from[at + 5];
        float bw = from[at + 6];
        float qw = aw * bw - ax * bx - ay * by - az * bz;
        float qx = aw * bx + ax * bw + ay * bz - az * by;
        float qy = aw * by - ax * bz + ay * bw + az * bx;
        float qz = aw * bz + ax * by - ay * bx + az * bw;
        if (qw < 0F) {
            qw = -qw;
            qx = -qx;
            qy = -qy;
            qz = -qz;
        }
        float sin = (float) Math.sqrt(qx * qx + qy * qy + qz * qz);
        if (sin < 1.0E-7F) {
            out[0] = 0F;
            out[1] = 0F;
            out[2] = 0F;
            return;
        }
        float angle = 2F * (float) Math.atan2(sin, qw) / sin;
        out[0] = qx * angle;
        out[1] = qy * angle;
        out[2] = qz * angle;
    }

    /** {@code (x, y, z)} turned by the turn at {@code poses[at + 3..at + 6]}, into {@code out}. */
    private static void turn(float[] poses, int at, float x, float y, float z, float[] out) {
        float qx = poses[at + 3];
        float qy = poses[at + 4];
        float qz = poses[at + 5];
        float qw = poses[at + 6];
        // v + 2 q x (q x v + w v)
        float tx = qy * z - qz * y + qw * x;
        float ty = qz * x - qx * z + qw * y;
        float tz = qx * y - qy * x + qw * z;
        out[0] = x + 2F * (qy * tz - qz * ty);
        out[1] = y + 2F * (qz * tx - qx * tz);
        out[2] = z + 2F * (qx * ty - qy * tx);
    }
}
