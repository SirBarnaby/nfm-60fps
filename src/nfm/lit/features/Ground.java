package nfm.lit.features;

/**
 * What the ground is at a place on the race's stage, for the debris that is
 * thrown and stays ({@link Strewn}) and the craters' look: the floor a piece
 * falling there lands on (the flat ground with its craters and the snow's
 * bed, a level piece's top, or a ramp's slope) and the kind of ground it is
 * (road, grass, dirt, snow) with its colour. Built from the stage's pieces
 * when a race starts; drawing-only, never part of a race.
 */
public final class Ground {

    /** The race's ground. */
    public static final Ground RACE = new Ground();

    public static final int ROAD = 0;
    public static final int GRASS = 1;
    public static final int DIRT = 2;
    public static final int SNOW = 3;
    /** The kinds' names, for the logs and the checks. */
    public static final String[] NAMES = {"road", "grass", "dirt", "snow"};

    /** A piece's top within this above the falling point still catches it (it fell onto it this tick). */
    static final float CATCH = 40F;
    private static final float CELL = 640F;
    /** Snow's white: the thrown snow, a crater's snowy lip and the snow settling in its bowl. */
    public static final int SNOW_RGB = 0xEEF1F6;

    private RaceView race;
    private int groundRgb = 0x6E7A4A;
    private float minX;
    private float minZ;
    private int nx;
    private int nz;
    /** The pieces in each cell, in the stage's order: cell {@code k}'s from {@code first[k]} to {@code first[k + 1]}. */
    private int[] first = new int[1];
    private int[] list = new int[0];
    private int[] fill = new int[0];
    /** Each piece's slope: how much its top's height grows for a unit along x and along z. */
    private float[] slopeX = new float[0];
    private float[] slopeZ = new float[0];
    /** After {@link #floor}: the flat ground's surface there (its craters, the snow's bed), whatever the floor was. */
    public float flat;

    /** A race on {@code r}'s stage starts. */
    public void start(RaceView r) {
        race = r;
        groundRgb = r.groundColor & 0xffffff;
        int n = usable(r);
        if (n == 0) {
            nx = 0;
            nz = 0;
            return;
        }
        if (slopeX.length < n) {
            slopeX = new float[n];
            slopeZ = new float[n];
        }
        for (int p = 0; p < n; p++) {
            slopeX[p] = r.pieceXY[p] == 0 ? 0F : (float) Math.tan(Math.toRadians(r.pieceXY[p]));
            slopeZ[p] = r.pieceZY[p] == 0 ? 0F : (float) Math.tan(Math.toRadians(r.pieceZY[p]));
        }
        float maxX = -Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;
        minX = Float.MAX_VALUE;
        minZ = Float.MAX_VALUE;
        for (int p = 0; p < n; p++) {
            minX = Math.min(minX, r.pieceX[p] - r.pieceRadX[p]);
            minZ = Math.min(minZ, r.pieceZ[p] - r.pieceRadZ[p]);
            maxX = Math.max(maxX, r.pieceX[p] + r.pieceRadX[p]);
            maxZ = Math.max(maxZ, r.pieceZ[p] + r.pieceRadZ[p]);
        }
        nx = Math.max(1, (int) ((maxX - minX) / CELL) + 1);
        nz = Math.max(1, (int) ((maxZ - minZ) / CELL) + 1);
        if (first.length < nx * nz + 1) {
            first = new int[nx * nz + 1];
            fill = new int[nx * nz];
        }
        java.util.Arrays.fill(first, 0, nx * nz + 1, 0);
        int total = 0;
        for (int pass = 0; pass < 2; pass++) {
            for (int p = 0; p < n; p++) {
                int x0 = cellX(r.pieceX[p] - r.pieceRadX[p]);
                int x1 = cellX(r.pieceX[p] + r.pieceRadX[p]);
                int z0 = cellZ(r.pieceZ[p] - r.pieceRadZ[p]);
                int z1 = cellZ(r.pieceZ[p] + r.pieceRadZ[p]);
                for (int cz = z0; cz <= z1; cz++) {
                    for (int cx = x0; cx <= x1; cx++) {
                        int k = cz * nx + cx;
                        if (pass == 0) {
                            first[k + 1]++;
                            total++;
                        } else {
                            list[fill[k]++] = p;
                        }
                    }
                }
            }
            if (pass == 0) {
                for (int k = 0; k < nx * nz; k++) {
                    first[k + 1] += first[k];
                }
                if (list.length < total) {
                    list = new int[total];
                }
                System.arraycopy(first, 0, fill, 0, nx * nz);
            }
        }
    }

    /** The race is over: nothing is known of the ground until the next starts. */
    public void stop() {
        race = null;
        nx = 0;
        nz = 0;
    }

    /** The pieces whose every array is filled (a check may give fewer colours than pieces). */
    private static int usable(RaceView r) {
        int n = Math.min(r.pieces, Math.min(r.pieceX.length, r.pieceRadZ.length));
        return Math.min(n, Math.min(r.pieceXY.length, r.pieceZY.length));
    }

    private int cellX(float x) {
        return Math.max(0, Math.min(nx - 1, (int) ((x - minX) / CELL)));
    }

    private int cellZ(float z) {
        return Math.max(0, Math.min(nz - 1, (int) ((z - minZ) / CELL)));
    }

    /** The cell holding {@code (x, z)}, or -1 off the stage's pieces. */
    private int cell(float x, float z) {
        if (nx == 0 || x < minX || z < minZ) {
            return -1;
        }
        int cx = (int) ((x - minX) / CELL);
        int cz = (int) ((z - minZ) / CELL);
        return cx >= nx || cz >= nz ? -1 : cz * nx + cx;
    }

    /** True if piece {@code p} holds {@code (x, z)} in its box. */
    private boolean holds(int p, float x, float z) {
        return Math.abs(x - race.pieceX[p]) < race.pieceRadX[p] && Math.abs(z - race.pieceZ[p]) < race.pieceRadZ[p];
    }

    private boolean wall(int p) {
        return Math.abs(race.pieceXY[p]) == 90 || Math.abs(race.pieceZY[p]) == 90;
    }

    /**
     * The floor a piece falling at {@code (x, y, z)} (y grows downwards) lies
     * on: the highest top of a level piece or ramp under it, or caught just
     * above it, else the flat ground with its craters under the snow's bed.
     * The floor's slope goes into {@code tilt}: how much its height grows
     * for a unit along x ({@code tilt[0]}) and along z ({@code tilt[1]}).
     */
    public float floor(float x, float y, float z, float[] tilt) {
        tilt[0] = 0F;
        tilt[1] = 0F;
        float best = Weather.surface(x, z);
        flat = best;
        int k = cell(x, z);
        if (k < 0) {
            return best;
        }
        for (int at = first[k]; at < first[k + 1]; at++) {
            int p = list[at];
            if (wall(p) || !holds(p, x, z)) {
                continue;
            }
            int xy = race.pieceXY[p];
            int zy = race.pieceZY[p];
            if (xy == 0 && zy == 0 && race.pieceY[p] == Craters.GROUND) {
                continue; // a road on the flat ground: the ground's own height, its craters and snow
            }
            float gx = slopeX[p];
            float gz = slopeZ[p];
            float top = race.pieceY[p] + (x - race.pieceX[p]) * gx + (z - race.pieceZ[p]) * gz;
            if (top < best && top >= y - CATCH) {
                best = top;
                tilt[0] = gx;
                tilt[1] = gz;
            }
        }
        return best;
    }

    /** The last level piece or ramp (in the stage's order) holding {@code (x, z)}, as a wheel finds it; -1 off every piece. */
    public int piece(float x, float z) {
        int k = cell(x, z);
        int found = -1;
        if (k < 0) {
            return found;
        }
        for (int at = first[k]; at < first[k + 1]; at++) {
            int p = list[at];
            if (!wall(p) && holds(p, x, z) && p > found) {
                found = p;
            }
        }
        return found;
    }

    /** The kind of ground at {@code (x, z)}: {@link #ROAD}, {@link #GRASS}, {@link #DIRT} or {@link #SNOW}. */
    public int kind(float x, float z) {
        if (Weather.snowing()) {
            return SNOW;
        }
        if (race == null) {
            return DIRT;
        }
        int p = piece(x, z);
        int surface = p >= 0 && p < race.pieceSurface.length ? race.pieceSurface[p] : 1;
        if (p >= 0 && surface == 0) {
            return ROAD;
        }
        return green(rgbOff(p)) ? GRASS : DIRT;
    }

    /**
     * The colour of the ground at {@code (x, z)}: the piece's, the stage's
     * ground off every piece, the snow in snow; {@code unknown} while no
     * race's stage is known.
     */
    public int rgb(float x, float z, int unknown) {
        if (Weather.snowing()) {
            return SNOW_RGB;
        }
        return race == null ? unknown : rgbOff(piece(x, z));
    }

    private int rgbOff(int p) {
        return p >= 0 && p < race.pieceRgb.length ? race.pieceRgb[p] & 0xffffff : groundRgb;
    }

    /** Green rather than earth: a grass colour. */
    static boolean green(int rgb) {
        int r = rgb >> 16 & 0xff;
        int g = rgb >> 8 & 0xff;
        int b = rgb & 0xff;
        return g > r + 6 && g > b + 6;
    }
}
