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
enum PieceShape {

    /** The box: its corner's side along x in bit 2, along y in bit 1 and along z in bit 0. */
    BOX(new float[][] {
        {-1, -1, -1}, {-1, -1, 1}, {-1, 1, -1}, {-1, 1, 1}, {1, -1, -1}, {1, -1, 1}, {1, 1, -1}, {1, 1, 1},
    }, new int[][] {
        {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3},
    }),

    /**
     * A chunk: a lopsided triangle across x and y, narrowing along z to just over half of it at the other end
     * (about the same middle line), so its long sides are not rectangles: a straight prism's three equal long
     * sides read as a little box from the side (the card's pictures, 2026-12-12).
     */
    WEDGE(new float[][] {
        {-1, 1, -1}, {1, 1, -1}, {-0.3F, -1, -1}, {-0.595F, 0.7F, 1}, {0.505F, 0.7F, 1}, {-0.21F, -0.4F, 1},
    }, new int[][] {
        {0, 1, 2}, {3, 5, 4}, {0, 3, 4, 1}, {1, 4, 5, 2}, {2, 5, 3, 0},
    }),

    /** A splinter: four uneven triangles. */
    SHARD(new float[][] {
        {-1, 1, -1}, {1, 0.8F, -0.6F}, {-0.2F, 1, 1}, {0.3F, -1, 0.1F},
    }, new int[][] {
        {0, 1, 2}, {0, 1, 3}, {1, 2, 3}, {2, 0, 3},
    }),

    /** A panel: a thin lopsided triangle, thin along y. */
    PLATE(new float[][] {
        {-1, -1, -1}, {1, -1, -0.5F}, {-0.2F, -1, 1}, {-1, 1, -1}, {1, 1, -0.5F}, {-0.2F, 1, 1},
    }, new int[][] {
        {0, 1, 2}, {3, 5, 4}, {0, 3, 4, 1}, {1, 4, 5, 2}, {2, 5, 3, 0},
    });

    /** The most corners and faces a shape has. */
    static final int MOST_CORNERS = 8;
    static final int MOST_FACES = 6;

    final float[] x;
    final float[] y;
    final float[] z;
    final int[][] faces;

    PieceShape(float[][] corners, int[][] faces) {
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
        float[] out = new float[3];
        for (int[] f : faces) {
            out(f, x, y, z, out);
            if (out[0] * (x[f[0]] - mx) + out[1] * (y[f[0]] - my) + out[2] * (z[f[0]] - mz) < 0F) {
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

    /**
     * Which way face {@code face} of the corners given points, out of the piece, into {@code out}: across its first
     * three corners, as long as twice their triangle is large.
     */
    static void out(int[] face, float[] x, float[] y, float[] z, float[] out) {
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

    @Override
    public String toString() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
