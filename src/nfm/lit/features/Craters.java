package nfm.lit.features;

import java.util.Arrays;

/**
 * The craters explosions dig into the flat ground (the owner, 2026-12-02:
 * "a real bowl the car drops into"): a bowl, a raised lip round it, and
 * the cars drive in it. Dynamite, the bomb and an exploding wreck dig one
 * where they go off near the flat ground; a car rolls down into it, climbs
 * out again, and fast, the far wall and the lip throw it up like a ramp.
 * <p>
 * {@link #RACE} is part of the race: dug inside the race tick, saved and
 * restored with the race extras' state ({@link Features#syncRace}), read
 * by the wheels (the game's {@code FeatureBridge.raceFloor}). {@link #SEEN}
 * is its copy after each real tick, for what is only drawn: the craters
 * themselves, and whatever lies on the ground (clods, snow, the splashes
 * of the rain). The shape is one closed formula ({@link #dip}), so what is
 * drawn is where the wheels go. Every number here is the race's: no
 * {@code Math.sin} and no random, so a race replays the same.
 */
public final class Craters {

    /** The flat ground's height (y grows downwards). */
    public static final float GROUND = 250F;
    /** Craters kept; the oldest is filled in again to make way. */
    public static final int SLOTS = 16;

    /*
     * A crater of size 1 (a dynamite stick), units (60 to a metre), wide and
     * shallow (the owner, 2026-12-10: "wider and bigger, but not as deep"):
     * its bowl this deep in the middle, its mouth this far out on average,
     * its crest and the end of its lip this far (each also stretched and
     * broken by the crater's own outline, see {@link #corner}). A bomb's is
     * half the size, a wreck's three quarters.
     */
    public static final float DEPTH = 60F;
    public static final float MOUTH = 440F;
    public static final float CREST = 528F;
    public static final float LIP_END = 660F;
    public static final float LIP = 22F;
    /*
     * The craters of 2026-12-02 to 2026-12-10, for races recorded by
     * formats 10 and 11 (before Features.WIDE_CRATERS): a bowl 100 deep,
     * its mouth 280 out, a lip 25 high from 350 out to 440.
     */
    static final float OLD_DEPTH = 100F;
    static final float OLD_MOUTH = 280F;
    static final float OLD_CREST = 350F;
    static final float OLD_LIP_END = 440F;
    static final float OLD_LIP = 25F;
    /** Sizes: a dynamite stick's, the bomb's, a wreck's. */
    public static final float STICK = 1F;
    public static final float BOMB = 0.5F;
    public static final float WRECK = 0.75F;
    /** A crater narrower than this share of its full size would not fit between the pieces there: none is dug. */
    private static final float SMALLEST = 0.35F;
    /** It stays this far from any piece but the flat ground's roads. */
    private static final float CLEAR = 30F;

    /** The race's craters. */
    public static final Craters RACE = new Craters();
    /** What is shown: the race's craters as of the last real tick. */
    public static final Craters SEEN = new Craters();

    private final float[] x = new float[SLOTS];
    private final float[] z = new float[SLOTS];
    private final float[] size = new float[SLOTS];
    /** Craters dug in this race so far (past {@link #SLOTS}, the oldest are gone). */
    private int dug;

    private Craters() {
    }

    /**
     * A race starts: no craters. The slots are emptied too: they are part of
     * the race's state ({@link #sync}), so the last race's craters must not
     * stay in it, or a race would replay differently alone than after
     * another.
     */
    public void clear() {
        Arrays.fill(x, 0F);
        Arrays.fill(z, 0F);
        Arrays.fill(size, 0F);
        dug = 0;
    }

    /** Craters lying now. */
    public int count() {
        return Math.min(dug, SLOTS);
    }

    public float x(int i) {
        return x[i];
    }

    public float z(int i) {
        return z[i];
    }

    public float size(int i) {
        return size[i];
    }

    /** Copies {@code from} (the race's, after a real tick). */
    public void copy(Craters from) {
        System.arraycopy(from.x, 0, x, 0, SLOTS);
        System.arraycopy(from.z, 0, z, 0, SLOTS);
        System.arraycopy(from.size, 0, size, 0, SLOTS);
        dug = from.dug;
    }

    /** Saves, restores or visits the craters, always in this order. */
    public void sync(RaceInts s) {
        s.contents(x);
        s.contents(z);
        s.contents(size);
        dug = s.value(dug);
    }

    /**
     * Whether the craters dug now are the wide ones of 2026-12-10
     * ({@link Features#WIDE_CRATERS}); a race recorded before plays with
     * the craters of its own day. Fixed for a race by its rules.
     */
    public static boolean wide() {
        return Features.rule(Features.WIDE_CRATERS);
    }

    /**
     * An explosion of size {@code want} goes off at {@code (px, pz)} over
     * ground at {@code ground}: on the flat ground, or in a crater, it digs
     * one, as big as fits between the stage's pieces there with the whole of
     * its lip (none if too little does). Inside the race tick, and only by
     * the rules of 2026-12-02 ({@link Features#CRATERS}). Returns the size
     * dug, 0 for none.
     */
    public float dig(RaceTick race, float px, float pz, float ground, float want) {
        if (!Features.rule(Features.CRATERS) || ground < GROUND - 0.5F && !near(px, pz, 0F)) {
            return 0F; // a race recorded before craters were dug, or a raised road, a ramp, a roof (a crater's lip is ground)
        }
        float s;
        if (wide()) {
            // the crater's own farthest reach, so its whole lip stays clear of the pieces
            float far = LIP_END * farthest(px, pz);
            float room = race.clearOfPieces(px, pz, far * want + CLEAR) - CLEAR;
            s = Math.min(want, room / far);
        } else {
            float room = race.clearOfPieces(px, pz, OLD_LIP_END * want + CLEAR) - CLEAR;
            s = Math.min(want, room / OLD_LIP_END);
        }
        if (s < want * SMALLEST) {
            return 0F;
        }
        int i = dug % SLOTS;
        x[i] = px;
        z[i] = pz;
        size[i] = s;
        dug++;
        return s;
    }

    /**
     * The ground's height at {@code (px, pz)} off the stage's pieces: the
     * flat ground, lower in a crater's bowl and higher on its lip. Craters
     * compound (the owner, 2026-12-10: "They should also compound"): where
     * bowls overlap their depths add up, to at most {@link #DEEPEST} times a
     * stick's; where none is, the highest lip. Exactly {@link #GROUND} away
     * from every crater.
     */
    public float ground(float px, float pz) {
        int n = count();
        if (n == 0) {
            return GROUND;
        }
        boolean wide = wide();
        float deep = 0F;
        float highest = 0F;
        for (int i = 0; i < n; i++) {
            float s = size[i];
            float dx = px - x[i];
            float dz = pz - z[i];
            float reach = (wide ? LIP_END * WIDE_OUT : OLD_LIP_END * MOST_OUT) * s;
            if (dx > reach || dx < -reach || dz > reach || dz < -reach) {
                continue;
            }
            float d = wide ? lattice(i, dx, dz) : dip(dx, dz, s, i);
            if (d > 0F) {
                deep += d;
            } else if (d < highest) {
                highest = d;
            }
        }
        return GROUND + (deep > 0F ? Math.min(deep, DEEPEST * (wide ? DEPTH : OLD_DEPTH)) : highest);
    }

    /** Overlapping bowls add up to at most this many times a stick's depth. */
    public static final float DEEPEST = 1.8F;

    /* -------------------------------------------- the wide craters' lattice */

    /*
     * A wide crater is chunky, as the holes in Red Faction, and each its own
     * shape (the owner, 2026-12-10: "a bit chunkier like Red Faction. A bit
     * randomized in shape, if you will. Not circles."): its mouth is a
     * polygon of SIDES straight edges, each corner a little off its share of
     * the way round and in or out by up to WIDE_RAGGED, the whole stretched
     * into an oval STRETCH_LEAST to STRETCH_MOST times as long as it is
     * wide (of the same area), turned its own way. The bowl and the lip are
     * rings of corners at these shares of the way out to the mouth, every
     * corner of a ring a little deeper or shallower than its neighbours
     * (CHUNK in the bowl, LIP_CHUNK on the lip), and the ground is the flat
     * triangles between the corners: what is drawn is exactly where the
     * wheels go.
     */
    public static final int SIDES = 14;
    static final float WIDE_RAGGED = 0.18F;
    private static final float STRETCH_LEAST = 1.3F;
    private static final float STRETCH_MOST = 1.6F;
    private static final float TURNED = 0.35F;
    private static final float CHUNK = 0.25F;
    private static final float LIP_CHUNK = 0.4F;
    /** The rings: shares of the way out to the mouth; the mouth is ring {@link #WIDE_MOUTH_RING}. */
    private static final float[] RINGS = {0F, 0.2F, 0.4F, 0.58F, 0.74F, 0.88F, 1F, 1.1F, 1.2F, 1.34F, 1.5F};
    private static final int WIDE_MOUTH_RING = 6;
    /** How many rings: a constant, as the craters are made before the arrays above are (RINGS.length). */
    private static final int WIDE_RINGS = 11;
    /** How deep each ring lies: a share of the depth in the bowl (two ledges, a floor), of the lip's height on it (below 0). */
    private static final float[] RING_DEPTH = {1F, 0.95F, 0.8F, 0.71F, 0.41F, 0.34F, 0F, -0.75F, -1F, -0.55F, 0F};
    /** The farthest a wide crater's corner reaches, as a share of {@link #MOUTH} times its size (the lip's end ring included in {@link #LIP_END}). */
    public static final float WIDE_OUT = 1.5F; // sqrt(1.6) * 1.18 = 1.49

    /*
     * Each slot's lattice, worked out from its place and size when first
     * asked for (the race's state is only x, z and size: this follows).
     */
    private final float[] keyX = new float[SLOTS];
    private final float[] keyZ = new float[SLOTS];
    private final float[] keySize = new float[SLOTS];
    /** The mouth's corners from the middle, at size 1: x then z, SIDES of each. */
    private final float[] cornerX = new float[SLOTS * SIDES];
    private final float[] cornerZ = new float[SLOTS * SIDES];
    /** Each ring's corners' depth below the flat ground (above it below 0), for the crater's size: RINGS x SIDES. */
    private final float[] nodeDepth = new float[SLOTS * WIDE_RINGS * SIDES];

    /** Brings slot {@code i}'s lattice up to date with its place and size. */
    private void shape(int i) {
        float s = size[i];
        if (keyX[i] == x[i] && keyZ[i] == z[i] && keySize[i] == s && s > 0F) {
            return;
        }
        keyX[i] = x[i];
        keyZ[i] = z[i];
        keySize[i] = s;
        int seed = seed(x[i], z[i]);
        corners(seed, cornerX, cornerZ, i * SIDES);
        for (int n = 0; n < RINGS.length; n++) {
            for (int k = 0; k < SIDES; k++) {
                float d = RING_DEPTH[n];
                if (n > 0 && n < WIDE_MOUTH_RING) {
                    d *= 1F + CHUNK * lobe(seed + 7 * n, k);
                    d *= DEPTH;
                } else if (n > WIDE_MOUTH_RING) {
                    d *= (1F + LIP_CHUNK * lobe(seed + 11 * n, k)) * LIP;
                } else {
                    d *= DEPTH;
                }
                nodeDepth[(i * RINGS.length + n) * SIDES + k] = d * s;
            }
        }
    }

    private static int seed(float px, float pz) {
        return (int) px * 73856093 ^ (int) pz * 19349663;
    }

    /** A crater dug at {@code (px, pz)}: its mouth's corners at size 1 into {@code cx, cz} from {@code at}. */
    private static void corners(int seed, float[] cx, float[] cz, int at) {
        float stretch = STRETCH_LEAST + (STRETCH_MOST - STRETCH_LEAST) * (lobe(seed, 101) * 0.5F + 0.5F);
        double turn = (lobe(seed, 103) + 1D) * StrictMath.PI;
        double along = StrictMath.sqrt(stretch);
        double across = 1D / along;
        double step = 2D * StrictMath.PI / SIDES;
        for (int k = 0; k < SIDES; k++) {
            double a = (k + TURNED * lobe(seed, 200 + k)) * step + turn;
            double c = StrictMath.cos(a);
            double sn = StrictMath.sin(a);
            // the oval's reach that way: turned into its own frame, 1 / sqrt((cos/along)^2 + (sin/across)^2)
            double u = c * StrictMath.cos(turn) + sn * StrictMath.sin(turn);
            double v = sn * StrictMath.cos(turn) - c * StrictMath.sin(turn);
            double oval = 1D / StrictMath.sqrt(u * u / (along * along) + v * v / (across * across));
            double r = MOUTH * oval * (1D + WIDE_RAGGED * lobe(seed, 300 + k));
            cx[at + k] = (float) (c * r);
            cz[at + k] = (float) (sn * r);
        }
    }

    /** How much farther than {@link #MOUTH} the farthest corner of a crater dug at {@code (px, pz)} reaches, as a share. */
    private float farthest(float px, float pz) {
        corners(seed(px, pz), farX, farZ, 0);
        float most = 0F;
        for (int k = 0; k < SIDES; k++) {
            most = Math.max(most, farX[k] * farX[k] + farZ[k] * farZ[k]);
        }
        return (float) StrictMath.sqrt(most) / MOUTH;
    }

    private final float[] farX = new float[SIDES];
    private final float[] farZ = new float[SIDES];

    /**
     * How far below the flat ground wide crater {@code i} is at
     * {@code (dx, dz)} from its middle (above it below 0): the flat triangle
     * of its lattice that holds the point. Between two of the mouth's
     * corners C and D (seen from the middle), the point is a C + b D; a + b
     * says which ring it is between, and each cell between two rings is two
     * triangles split from ring n's corner on C to ring n+1's on D.
     */
    private float lattice(int i, float dx, float dz) {
        shape(i);
        float s = size[i];
        int base = i * SIDES;
        for (int k = 0; k < SIDES; k++) {
            int k1 = (k + 1) % SIDES;
            float cx = cornerX[base + k] * s;
            float cz = cornerZ[base + k] * s;
            float ex = cornerX[base + k1] * s;
            float ez = cornerZ[base + k1] * s;
            // in the wedge from C to D (counter-clockwise, x to z)
            if (cx * dz - cz * dx < 0F || dx * ez - dz * ex < 0F) {
                continue;
            }
            float det = cx * ez - cz * ex;
            float a = (dx * ez - dz * ex) / det;
            float b = (cx * dz - cz * dx) / det;
            float u = a + b;
            if (u >= RINGS[RINGS.length - 1]) {
                return 0F;
            }
            int n = 0;
            while (u >= RINGS[n + 1]) {
                n++;
            }
            float lo = RINGS[n];
            float hi = RINGS[n + 1];
            int ring = (i * RINGS.length + n) * SIDES;
            int next = ring + SIDES;
            float hNC = nodeDepth[ring + k];
            float hND = nodeDepth[ring + k1];
            float hMC = nodeDepth[next + k];
            float hMD = nodeDepth[next + k1];
            // the corners in (a, b): ring n on C (lo, 0), on D (0, lo); ring n+1 on C (hi, 0), on D (0, hi)
            if (a * hi + b * lo - lo * hi >= 0F) {
                // the triangle of ring n on C, ring n+1 on C, ring n+1 on D
                return plane(a, b, lo, 0F, hNC, hi, 0F, hMC, 0F, hi, hMD);
            }
            return plane(a, b, lo, 0F, hNC, 0F, hi, hMD, 0F, lo, hND);
        }
        return 0F;
    }

    /** The height at {@code (a, b)} of the plane through three corners {@code (a, b, h)}. */
    private static float plane(float a, float b, float a0, float b0, float h0, float a1, float b1, float h1,
            float a2, float b2, float h2) {
        float d = (a1 - a0) * (b2 - b0) - (a2 - a0) * (b1 - b0);
        if (d == 0F) {
            return h0;
        }
        float w1 = ((a - a0) * (b2 - b0) - (a2 - a0) * (b - b0)) / d;
        float w2 = ((a1 - a0) * (b - b0) - (a - a0) * (b1 - b0)) / d;
        return h0 + w1 * (h1 - h0) + w2 * (h2 - h0);
    }

    /* ------------------------------------------- for drawing: the lattice */

    /*
     * The lattice a crater is drawn in: rings of corners round its middle,
     * each corner where the ground's facets meet. For a wide crater it is
     * its own lattice; for one of the craters of formats 10 and 11, the
     * rings and the 22 corners round it was drawn with.
     */
    private static final float[] OLD_BOWL = {0F, 0.2F, 0.38F, 0.54F, 0.68F, 0.8F, 0.9F, 1F};
    private static final float[] OLD_LIP_RINGS = {0.5F, 1F, 1.5F, 2F};
    private static final int OLD_SIDES = 22;

    /** Rings in a crater's lattice. */
    public int rings() {
        return wide() ? RINGS.length : OLD_BOWL.length + OLD_LIP_RINGS.length;
    }

    /** Corners round each ring. */
    public int sides() {
        return wide() ? SIDES : OLD_SIDES;
    }

    /** The ring of the crater's mouth, where the bowl meets the flat ground. */
    public int mouthRing() {
        return wide() ? WIDE_MOUTH_RING : OLD_BOWL.length - 1;
    }

    /** True if ring {@code n} is in the bowl (inside the mouth). */
    public boolean inBowl(int n) {
        return n < mouthRing();
    }

    /**
     * Corner {@code k} of ring {@code n} of crater {@code i}, from its
     * middle, into {@code out} (x, z); {@code k} is taken round.
     */
    public void corner(int i, int n, int k, float[] out) {
        float s = size[i];
        if (wide()) {
            shape(i);
            int at = i * SIDES + Math.floorMod(k, SIDES);
            out[0] = cornerX[at] * RINGS[n] * s;
            out[1] = cornerZ[at] * RINGS[n] * s;
            return;
        }
        double a = Math.floorMod(k, OLD_SIDES) * 2D * Math.PI / OLD_SIDES;
        float c = (float) Math.cos(a);
        float sn = (float) Math.sin(a);
        float r = n < OLD_BOWL.length ? OLD_BOWL[n] * OLD_MOUTH
                : OLD_MOUTH + OLD_LIP_RINGS[n - OLD_BOWL.length] * 0.5F * (OLD_LIP_END - OLD_MOUTH);
        float out1 = outline(i, c, sn);
        out[0] = c * r * s * out1;
        out[1] = sn * r * s * out1;
    }

    /** How far out crater {@code i}'s mouth reaches, on average, units. */
    public float mouth(int i) {
        return (wide() ? MOUTH : OLD_MOUTH) * size[i];
    }

    /** How far out crater {@code i}'s crest reaches at most, units. */
    public float crest(int i) {
        return wide() ? CREST * size[i] * farthestOf(i) : OLD_CREST * size[i] * MOST_OUT;
    }

    /** How far out crater {@code i}'s lip reaches at most, units: past it the ground is flat. */
    public float reach(int i) {
        return wide() ? LIP_END * size[i] * farthestOf(i) : OLD_LIP_END * size[i] * MOST_OUT;
    }

    /** Crater {@code i}'s farthest corner, as a share of {@link #MOUTH}. */
    private float farthestOf(int i) {
        shape(i);
        float most = 0F;
        for (int k = 0; k < SIDES; k++) {
            int at = i * SIDES + k;
            most = Math.max(most, cornerX[at] * cornerX[at] + cornerZ[at] * cornerZ[at]);
        }
        return (float) StrictMath.sqrt(most) / MOUTH;
    }

    /* ------------------------------------------ the craters of 2026-12-02 */

    /**
     * The craters of formats 10 and 11 are chunky, as the holes in Red
     * Faction: their outline is ragged, its radius out by up to this share
     * and in by as much in {@link #LOBES} straight-edged lobes round it,
     * each crater its own; and the bowl's wall stands in {@link #TERRACES}
     * ledges, this share of its depth in steps, the rest the smooth bowl.
     */
    public static final float RAGGED = 0.16F;
    public static final int LOBES = 11;
    public static final int TERRACES = 3;
    public static final float STEPPED = 0.45F;
    /** The farthest such a ragged outline reaches, as a share of a round one's. */
    public static final float MOST_OUT = 1F + RAGGED;

    /**
     * How far out crater {@code i}'s outline reaches towards {@code (dx, dz)}
     * from its middle, as a share of a round one's (the craters of formats
     * 10 and 11): from 1 - {@link #RAGGED} to 1 + {@link #RAGGED}, straight
     * between its lobes' corners. Its own, from where it was dug, so the
     * same every run.
     */
    public float outline(int i, float dx, float dz) {
        if (dx == 0F && dz == 0F) {
            return 1F;
        }
        double turn = (StrictMath.atan2(dz, dx) / (2D * StrictMath.PI) + 1D) * LOBES;
        int k = (int) turn;
        float t = (float) (turn - k);
        int seed = seed(x[i], z[i]);
        float a = lobe(seed, k % LOBES);
        float b = lobe(seed, (k + 1) % LOBES);
        return 1F + RAGGED * (a + (b - a) * t);
    }

    /** Lobe {@code k}'s reach, -1 to 1, for a crater of {@code seed}. */
    private static float lobe(int seed, int k) {
        int h = seed ^ k * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return (h & 0xffff) / 32767.5F - 1F;
    }

    /** How far below the flat ground crater {@code i} (size {@code s}) is at {@code (dx, dz)} from its middle: {@link #dip(float, float)} along its ragged outline. */
    private float dip(float dx, float dz, float s, int i) {
        float r = (float) StrictMath.sqrt(dx * dx + dz * dz);
        return dip(r / outline(i, dx, dz), s);
    }

    /**
     * How far below the flat ground a crater of formats 10 and 11, of size
     * {@code s}, is at {@code r} from its middle: its bowl's depth inside
     * its mouth (a curve, deepest in the middle), below 0 on its lip
     * (raised), 0 past it.
     */
    static float dip(float r, float s) {
        if (s <= 0F) {
            return 0F;
        }
        float mouth = OLD_MOUTH * s;
        if (r < mouth) {
            float t = r / mouth;
            float smooth = 1F - t * t;
            // in ledges: flat for most of each step, then a steep riser down to the next
            float q = smooth * TERRACES;
            int ledge = (int) q;
            float rise = Math.max(0F, Math.min(1F, (q - ledge - 0.7F) / 0.3F));
            float stepped = (ledge + rise * rise * (3F - 2F * rise)) / TERRACES;
            return OLD_DEPTH * s * ((1F - STEPPED) * smooth + STEPPED * stepped);
        }
        float crest = OLD_CREST * s;
        if (r < crest) {
            float t = (r - mouth) / (crest - mouth);
            return -OLD_LIP * s * (2F * t - t * t);
        }
        float end = OLD_LIP_END * s;
        if (r < end) {
            float t = (r - crest) / (end - crest);
            return -OLD_LIP * s * (1F - t * t * (3F - 2F * t));
        }
        return 0F;
    }

    /* ---------------------------------------------------------- finding */

    /**
     * The crater {@code i} whose middle is within {@code near} of
     * {@code (px, pz)}, the nearest; -1 if none.
     */
    public int at(float px, float pz, float near) {
        int found = -1;
        float least = near * near;
        for (int i = 0; i < count(); i++) {
            float dx = px - x[i];
            float dz = pz - z[i];
            float d = dx * dx + dz * dz;
            if (d <= least) {
                least = d;
                found = i;
            }
        }
        return found;
    }

    /** True if a crater's lip, or {@code margin} round it, reaches {@code (px, pz)}. */
    public boolean near(float px, float pz, float margin) {
        float most = wide() ? LIP_END * WIDE_OUT : OLD_LIP_END * MOST_OUT;
        for (int i = 0; i < count(); i++) {
            float dx = px - x[i];
            float dz = pz - z[i];
            float r = most * size[i] + margin;
            if (dx * dx + dz * dz < r * r) {
                return true;
            }
        }
        return false;
    }

    /**
     * The way round the craters for a computer driver at {@code (px, pz)}
     * heading for {@code aim} degrees (the game's: 0 along z, 90 towards
     * -x): the nearest crater within {@code look} ahead that the way would
     * cross is passed by its nearer side, wide of its crest. Returns the
     * heading to take, {@code aim} itself if no crater is in the way.
     */
    public int around(float px, float pz, int aim, float look, float wide) {
        int n = count();
        if (n == 0) {
            return aim;
        }
        double a = StrictMath.toRadians(aim);
        float fx = (float) -StrictMath.sin(a);
        float fz = (float) StrictMath.cos(a);
        int nearest = -1;
        float nearestAhead = look;
        float side = 0F;
        float nearestR = 0F;
        for (int i = 0; i < n; i++) {
            float dx = x[i] - px;
            float dz = z[i] - pz;
            float ahead = dx * fx + dz * fz;
            float across = dx * fz - dz * fx;
            float r = (wide() ? crest(i) : OLD_CREST * size[i]) + wide;
            if (ahead > 0F && ahead < nearestAhead && Math.abs(across) < r && dx * dx + dz * dz > r * r) {
                nearest = i;
                nearestAhead = ahead;
                side = across;
                nearestR = r;
            }
        }
        if (nearest < 0) {
            return aim;
        }
        float dx = x[nearest] - px;
        float dz = z[nearest] - pz;
        float d = (float) StrictMath.sqrt(dx * dx + dz * dz);
        int toMiddle = (int) StrictMath.round(StrictMath.toDegrees(StrictMath.atan2(-dx, dz)));
        int off = (int) StrictMath.ceil(StrictMath.toDegrees(StrictMath.asin(Math.min(1F, nearestR / d))));
        // its middle lies towards +x of the way (across above 0) or -x: pass it on the other side
        return side >= 0F ? toMiddle + off : toMiddle - off;
    }
}
