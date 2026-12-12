package nfm.lit.features.physx;

/**
 * The shapes a loose PhysX piece has (physx, "Pieces and particles come in
 * different shapes"; the owner, 2026-12-12: "all physics particles right
 * now seem to be squares ... perhaps we should even use a bit different
 * shapes"): a wedge (a chunk broken off), a shard (a splinter of four
 * faces), a plate (a panel knocked off a car, a thin triangle), and the box
 * the pieces were before, kept for where PhysX cannot make the others. A
 * shape is its corners, each between -1 and 1 along x, y and z (a piece
 * scales them by its half sizes), and its faces, each wound so that
 * {@code (b - a) x (c - a)} of its first three corners points out of it.
 * PhysX collides with the same corners ({@link PhysWorld}), so a piece
 * tumbles and comes to rest on the faces it is drawn with.
 */
final class PieceShape {

    /** The box: its corner's side along x in bit 2, along y in bit 1 and along z in bit 0. */
    static final PieceShape BOX = new PieceShape("box", 0, new float[][] {
        {-1, -1, -1}, {-1, -1, 1}, {-1, 1, -1}, {-1, 1, 1}, {1, -1, -1}, {1, -1, 1}, {1, 1, -1}, {1, 1, 1},
    }, new int[][] {
        {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3},
    });

    /** A chunk: a lopsided triangle across x and y, as long as it is along z. */
    static final PieceShape WEDGE = new PieceShape("wedge", 1, new float[][] {
        {-1, 1, -1}, {1, 1, -1}, {-0.3F, -1, -1}, {-1, 1, 1}, {1, 1, 1}, {-0.3F, -1, 1},
    }, new int[][] {
        {0, 1, 2}, {3, 5, 4}, {0, 3, 4, 1}, {1, 4, 5, 2}, {2, 5, 3, 0},
    });

    /** A splinter: four uneven triangles. */
    static final PieceShape SHARD = new PieceShape("shard", 2, new float[][] {
        {-1, 1, -1}, {1, 0.8F, -0.6F}, {-0.2F, 1, 1}, {0.3F, -1, 0.1F},
    }, new int[][] {
        {0, 1, 2}, {0, 1, 3}, {1, 2, 3}, {2, 0, 3},
    });

    /** A panel: a thin lopsided triangle, thin along y. */
    static final PieceShape PLATE = new PieceShape("plate", 3, new float[][] {
        {-1, -1, -1}, {1, -1, -0.5F}, {-0.2F, -1, 1}, {-1, 1, -1}, {1, 1, -0.5F}, {-0.2F, 1, 1},
    }, new int[][] {
        {0, 1, 2}, {3, 5, 4}, {0, 3, 4, 1}, {1, 4, 5, 2}, {2, 5, 3, 0},
    });

    /** Every shape, in the order PhysX makes them ({@link #index}). */
    static final PieceShape[] ALL = {BOX, WEDGE, SHARD, PLATE};
    /** The most corners and faces a shape has. */
    static final int MOST_CORNERS = 8;
    static final int MOST_FACES = 6;

    final String name;
    final int index;
    final float[] x;
    final float[] y;
    final float[] z;
    final int[][] faces;

    private PieceShape(String name, int index, float[][] corners, int[][] faces) {
        this.name = name;
        this.index = index;
        int n = corners.length;
        x = new float[n];
        y = new float[n];
        z = new float[n];
        float mx = 0F;
        float my = 0F;
        float mz = 0F;
        for (int k = 0; k < n; k++) {
            x[k] = corners[k][0];
            y[k] = corners[k][1];
            z[k] = corners[k][2];
            mx += x[k] / n;
            my += y[k] / n;
            mz += z[k] / n;
        }
        // each face wound to point out of the shape, away from its middle
        for (int[] f : faces) {
            float ax = x[f[1]] - x[f[0]];
            float ay = y[f[1]] - y[f[0]];
            float az = z[f[1]] - z[f[0]];
            float bx = x[f[2]] - x[f[0]];
            float by = y[f[2]] - y[f[0]];
            float bz = z[f[2]] - z[f[0]];
            float nx = ay * bz - az * by;
            float ny = az * bx - ax * bz;
            float nz = ax * by - ay * bx;
            if (nx * (x[f[0]] - mx) + ny * (y[f[0]] - my) + nz * (z[f[0]] - mz) < 0F) {
                for (int a = 0, b = f.length - 1; a < b; a++, b--) {
                    int t = f[a];
                    f[a] = f[b];
                    f[b] = t;
                }
            }
        }
        this.faces = faces;
    }

    /** How many corners the shape has. */
    int corners() {
        return x.length;
    }

    @Override
    public String toString() {
        return name;
    }
}
