package nfm.lit.features.weather;

import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.Dice;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;
import nfm.lit.features.Rgb;
import nfm.lit.features.Weather;

/**
 * The snow on the roads and along them (weather, "Snow stands in banks
 * along the roads, and the road is packed and rutted"; the owner,
 * 2026-12-03, picked "Deep like the picture"). Looks only.
 * <ul>
 * <li>The road's snow: over every level piece on the flat ground, the bed
 * packed down low ({@link SnowField#ROAD_SNOW}), so the road lies lower than
 * the snow beside it (the owner, 2026-12-12, of concept B: "I also like how the
 * road is lower than the rest of the track"); the cars' trails are cut into it
 * ({@link SnowPress}).
 * <li>The ruts of the traffic before the race: pairs of tyre ruts along
 * each long piece, at places across it that follow from where they lie,
 * so they run on from one piece to the next, weaving a little.
 * <li>The windrows: along every edge of the road that no other piece meets, the
 * snow the ploughs threw off it, a chunky ridge in facets: a steep face up from
 * the road, a lumpy crest a quarter of the way out, a slope down to the bed,
 * wide enough to cover where the bed climbs from the road. A car through one
 * breaks it, and the snowfall builds it up again.
 * </ul>
 */
final class SnowRoads {

    private static final float GROUND = 250F;

    /* ------------------------------------------------------------ the road */

    /** The road's packed snow: the snow's white this far towards the shadows' blue. */
    static final float PACKED = 0.45F;

    /* ------------------------------------------------------------ the ruts */

    /** A piece at least this many times as long as it is wide carries ruts along it. */
    static final float LONG = 1.6F;
    /** One car's track (two ruts) every this far across a road, give or take a fifth; this share of the places taken. */
    static final float TRACK_GAP = 190F;
    static final float TRACKS_TAKEN = 0.4F;
    /** A rut lies this far from its track's middle, give or take a tenth, and is this wide. */
    static final float TRACK_HALF = 60F;
    static final float RUT_WIDE = 24F;
    /** Ruts weave this far to either side, once in this long a way. */
    static final float WEAVE = 12F;
    static final float WEAVE_LONG = 1800F;
    /** A rut is drawn in stretches this long, out to this far; nearer than {@link #RUT_RELIEF} with its two walls. */
    static final float STRETCH = 320F;
    static final float RUTS_SEEN = 6000F;
    static final float RUT_RELIEF = 1800F;

    /* ----------------------------------------------------------- the banks */

    /** A bank (a windrow) reaches this far out from the road's edge. */
    static final float BANK_WIDE = 230F;
    /**
     * Its crest stands this share of the bed's depth above the road's snow, give or take {@link #BANK_LUMPS} (32
     * to 54 units at the snow's cap): concept B's windrow, 0.6 to 0.9 m.
     */
    static final float BANK_HIGH = 1.8F;
    static final float BANK_LUMPS = 0.4F;
    /** A bank is laid in pieces about this long, each drawn by its own distance. */
    static final float BANK_PIECE = 260F;
    /** Nearer than this a bank piece is drawn in chunks about {@link #BANK_CHUNK} long, each its own shape; farther, in two. */
    static final float BANK_CHUNKY = 1700F;
    static final float BANK_CHUNK = 40F;
    /** Points across a bank: its foot on the road, the top of its steep inner face, its crest, its outer shoulder and its outer foot. */
    private static final int ACROSS = 5;
    private static final int MOST_STATIONS = 9;
    /** Farther than this from the eye a bank is not drawn; at most this many pieces in a frame, the nearest. */
    static final float BANKS_SEEN = 5200F;
    static final int BANKS_DRAWN = 240;
    /** Room for this many bank pieces at first; a stage with more makes room as its banks are laid. */
    private static final int FIRST_BANKS = 1024;
    /** Ticks of snowfall that build a broken bank up again; below this share of its height a broken bank is not drawn. */
    static final int BANK_REGROWS = 19 * 60;
    static final float BANK_SHOWS = 0.25F;
    /** Along a piece's edge, where no other piece meets it is found in steps this long, tested this far out. */
    private static final float STEP = 20F;
    private static final float OUTSIDE = 30F;
    /** A bank whose edge ends where the road's does (an outer corner) runs on this share of its width past it. */
    private static final float RUNS_ON = 0.6F;
    private static final int NEVER = Integer.MIN_VALUE;
    /** The deepest shade of the snow, on its steep walls: the sky's blue, deeper; heaped snow's shaded side goes this far towards it. */
    static final int DEEP_SHADOW = 0x7f9fcc;
    static final float HEAP_SHADED = 0.6F;

    private final Snow snow;

    /* the level pieces on the flat ground */
    int boxes;
    float[] boxX0 = new float[0];
    float[] boxX1 = new float[0];
    float[] boxZ0 = new float[0];
    float[] boxZ1 = new float[0];

    /* the banks' pieces: where each starts on the road's edge, the way along it, how long, the way out */
    int banks;
    private float[] bankX = new float[FIRST_BANKS];
    private float[] bankZ = new float[FIRST_BANKS];
    private float[] bankUX = new float[FIRST_BANKS];
    private float[] bankUZ = new float[FIRST_BANKS];
    private float[] bankLen = new float[FIRST_BANKS];
    private float[] bankNX = new float[FIRST_BANKS];
    private float[] bankNZ = new float[FIRST_BANKS];
    /** The piece before (after) it in the array is the bank's next piece back (on). */
    private boolean[] joinsBack = new boolean[FIRST_BANKS];
    private boolean[] joinsOn = new boolean[FIRST_BANKS];
    /** The tick a car broke it, or {@link #NEVER}. */
    private int[] brokeAt = new int[FIRST_BANKS];
    /** Banks broken by cars since the race started. */
    int broken;
    private int[] near = new int[64];

    private float deep = SnowBed.THIN;
    private int white = 0xeef1f6;
    private int tick;

    /* the pieces queued for the frame, and those in view by their distance from the eye (as the trails in Snow) */
    private final int[] queued = new int[BANKS_DRAWN];
    private long[] inView = new long[BANKS_DRAWN];
    int queuedBanks;
    private final Ahead eye = new Ahead();
    private final float[] px = new float[ACROSS * MOST_STATIONS];
    private final float[] py = new float[ACROSS * MOST_STATIONS];
    private final float[] pz = new float[ACROSS * MOST_STATIONS];
    private final float[] cx = new float[ACROSS];
    private final float[] cy = new float[ACROSS];
    private final float[] cz = new float[ACROSS];

    /** Drawn in the last frame: stretches of ruts, bank pieces and their faces, faces turned away. */
    int drawnRuts;
    /** Steps of the ruts left out in the last frame where a trench's hole lies under them. */
    int leftOut;
    int drawnBanks;
    int drawnFaces;
    int drawnBack;

    SnowRoads(Snow snow) {
        this.snow = snow;
    }

    /** A race starts in snow: its level pieces on the flat ground, and the banks along their edges. */
    void start(RaceView r) {
        tick = r.tick;
        boxes = 0;
        for (int i = 0; i < r.pieces; i++) {
            boxes += level(r, i) ? 1 : 0;
        }
        if (boxX0.length < boxes) {
            boxX0 = new float[boxes];
            boxX1 = new float[boxes];
            boxZ0 = new float[boxes];
            boxZ1 = new float[boxes];
        }
        int b = 0;
        for (int i = 0; i < r.pieces; i++) {
            if (level(r, i)) {
                boxX0[b] = r.pieceX[i] - r.pieceRadX[i];
                boxX1[b] = r.pieceX[i] + r.pieceRadX[i];
                boxZ0[b] = r.pieceZ[i] - r.pieceRadZ[i];
                boxZ1[b] = r.pieceZ[i] + r.pieceRadZ[i];
                b++;
            }
        }
        banks = 0;
        for (b = 0; b < boxes; b++) {
            side(r, boxX0[b], boxZ0[b], boxX0[b], boxZ1[b], -1F, 0F);
            side(r, boxX1[b], boxZ0[b], boxX1[b], boxZ1[b], 1F, 0F);
            side(r, boxX0[b], boxZ0[b], boxX1[b], boxZ0[b], 0F, -1F);
            side(r, boxX0[b], boxZ1[b], boxX1[b], boxZ1[b], 0F, 1F);
        }
        java.util.Arrays.fill(brokeAt, NEVER);
        broken = 0;
        queuedBanks = 0;
    }

    void stop() {
        boxes = 0;
        banks = 0;
        queuedBanks = 0;
    }

    /** Piece {@code i} is level on the flat ground: a road the snow lies on. */
    static boolean level(RaceView r, int i) {
        return r.pieceXY[i] == 0 && r.pieceZY[i] == 0 && r.pieceY[i] == GROUND && r.pieceRadX[i] > 0F
                && r.pieceRadZ[i] > 0F;
    }

    /** True if {@code (x, z)} lies on a road. */
    boolean on(float x, float z) {
        for (int b = 0; b < boxes; b++) {
            if (x >= boxX0[b] && x <= boxX1[b] && z >= boxZ0[b] && z <= boxZ1[b]) {
                return true;
            }
        }
        return false;
    }

    /** True if {@code (x, z)} lies under any of the stage's pieces, seen from above, among {@code n} of {@code near}. */
    private boolean covered(RaceView r, float x, float z, int n) {
        for (int k = 0; k < n; k++) {
            int i = near[k];
            if (Math.abs(x - r.pieceX[i]) <= r.pieceRadX[i] + 1F && Math.abs(z - r.pieceZ[i]) <= r.pieceRadZ[i] + 1F) {
                return true;
            }
        }
        return false;
    }

    /** True if {@code (x, z)} lies under any of the stage's pieces, seen from above. */
    private static boolean coveredAny(RaceView r, float x, float z) {
        for (int i = 0; i < r.pieces; i++) {
            if (Math.abs(x - r.pieceX[i]) <= r.pieceRadX[i] + 1F && Math.abs(z - r.pieceZ[i]) <= r.pieceRadZ[i] + 1F) {
                return true;
            }
        }
        return false;
    }

    /** The pieces whose plan reaches into the box {@code x0..x1, z0..z1}, into {@link #near}; returns how many. */
    private int near(RaceView r, float x0, float z0, float x1, float z1) {
        int n = 0;
        for (int i = 0; i < r.pieces; i++) {
            if (r.pieceX[i] + r.pieceRadX[i] + 1F >= x0 && r.pieceX[i] - r.pieceRadX[i] - 1F <= x1
                    && r.pieceZ[i] + r.pieceRadZ[i] + 1F >= z0 && r.pieceZ[i] - r.pieceRadZ[i] - 1F <= z1) {
                if (n == near.length) {
                    near = java.util.Arrays.copyOf(near, n * 2);
                }
                near[n++] = i;
            }
        }
        return n;
    }

    /** The side of a level piece from {@code (ax, az)} to {@code (bx, bz)}, out along {@code (nx, nz)}: a bank where nothing meets it. */
    private void side(RaceView r, float ax, float az, float bx, float bz, float nx, float nz) {
        float len = Math.abs(bx - ax) + Math.abs(bz - az); // along x or along z
        if (len < STEP) {
            return;
        }
        float ux = (bx - ax) / len;
        float uz = (bz - az) / len;
        float reach = OUTSIDE + 2F;
        int n = near(r, Math.min(ax, bx) + Math.min(0F, nx) * reach - 2F, Math.min(az, bz) + Math.min(0F, nz) * reach - 2F,
                Math.max(ax, bx) + Math.max(0F, nx) * reach + 2F, Math.max(az, bz) + Math.max(0F, nz) * reach + 2F);
        int steps = Math.max(1, Math.round(len / STEP));
        float from = -1F;
        for (int s = 0; s <= steps; s++) {
            boolean open = false;
            if (s < steps) {
                float t = (s + 0.5F) * len / steps;
                open = !covered(r, ax + ux * t + nx * OUTSIDE, az + uz * t + nz * OUTSIDE, n);
            }
            if (open && from < 0F) {
                from = s * len / steps;
            } else if (!open && from >= 0F) {
                bank(r, ax, az, ux, uz, nx, nz, from, s * len / steps, len);
                from = -1F;
            }
        }
    }

    /** A bank along the edge from {@code t0} to {@code t1} of a side {@code len} long: on past an outer corner, then in pieces. */
    private void bank(RaceView r, float ax, float az, float ux, float uz, float nx, float nz, float t0, float t1,
            float len) {
        if (t1 - t0 < 3F * STEP) {
            return;
        }
        float on = BANK_WIDE * RUNS_ON;
        // past a corner where the road ends, if nothing lies there: the banks of the two sides meet
        if (t0 <= 0F && !coveredAny(r, ax - ux * on / 2F + nx * BANK_WIDE / 2F, az - uz * on / 2F + nz * BANK_WIDE / 2F)) {
            t0 = -on;
        }
        if (t1 >= len && !coveredAny(r, ax + ux * (len + on / 2F) + nx * BANK_WIDE / 2F,
                az + uz * (len + on / 2F) + nz * BANK_WIDE / 2F)) {
            t1 = len + on;
        }
        int count = Math.max(1, Math.round((t1 - t0) / BANK_PIECE));
        float piece = (t1 - t0) / count;
        for (int k = 0; k < count; k++) {
            roomForOne();
            int i = banks++;
            float t = t0 + k * piece;
            bankX[i] = ax + ux * t;
            bankZ[i] = az + uz * t;
            bankUX[i] = ux;
            bankUZ[i] = uz;
            bankLen[i] = piece;
            bankNX[i] = nx;
            bankNZ[i] = nz;
            joinsBack[i] = k > 0;
            joinsOn[i] = k < count - 1;
        }
    }

    /** Room for one more bank piece: a stage with many roads has thousands (stage 16 more than 4,096). */
    private void roomForOne() {
        if (banks < bankX.length) {
            return;
        }
        int more = bankX.length * 2;
        bankX = java.util.Arrays.copyOf(bankX, more);
        bankZ = java.util.Arrays.copyOf(bankZ, more);
        bankUX = java.util.Arrays.copyOf(bankUX, more);
        bankUZ = java.util.Arrays.copyOf(bankUZ, more);
        bankLen = java.util.Arrays.copyOf(bankLen, more);
        bankNX = java.util.Arrays.copyOf(bankNX, more);
        bankNZ = java.util.Arrays.copyOf(bankNZ, more);
        joinsBack = java.util.Arrays.copyOf(joinsBack, more);
        joinsOn = java.util.Arrays.copyOf(joinsOn, more);
        brokeAt = java.util.Arrays.copyOf(brokeAt, more);
    }

    /* -------------------------------------------------------------- tick */

    /** The bed lies {@code deepNow} units deep; the snow's white is {@code rgb} as shown. */
    void tick(RaceView r, float deepNow, int rgb) {
        tick = r.tick;
        deep = deepNow;
        white = rgb;
    }

    /** How much of its height bank piece {@code i} has now: 0 just broken, back to 1 as the snowfall builds it up. */
    float grown(int i) {
        return brokeAt[i] == NEVER ? 1F : Math.min(1F, (tick - brokeAt[i]) / (float) BANK_REGROWS);
    }

    /** Car {@code c}, on the ground and {@code halfWide} across, goes on: a bank it drives into breaks (bursting, if {@code seen}). */
    void through(RaceView r, int c, float halfWide, Dice dice, boolean seen) {
        for (int i = 0; i < banks; i++) {
            float dx = r.x[c] - bankX[i];
            float dz = r.z[c] - bankZ[i];
            float along = dx * bankUX[i] + dz * bankUZ[i];
            if (along < -halfWide || along > bankLen[i] + halfWide) {
                continue;
            }
            float out = dx * bankNX[i] + dz * bankNZ[i];
            if (out < halfWide * 0.3F || out > BANK_WIDE * 0.8F + halfWide || grown(i) < BANK_SHOWS) {
                continue;
            }
            brokeAt[i] = tick;
            broken++;
            if (!seen) {
                continue;
            }
            // it bursts: powder, and lumps thrown the way the car goes
            float high = BANK_HIGH * deep * 0.8F;
            float y = GROUND - SnowField.ROAD_SNOW;
            for (int k = 0; k < 6; k++) {
                float x = r.x[c] + dice.between(-50F, 50F);
                float z = r.z[c] + dice.between(-50F, 50F);
                snow.powder(x, y - high * 0.5F, z, r.vx[c] * 0.4F + dice.between(-4F, 4F), -dice.between(2F, 6F),
                        r.vz[c] * 0.4F + dice.between(-4F, 4F), 14F, 50F + high, 0.3F);
                if (k < 4) {
                    Weather.lump(x, y - high * 0.6F, z, r.vx[c] * 0.6F + dice.between(-6F, 6F),
                            -dice.between(4F, 10F), r.vz[c] * 0.6F + dice.between(-6F, 6F), dice.between(9F, 16F));
                }
            }
            // heard only when it is hit hard: run into squarely, not grazed along the road's edge
            snow.thump(r, c, Math.abs(r.vx[c] * bankNX[i] + r.vz[c] * bankNZ[i]), 0.3F + 0.01F * high);
        }
    }

    /* ----------------------------------------------------------- drawing */

    /** Queues the road's snow and its ruts as one ground item ({@code layerItem}), and each bank piece near the eye by its distance (from {@code bankBase}). */
    void queue(DrawQueue queue, int layerItem, int bankBase) {
        eye.from(queue);
        queuedBanks = 0;
        drawnRuts = 0;
        leftOut = 0;
        drawnBanks = 0;
        drawnFaces = 0;
        drawnBack = 0;
        if (boxes == 0 || eye.eyeY >= GROUND - 4F) {
            return; // not from under the ground (a camera in a crater's bowl)
        }
        queue.ground(layerItem);
        float slope = SnowField.keptSideways(queue.aspect()); // as far out as the bed is kept
        int seen = 0;
        for (int i = 0; i < banks; i++) {
            float half = bankLen[i] / 2F;
            float rx = middleX(i) - eye.eyeX;
            float rz = middleZ(i) - eye.eyeZ;
            float ahead = rx * eye.look[0] + rz * eye.look[2];
            float d = rx * rx + rz * rz;
            if (d > BANKS_SEEN * BANKS_SEEN || ahead < -half - BANK_WIDE
                    || Math.abs(rx * eye.look[3] + rz * eye.look[5]) > Math.max(0F, ahead) * slope + half + BANK_WIDE
                    || grown(i) < BANK_SHOWS || snow.field.overBump(middleX(i), middleZ(i))) {
                continue; // out of sight, still too low, or in the snow over a hump of the road
            }
            if (seen == inView.length) {
                inView = java.util.Arrays.copyOf(inView, seen * 2);
            }
            inView[seen++] = (long) Float.floatToIntBits(d) << 32 | i;
        }
        if (seen > BANKS_DRAWN) {
            java.util.Arrays.sort(inView, 0, seen); // more in view than are drawn: the nearest
            seen = BANKS_DRAWN;
        }
        float up = GROUND - SnowField.ROAD_SNOW - BANK_HIGH * deep * 0.5F;
        for (int q = 0; q < seen; q++) {
            int i = (int) inView[q];
            queued[q] = i;
            // pulled a little towards the eye, so the road and the bed under it are drawn first
            queue.at(eye.eyeX + (middleX(i) - eye.eyeX) * 0.97F, eye.eyeY + (up - eye.eyeY) * 0.97F,
                    eye.eyeZ + (middleZ(i) - eye.eyeZ) * 0.97F, bankBase + q);
        }
        queuedBanks = seen;
    }

    /** The middle of bank piece {@code i}: halfway along it, a little out from the road. */
    private float middleX(int i) {
        return bankX[i] + bankUX[i] * bankLen[i] / 2F + bankNX[i] * BANK_WIDE * 0.4F;
    }

    private float middleZ(int i) {
        return bankZ[i] + bankUZ[i] * bankLen[i] / 2F + bankNZ[i] * BANK_WIDE * 0.4F;
    }

    /** The road's packed snow: its colour as shown. */
    int packed() {
        return Rgb.mix(white, SnowField.SHADOW, PACKED);
    }

    /** The shaded side of heaped snow (a bank, a berm), the snow's white being {@code white} as shown: bluer than the bed's. */
    static int heapShade(int white) {
        return Rgb.mix(white, DEEP_SHADOW, HEAP_SHADED);
    }

    /**
     * Draws the ruts in the road's snow. The snow itself is the bed's
     * ({@link SnowField}), packed down on the roads, so the road and the bed
     * meet with no seam.
     */
    void drawLayer(Canvas canvas) {
        int packed = packed();
        float y = GROUND - SnowField.ROAD_SNOW;
        canvas.dither(1F);
        for (int b = 0; b < boxes; b++) {
            ruts(canvas, b, y - Snow.MARK_OVER, packed);
        }
        canvas.dither(1F);
    }

    /** The ruts along level piece {@code b}, if it is a long one, at height {@code y}. */
    private void ruts(Canvas canvas, int b, float y, int packed) {
        float wide = boxX1[b] - boxX0[b];
        float lengthZ = boxZ1[b] - boxZ0[b];
        boolean alongZ = lengthZ >= wide;
        float l0 = alongZ ? boxX0[b] : boxZ0[b];
        float l1 = alongZ ? boxX1[b] : boxZ1[b];
        float s0 = alongZ ? boxZ0[b] : boxX0[b];
        float s1 = alongZ ? boxZ1[b] : boxX1[b];
        if (s1 - s0 < LONG * (l1 - l0)) {
            return; // a corner or a square: no way along it
        }
        // the nearest the eye comes to the piece, across and along
        float el = alongZ ? eye.eyeX : eye.eyeZ;
        float es = alongZ ? eye.eyeZ : eye.eyeX;
        float dl = Math.max(0F, Math.max(l0 - el, el - l1));
        if (dl > RUTS_SEEN) {
            return;
        }
        int axis = alongZ ? 0 : 1;
        int floor = Rgb.mix(white, SnowField.SHADOW, 0.6F);
        int lip = Rgb.mix(white, 0xffffff, 0.5F);
        int shadeLip = Rgb.mix(white, SnowField.SHADOW, 0.85F);
        for (int k = (int) Math.floor(l0 / TRACK_GAP) - 1; k <= (int) Math.ceil(l1 / TRACK_GAP); k++) {
            if (Fall.hash(k, axis, 61) >= TRACKS_TAKEN) {
                continue;
            }
            float middle = (k + 0.5F + (Fall.hash(k, axis, 62) - 0.5F) * 0.4F) * TRACK_GAP;
            float half = TRACK_HALF * (0.9F + 0.2F * Fall.hash(k, axis, 63));
            float phase = 6.2831855F * Fall.hash(k, axis, 64);
            for (int side = -1; side <= 1; side += 2) {
                float lane = middle + side * half;
                if (lane - RUT_WIDE / 2F - WEAVE < l0 || lane + RUT_WIDE / 2F + WEAVE > l1) {
                    continue;
                }
                float from = Math.max(s0, es - RUTS_SEEN);
                float to = Math.min(s1, es + RUTS_SEEN);
                for (float sa = from; sa < to; sa += STRETCH) {
                    float sb = Math.min(to, sa + STRETCH);
                    stretch(canvas, alongZ, lane, sa, sb, phase, y, floor, lip, shadeLip);
                }
            }
        }
    }

    /** Where a trench's hole may cross a stretch of a rut, the rut is looked at in steps this long. */
    static final float HOLE_STEP = 16F;

    /** One stretch of a rut, {@code lane} across, from {@code sa} to {@code sb} along. */
    private void stretch(Canvas canvas, boolean alongZ, float lane, float sa, float sb, float phase, float y,
            int floor, int lip, int shadeLip) {
        float ma = weave(lane, sa, phase);
        float mb = weave(lane, sb, phase);
        float sm = (sa + sb) / 2F;
        float lm = (ma + mb) / 2F;
        float rx = (alongZ ? lm : sm) - eye.eyeX;
        float rz = (alongZ ? sm : lm) - eye.eyeZ;
        float far = (float) Math.sqrt(rx * rx + rz * rz);
        if (far > RUTS_SEEN || rx * eye.look[0] + rz * eye.look[2] < -STRETCH
                || snow.field.overBump(alongZ ? lm : sm, alongZ ? sm : lm)) {
            return; // out of sight, or where the snow lies over a hump of the road, above the ruts' level
        }
        drawnRuts++;
        float reach = RUT_WIDE / 2F + WEAVE;
        float l0 = lane - reach;
        float l1 = lane + reach;
        if (!snow.field.holesNear(alongZ ? l0 : sa, alongZ ? sa : l0, alongZ ? l1 : sb, alongZ ? sb : l1)) {
            part(canvas, alongZ, ma, mb, sa, sb, far, y, floor, lip, shadeLip);
            return;
        }
        // a trench cut through the rut: the rut is left out where the bed is cut away for the trench
        int steps = Math.max(1, (int) Math.ceil((sb - sa) / HOLE_STEP));
        float from = Float.NaN;
        for (int k = 0; k <= steps; k++) {
            float s0 = sa + (sb - sa) * k / steps;
            boolean clear = k < steps && clear(alongZ, lane, (s0 + sa + (sb - sa) * (k + 1) / steps) / 2F, phase);
            leftOut += k < steps && !clear ? 1 : 0;
            if (clear && Float.isNaN(from)) {
                from = s0;
            } else if (!clear && !Float.isNaN(from)) {
                part(canvas, alongZ, weave(lane, from, phase), weave(lane, s0, phase), from, s0, far, y, floor, lip,
                        shadeLip);
                from = Float.NaN;
            }
        }
    }

    /** Where rut {@code lane} lies across at {@code s} along: it weaves from side to side. */
    private static float weave(float lane, float s, float phase) {
        return lane + WEAVE * (float) Math.sin(s / WEAVE_LONG * 6.2831855F + phase);
    }

    /** True if no trench's hole lies under rut {@code lane} at {@code s} along: its middle and both its edges. */
    private boolean clear(boolean alongZ, float lane, float s, float phase) {
        float m = weave(lane, s, phase);
        for (int side = -1; side <= 1; side++) {
            float l = m + side * RUT_WIDE / 2F;
            if (snow.field.inHole(alongZ ? l : s, alongZ ? s : l)) {
                return false;
            }
        }
        return true;
    }

    /** The rut from {@code sa} to {@code sb} along, its middle {@code ma} and {@code mb} across there, {@code far} from the eye. */
    private void part(Canvas canvas, boolean alongZ, float ma, float mb, float sa, float sb, float far, float y,
            int floor, int lip, int shadeLip) {
        float w = RUT_WIDE / 2F;
        if (far < RUT_RELIEF) {
            // its two walls, one in the light and one in shade, and the floor between them
            float wall = RUT_WIDE * 0.22F;
            strip(canvas, alongZ, ma - w, mb - w, wall, sa, sb, y, lip, 1F);
            strip(canvas, alongZ, ma - w + wall, mb - w + wall, RUT_WIDE - 2F * wall, sa, sb, y, floor, 1F);
            strip(canvas, alongZ, ma + w - wall, mb + w - wall, wall, sa, sb, y, shadeLip, 1F);
        } else {
            strip(canvas, alongZ, ma - w * 0.7F, mb - w * 0.7F, RUT_WIDE * 0.7F, sa, sb, y, floor,
                    Math.min(1F, 1.4F * (1F - far / RUTS_SEEN)));
        }
    }

    /** A strip {@code wide} across from {@code la} (at {@code sa}) and {@code lb} (at {@code sb}). */
    private void strip(Canvas canvas, boolean alongZ, float la, float lb, float wide, float sa, float sb, float y,
            int rgb, float cover) {
        corner(alongZ, 0, la, sa, y);
        corner(alongZ, 1, la + wide, sa, y);
        corner(alongZ, 2, lb + wide, sb, y);
        corner(alongZ, 3, lb, sb, y);
        canvas.color(snow.field.show(canvas, rgb, cx[0], y, cz[0]));
        canvas.dither(cover);
        eye.world(canvas, cx, cy, cz, 4);
    }

    private void corner(boolean alongZ, int k, float across, float along, float y) {
        cx[k] = alongZ ? across : along;
        cy[k] = y;
        cz[k] = alongZ ? along : across;
    }

    /**
     * Draws bank piece {@code q} of those queued for the frame: stations
     * along it, each a cross-section of {@link #ACROSS} points out from the
     * road's edge, shaped by where it lies (a station the piece shares with
     * the next is the same in both), and the faces between them, the
     * farther first; a face turned from the eye is left out.
     */
    void drawBank(Canvas canvas, int q) {
        if (q < 0 || q >= queuedBanks) {
            return;
        }
        int i = queued[q];
        float grown = grown(i);
        float back = joinsBack[i] ? Math.min(grown, grown(i - 1)) : grown;
        float on = joinsOn[i] ? Math.min(grown, grown(i + 1)) : grown;
        float road = SnowField.ROAD_SNOW; // the road's packed snow, where the bank rises from
        float high = BANK_HIGH * deep;
        float nx = bankNX[i];
        float nz = bankNZ[i];
        float mx = bankX[i] + bankUX[i] * bankLen[i] / 2F - eye.eyeX;
        float mz = bankZ[i] + bankUZ[i] * bankLen[i] / 2F - eye.eyeZ;
        int spans = mx * mx + mz * mz < BANK_CHUNKY * BANK_CHUNKY
                ? Math.max(2, Math.min(MOST_STATIONS - 1, Math.round(bankLen[i] / BANK_CHUNK)))
                : 2;
        for (int st = 0; st <= spans; st++) {
            float t = bankLen[i] * st / spans;
            float ex = bankX[i] + bankUX[i] * t;
            float ez = bankZ[i] + bankUZ[i] * t;
            int hx = Math.round(ex / 5F);
            int hz = Math.round(ez / 5F);
            // lumpy along the road, and chunk by chunk
            float lumps = 1F + BANK_LUMPS * (2F * (0.6F * SnowPress.lumps(ex, ez, 420F, 22) + 0.4F * Fall.hash(hx, hz, 71))
                    - 1F);
            float h = high * lumps * (st == 0 ? back : st == spans ? on : grown);
            // a steep face up from the road, a top falling a little outwards, and a long slope down to the bed
            float lip = BANK_WIDE * (0.04F + 0.06F * Fall.hash(hx, hz, 72));
            float crest = BANK_WIDE * (0.22F + 0.16F * Fall.hash(hx, hz, 73));
            float shoulder = BANK_WIDE * (0.5F + 0.18F * Fall.hash(hx, hz, 75));
            int k = st * ACROSS;
            point(k, ex - nx * 6F, road, ez - nz * 6F);
            point(k + 1, ex + nx * lip, road + h * (0.7F + 0.3F * Fall.hash(hx, hz, 76)), ez + nz * lip);
            point(k + 2, ex + nx * crest, road + h, ez + nz * crest);
            float fx = ex + nx * BANK_WIDE;
            float fz = ez + nz * BANK_WIDE;
            float field = snow.field.bed(fx, fz);
            point(k + 3, ex + nx * shoulder, road + Math.max(h * (0.5F + 0.25F * Fall.hash(hx, hz, 77)), field * 0.6F),
                    ez + nz * shoulder);
            point(k + 4, fx, field, fz); // its outer foot on the bed
        }
        int lit = SnowField.lit(white);
        int shade = heapShade(white);
        canvas.dither(1F);
        // the farther end first, and across it the farther side first (the road's, or the field's)
        boolean fromEnd = mx * bankUX[i] + mz * bankUZ[i] < 0F;
        boolean fromRoad = (eye.eyeX - bankX[i]) * nx + (eye.eyeZ - bankZ[i]) * nz > 0F;
        for (int n = 0; n < spans; n++) {
            int span = fromEnd ? spans - 1 - n : n;
            for (int m = 0; m < ACROSS - 1; m++) {
                int k = fromRoad ? m : ACROSS - 2 - m;
                int a0 = span * ACROSS + k;
                int a1 = a0 + 1;
                int b0 = a0 + ACROSS;
                int b1 = b0 + 1;
                if (Fall.hash(i, span * ACROSS + k, 74) < 0.5F) {
                    face(canvas, a0, a1, b1, lit, shade);
                    face(canvas, a0, b1, b0, lit, shade);
                } else {
                    face(canvas, a0, a1, b0, lit, shade);
                    face(canvas, a1, b1, b0, lit, shade);
                }
            }
        }
        // its ends, where the bank stops
        if (!joinsBack[i]) {
            end(canvas, 0, -bankUX[i], -bankUZ[i], lit, shade);
        }
        if (!joinsOn[i]) {
            end(canvas, spans * ACROSS, bankUX[i], bankUZ[i], lit, shade);
        }
        drawnBanks++;
    }

    private void point(int k, float x, float up, float z) {
        px[k] = x;
        py[k] = GROUND - up;
        pz[k] = z;
    }

    /** The end of a bank: its cross-section from point {@code at}, facing {@code (wx, wz)}; drawn unless turned from the eye ({@link Ahead#turnedFrom}). */
    private void end(Canvas canvas, int at, float wx, float wz, int lit, int shade) {
        if (eye.turnedFrom(px[at], py[at], pz[at], wx, 0F, wz)) {
            drawnBack++;
            return;
        }
        for (int k = 0; k < ACROSS; k++) {
            cx[k] = px[at + k];
            cy[k] = py[at + k];
            cz[k] = pz[at + k];
        }
        canvas.color(snow.field.show(canvas, Rgb.mix(shade, lit, 0.2F), px[at + 2], py[at + 2], pz[at + 2]));
        if (eye.world(canvas, cx, cy, cz, ACROSS)) {
            drawnFaces++;
        }
    }

    /** A face of a bank through points {@code a, b, c}, lit by its true slope as heaped snow; none if turned from the eye ({@link Ahead#turnedFrom}). */
    private void face(Canvas canvas, int a, int b, int c, int lit, int shade) {
        float ux = px[b] - px[a];
        float uy = py[b] - py[a];
        float uz = pz[b] - pz[a];
        float vx = px[c] - px[a];
        float vy = py[c] - py[a];
        float vz = pz[c] - pz[a];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        if (ny > 0F) { // y grows downwards: make it the upward one
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        if (eye.turnedFrom(px[a], py[a], pz[a], nx, ny, nz)) {
            drawnBack++;
            return;
        }
        float up = -ny / (float) Math.sqrt(nx * nx + ny * ny + nz * nz + 1e-12F);
        float facing = SnowField.heaped(
                SnowField.facing(1F, px[a], -py[a], pz[a], px[b], -py[b], pz[b], px[c], -py[c], pz[c]), up);
        canvas.color(snow.field.show(canvas, Rgb.mix(shade, lit, facing), px[a], py[a], pz[a]));
        cx[0] = px[a];
        cy[0] = py[a];
        cz[0] = pz[a];
        cx[1] = px[b];
        cy[1] = py[b];
        cz[1] = pz[b];
        cx[2] = px[c];
        cy[2] = py[c];
        cz[2] = pz[c];
        if (eye.world(canvas, cx, cy, cz, 3)) {
            drawnFaces++;
        }
    }

    /* -------------------------------------------------------- for checks */

    /** The bank piece queued {@code q}th in the frame being drawn. */
    int queued(int q) {
        return queued[q];
    }

    /** Bank piece {@code i}: where its middle lies on the road's edge into {@code out[0..1]}, the way out into {@code out[2..3]}; false past the last. */
    boolean bankAt(int i, float[] out) {
        if (i < 0 || i >= banks) {
            return false;
        }
        out[0] = bankX[i] + bankUX[i] * bankLen[i] / 2F;
        out[1] = bankZ[i] + bankUZ[i] * bankLen[i] / 2F;
        out[2] = bankNX[i];
        out[3] = bankNZ[i];
        return true;
    }
}
