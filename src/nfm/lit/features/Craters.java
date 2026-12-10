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
     * A crater of size 1 (a dynamite stick), units (60 to a metre): its bowl
     * this deep and this wide to its mouth, its lip rising this high to its
     * crest and down to the flat ground again. The bowl's wall runs on into
     * the lip as steeply as it reached the mouth. A bomb's is half the
     * size, a wreck's three quarters.
     */
    public static final float DEPTH = 100F;
    public static final float MOUTH = 280F;
    public static final float CREST = 350F;
    public static final float LIP_END = 440F;
    public static final float LIP = 25F;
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
     * An explosion of size {@code want} goes off at {@code (px, pz)} over
     * ground at {@code ground}: on the flat ground, or in a crater, it digs
     * one, as big as fits between the stage's pieces there (none if too
     * little does). Inside the race tick, and only by the rules of
     * 2026-12-02 ({@link Features#CRATERS}). Returns the size dug, 0
     * for none.
     */
    public float dig(RaceTick race, float px, float pz, float ground, float want) {
        if (!Features.rule(Features.CRATERS) || ground < GROUND - 0.5F && !near(px, pz, 0F)) {
            return 0F; // a race recorded before craters were dug, or a raised road, a ramp, a roof (a crater's lip is ground)
        }
        float room = race.clearOfPieces(px, pz, LIP_END * want + CLEAR) - CLEAR;
        float s = Math.min(want, room / LIP_END);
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
        float deep = 0F;
        float highest = 0F;
        for (int i = 0; i < n; i++) {
            float s = size[i];
            float dx = px - x[i];
            float dz = pz - z[i];
            float reach = LIP_END * s * MOST_OUT;
            if (dx > reach || dx < -reach || dz > reach || dz < -reach) {
                continue;
            }
            float d = dip(dx, dz, s, i);
            if (d > 0F) {
                deep += d;
            } else if (d < highest) {
                highest = d;
            }
        }
        return GROUND + (deep > 0F ? Math.min(deep, DEEPEST * DEPTH) : highest);
    }

    /** Overlapping bowls add up to at most this many times a stick's depth. */
    public static final float DEEPEST = 1.8F;
    /**
     * A crater is chunky, as the holes in Red Faction (the owner, 2026-12-10:
     * "Take as inspiratoin the chunky Red Faction 1 explosion holes"): its
     * outline is ragged, its radius out by up to this share and in by as much
     * in {@link #LOBES} straight-edged lobes round it, each crater its own;
     * and its bowl's wall stands in {@link #TERRACES} ledges, this share of
     * its depth in steps, the rest the smooth bowl.
     */
    public static final float RAGGED = 0.16F;
    public static final int LOBES = 11;
    public static final int TERRACES = 3;
    public static final float STEPPED = 0.45F;
    /** The farthest a ragged outline reaches, as a share of a round one's. */
    public static final float MOST_OUT = 1F + RAGGED;

    /**
     * How far out crater {@code i}'s outline reaches towards {@code (dx, dz)}
     * from its middle, as a share of a round one's: from 1 - {@link #RAGGED}
     * to 1 + {@link #RAGGED}, straight between its lobes' corners. Its own,
     * from where it was dug, so the same every run.
     */
    public float outline(int i, float dx, float dz) {
        if (dx == 0F && dz == 0F) {
            return 1F;
        }
        double turn = (StrictMath.atan2(dz, dx) / (2D * StrictMath.PI) + 1D) * LOBES;
        int k = (int) turn;
        float t = (float) (turn - k);
        int seed = (int) x[i] * 73856093 ^ (int) z[i] * 19349663;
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
        for (int i = 0; i < count(); i++) {
            float dx = px - x[i];
            float dz = pz - z[i];
            float r = LIP_END * size[i] * MOST_OUT + margin;
            if (dx * dx + dz * dz < r * r) {
                return true;
            }
        }
        return false;
    }

    /**
     * How far below the flat ground a crater of size {@code s} is at
     * {@code r} from its middle: its bowl's depth inside its mouth (a
     * curve, deepest in the middle), below 0 on its lip (raised), 0 past it.
     */
    public static float dip(float r, float s) {
        if (s <= 0F) {
            return 0F;
        }
        float mouth = MOUTH * s;
        if (r < mouth) {
            float t = r / mouth;
            float smooth = 1F - t * t;
            // in ledges: flat for most of each step, then a steep riser down to the next
            float q = smooth * TERRACES;
            int ledge = (int) q;
            float rise = Math.max(0F, Math.min(1F, (q - ledge - 0.7F) / 0.3F));
            float stepped = (ledge + rise * rise * (3F - 2F * rise)) / TERRACES;
            return DEPTH * s * ((1F - STEPPED) * smooth + STEPPED * stepped);
        }
        float crest = CREST * s;
        if (r < crest) {
            float t = (r - mouth) / (crest - mouth);
            return -LIP * s * (2F * t - t * t);
        }
        float end = LIP_END * s;
        if (r < end) {
            float t = (r - crest) / (end - crest);
            return -LIP * s * (1F - t * t * (3F - 2F * t));
        }
        return 0F;
    }

    /**
     * The way round the craters for a computer driver at {@code (px, pz)}
     * heading for {@code aim} degrees (the game's: 0 along z, 90 towards
     * -x): the nearest crater within {@code look} ahead that the way would
     * cross is passed by its nearer side, wide of its lip. Returns the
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
        for (int i = 0; i < n; i++) {
            float dx = x[i] - px;
            float dz = z[i] - pz;
            float ahead = dx * fx + dz * fz;
            float across = dx * fz - dz * fx;
            float r = CREST * size[i] + wide;
            if (ahead > 0F && ahead < nearestAhead && Math.abs(across) < r && dx * dx + dz * dz > r * r) {
                nearest = i;
                nearestAhead = ahead;
                side = across;
            }
        }
        if (nearest < 0) {
            return aim;
        }
        float dx = x[nearest] - px;
        float dz = z[nearest] - pz;
        float d = (float) StrictMath.sqrt(dx * dx + dz * dz);
        float r = CREST * size[nearest] + wide;
        int toMiddle = (int) StrictMath.round(StrictMath.toDegrees(StrictMath.atan2(-dx, dz)));
        int off = (int) StrictMath.ceil(StrictMath.toDegrees(StrictMath.asin(Math.min(1F, r / d))));
        // its middle lies towards +x of the way (across above 0) or -x: pass it on the other side
        return side >= 0F ? toMiddle + off : toMiddle - off;
    }
}
