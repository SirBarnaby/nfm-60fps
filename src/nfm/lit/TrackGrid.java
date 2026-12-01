package nfm.lit;

/**
 * Where the track's collision boxes lie, by square cells across x and z, so a
 * car looks only at the pieces near it instead of every piece on the stage.
 * It changes nothing a race does: a piece no cell near the car lists cannot
 * reach the car, and the pieces it does list are taken in the stage's own
 * order, as the full search took them. It is worked out again from the
 * pieces when a stage loads ({@link #forget}) or gains pieces, and holds no
 * race state of its own (the race never moves a piece).
 */
final class TrackGrid {

    /** Cells at least this wide: a car is a few hundred units across. */
    private static final int LEAST_CELL = 1024;
    /** At most this many cells a side, however large the stage. */
    private static final int MOST_CELLS = 96;

    /* the last two tracks asked for (the race's, and any other a model was made with), most recent first */
    private static TrackGrid current;
    private static TrackGrid other;

    private final Trackers of;
    private final int madeFrom;
    private final double originX;
    private final double originZ;
    private final double cell;
    private final int across;
    private final int down;
    /** Each cell's pieces, lowest first. */
    private final int[][] pieces;
    /** Every piece, in order. */
    private final int[] every;

    /** The pieces near the box last asked for, lowest first: {@link #nearCount} of them. */
    final int[] near;
    int nearCount;
    private final int[] seen;
    private int seenStamp;
    /** The cells the last box asked for covered. */
    private int fromX;
    private int toX;
    private int fromZ;
    private int toZ;

    private TrackGrid(Trackers t) {
        of = t;
        madeFrom = t.nt;
        int count = t.nt;
        double lowX = Double.POSITIVE_INFINITY;
        double highX = Double.NEGATIVE_INFINITY;
        double lowZ = Double.POSITIVE_INFINITY;
        double highZ = Double.NEGATIVE_INFINITY;
        for (int p = 0; p < count; p++) {
            lowX = Math.min(lowX, (double) (t.x[p] - t.radx[p]));
            highX = Math.max(highX, (double) (t.x[p] + t.radx[p]));
            lowZ = Math.min(lowZ, (double) (t.z[p] - t.radz[p]));
            highZ = Math.max(highZ, (double) (t.z[p] + t.radz[p]));
        }
        if (count == 0) {
            lowX = highX = lowZ = highZ = 0D;
        }
        double span = Math.max(highX - lowX, highZ - lowZ);
        cell = Math.max(LEAST_CELL, Math.ceil(span / MOST_CELLS));
        originX = lowX;
        originZ = lowZ;
        across = Math.max(1, (int) ((highX - lowX) / cell) + 1);
        down = Math.max(1, (int) ((highZ - lowZ) / cell) + 1);
        int[] sizes = new int[across * down];
        for (int p = 0; p < count; p++) {
            for (int cz = cellZ(t.z[p] - t.radz[p]); cz <= cellZ(t.z[p] + t.radz[p]); cz++) {
                for (int cx = cellX(t.x[p] - t.radx[p]); cx <= cellX(t.x[p] + t.radx[p]); cx++) {
                    sizes[cz * across + cx]++;
                }
            }
        }
        pieces = new int[across * down][];
        for (int c = 0; c < pieces.length; c++) {
            pieces[c] = new int[sizes[c]];
            sizes[c] = 0;
        }
        for (int p = 0; p < count; p++) {
            for (int cz = cellZ(t.z[p] - t.radz[p]); cz <= cellZ(t.z[p] + t.radz[p]); cz++) {
                for (int cx = cellX(t.x[p] - t.radx[p]); cx <= cellX(t.x[p] + t.radx[p]); cx++) {
                    int c = cz * across + cx;
                    pieces[c][sizes[c]++] = p; // in the stage's order, so lowest first
                }
            }
        }
        every = new int[count];
        for (int p = 0; p < count; p++) {
            every[p] = p;
        }
        near = new int[Math.max(1, count)];
        seen = new int[Math.max(1, count)];
    }

    /** The grid for {@code t}, worked out again if its pieces are not the ones it was made from. Game thread only. */
    static TrackGrid of(Trackers t) {
        TrackGrid g = current;
        if (g != null && g.of == t && g.madeFrom == t.nt) {
            return g;
        }
        TrackGrid o = other;
        if (o != null && o.of == t && o.madeFrom == t.nt) {
            other = g;
            current = o;
            return o;
        }
        other = g != null && g.of == t ? other : g; // an out-of-date grid of the same track goes
        current = new TrackGrid(t);
        return current;
    }

    /** A stage is loading: its pieces are new, so the grids are made again when next asked for. */
    static void forget() {
        current = null;
        other = null;
    }

    /** As {@link #at(float, float)}, for a point in whole units. */
    int[] at(int x, int z) {
        return pieces[cellZ(z) * across + cellX(x)];
    }

    private int cellX(double x) {
        return clamp((int) Math.floor((x - originX) / cell), across);
    }

    private int cellZ(double z) {
        return clamp((int) Math.floor((z - originZ) / cell), down);
    }

    private static int clamp(int c, int cells) {
        return c < 0 ? 0 : Math.min(c, cells - 1);
    }

    /**
     * The pieces of the cells under the box from {@code lowX}, {@code lowZ}
     * to {@code highX}, {@code highZ} into {@link #near}, lowest first, each
     * once. Every piece whose box shares a point with that box is among them.
     *
     * @return false if the box is no box (not at a number), and nothing was found
     */
    boolean findNear(float lowX, float highX, float lowZ, float highZ) {
        if (!(lowX <= highX && lowZ <= highZ) || Float.isInfinite(lowX) || Float.isInfinite(highX)
                || Float.isInfinite(lowZ) || Float.isInfinite(highZ)) {
            return false;
        }
        fromX = cellX(lowX);
        toX = cellX(highX);
        fromZ = cellZ(lowZ);
        toZ = cellZ(highZ);
        if (++seenStamp == 0) {
            java.util.Arrays.fill(seen, 0);
            seenStamp = 1;
        }
        int found = 0;
        boolean single = fromX == toX && fromZ == toZ;
        for (int cz = fromZ; cz <= toZ; cz++) {
            for (int cx = fromX; cx <= toX; cx++) {
                for (int p : pieces[cz * across + cx]) {
                    if (single) {
                        near[found++] = p;
                    } else if (seen[p] != seenStamp) {
                        seen[p] = seenStamp;
                        near[found++] = p;
                    }
                }
            }
        }
        if (!single) {
            java.util.Arrays.sort(near, 0, found);
        }
        nearCount = found;
        return true;
    }

    /** True if the box lies within the cells the last {@link #findNear} covered, so its pieces are still all the near ones. */
    boolean stillNear(float lowX, float highX, float lowZ, float highZ) {
        if (!(lowX <= highX && lowZ <= highZ) || Float.isInfinite(lowX) || Float.isInfinite(highX)
                || Float.isInfinite(lowZ) || Float.isInfinite(highZ)) {
            return false;
        }
        return cellX(lowX) >= fromX && cellX(highX) <= toX && cellZ(lowZ) >= fromZ && cellZ(highZ) <= toZ;
    }

    /**
     * The pieces of the one cell under the point {@code x}, {@code z}: every
     * piece whose box holds the point is there. A point at no number gets
     * every piece, as the full search looked at them (a test of it against a
     * box can come out either way).
     */
    int[] at(float x, float z) {
        if (Float.isNaN(x) || Float.isNaN(z)) {
            return every;
        }
        return pieces[cellZ(z) * across + cellX(x)];
    }
}
