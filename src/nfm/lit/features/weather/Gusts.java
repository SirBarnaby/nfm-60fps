package nfm.lit.features.weather;

import nfm.lit.features.Dice;

/**
 * The wind of the race (weather, "Rain and snow have more oomph"; the
 * owner, 2026-12-10: "Wind should carry snow a bit, it should move
 * snowfall, and wind should be dynamic so if I hear it then it happens"):
 * it rises and falls through a race, from lulls near still to gusts several
 * times a minute, and veers from side to side about the race's own wind
 * ({@link nfm.lit.features.Wind}). Everything the weather shows and plays
 * of the wind reads it here at the same tick: how hard the rain or snow
 * comes down, how far and which way it is carried, the snow blown off the
 * bed, and the wind's sound.
 * <p>
 * How hard it blows and which way are a formula of the tick alone, the
 * race's seed setting their slow waves, so a race replayed blows the same.
 * What it has carried by a tick ({@link #carried}) is the sum of every
 * tick's push from the race's start, kept as it is first asked for: it too
 * follows from the seed and the tick alone, so it is the same on playback
 * and after a rollback, whichever tick is asked first.
 */
final class Gusts {

    /** The most the wind veers either side of the race's own wind, radians (50 degrees). */
    static final float VEER = (float) Math.toRadians(50D);
    /** The three waves of the strength, as shares of the whole; a lull is under {@link #LULL}, a gust over {@link #GUST}. */
    private static final double[] WEIGHT = {1D, 0.75D, 0.9D};
    static final float LULL = 0.2F;
    static final float GUST = 0.7F;

    private final double[] w = new double[3];
    private final double[] p = new double[3];
    private double turnW1;
    private double turnP1;
    private double turnW2;
    private double turnP2;
    /** Per tick from the race's start, added up: the strength, and the push's way, plain and times the strength. */
    private static final int STRENGTH = 0;
    private static final int COS = 1;
    private static final int SIN = 2;
    private static final int COS_STRONG = 3;
    private static final int SIN_STRONG = 4;
    private double[][] sums = new double[5][0];
    /** How many ticks' sums are known (the first, the race's start, is 0). */
    private int known;

    /** The wind of the race started from {@code seed}. */
    void start(long seed) {
        Dice dice = new Dice(seed, "weather gusts");
        // waves of about 7, 17 and 41 seconds: lulls and gusts several times a minute, a long swell under them
        w[0] = 2D * Math.PI / (19D * dice.between(6F, 8.5F));
        w[1] = 2D * Math.PI / (19D * dice.between(14F, 20F));
        w[2] = 2D * Math.PI / (19D * dice.between(34F, 48F));
        for (int k = 0; k < 3; k++) {
            p[k] = dice.between(0F, 6.2832F);
        }
        // the way it blows swings over about 25 and 60 seconds
        turnW1 = 2D * Math.PI / (19D * dice.between(20F, 30F));
        turnW2 = 2D * Math.PI / (19D * dice.between(45F, 70F));
        turnP1 = dice.between(0F, 6.2832F);
        turnP2 = dice.between(0F, 6.2832F);
        known = 1;
        sums = new double[5][19 * 60 * 4];
    }

    /** How hard the wind blows {@code tick} ticks into the race: 0 (a lull) to 1 (a gust's peak). */
    float at(double tick) {
        double wave = 0D;
        for (int k = 0; k < 3; k++) {
            wave += WEIGHT[k] * Math.sin(w[k] * tick + p[k]);
        }
        // from -1 to 1, mostly within 0.6 either way: pushed through a curve that holds the lulls near still and
        // the gusts near full, with quick rises and falls between
        double v = 0.5D + 0.95D * wave / (WEIGHT[0] + WEIGHT[1] + WEIGHT[2]);
        v = Math.max(0D, Math.min(1D, (v - 0.22D) / 0.56D));
        return (float) (v * v * (3D - 2D * v));
    }

    /** How far the wind has veered {@code tick} ticks into the race from the race's own wind, radians (to its left is +). */
    float turn(double tick) {
        return (float) (VEER * (0.68D * Math.sin(turnW1 * tick + turnP1) + 0.32D * Math.sin(turnW2 * tick + turnP2)));
    }

    /** {@link #at} added up from the race's start to {@code tick}. */
    double sum(double tick) {
        return between(STRENGTH, tick, at(Math.floor(Math.max(0D, tick))));
    }

    /**
     * How far the wind has carried something it pushes {@code (dx, dz)} a
     * tick in a lull and {@code reach} times that more at a gust's peak,
     * along x and z, from the race's start to {@code tick}, into
     * {@code out[0..1]}: each tick's push turned as the wind was then.
     */
    void carried(double tick, float reach, float dx, float dz, double[] out) {
        double at = Math.max(0D, tick);
        int n = (int) Math.floor(at);
        double s = at(n);
        double a = turn(n);
        double c = between(COS, at, Math.cos(a)) + reach * between(COS_STRONG, at, s * Math.cos(a));
        double t = between(SIN, at, Math.sin(a)) + reach * between(SIN_STRONG, at, s * Math.sin(a));
        out[0] = dx * c - dz * t;
        out[1] = dz * c + dx * t;
    }

    /** The push {@code (dx, dz)} turned as the wind is at {@code tick}, into {@code out[0..1]} (its strength left out). */
    void way(double tick, float dx, float dz, float[] out) {
        double a = turn(tick);
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        out[0] = dx * c - dz * s;
        out[1] = dz * c + dx * s;
    }

    /** Running sum {@code row} at {@code tick}: the whole ticks' part, kept, and the share of the tick it is in of {@code now}. */
    private double between(int row, double tick, double now) {
        double at = Math.max(0D, tick);
        int n = (int) Math.floor(at);
        fill(n);
        return sums[row][n] + (at - n) * now;
    }

    /** Adds up the ticks not yet known, up to {@code n}. */
    private void fill(int n) {
        if (n < known) {
            return;
        }
        if (n >= sums[0].length) {
            int size = Math.max(n + 1, sums[0].length * 2);
            for (int row = 0; row < sums.length; row++) {
                sums[row] = java.util.Arrays.copyOf(sums[row], size);
            }
        }
        for (int k = known - 1; k < n; k++) {
            double s = at(k);
            double a = turn(k);
            double c = Math.cos(a);
            double t = Math.sin(a);
            sums[STRENGTH][k + 1] = sums[STRENGTH][k] + s;
            sums[COS][k + 1] = sums[COS][k] + c;
            sums[SIN][k + 1] = sums[SIN][k] + t;
            sums[COS_STRONG][k + 1] = sums[COS_STRONG][k] + s * c;
            sums[SIN_STRONG][k + 1] = sums[SIN_STRONG][k] + s * t;
        }
        known = n + 1;
    }
}
