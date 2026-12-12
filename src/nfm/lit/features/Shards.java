package nfm.lit.features;

/**
 * The outline of a small piece in the air (a clod, a chip, a grain of grit), each its own and most of them
 * triangles (physx, "Pieces and particles come in different shapes"; the owner, 2026-12-12: "all physics
 * particles right now seem to be squares, which is maybe not ideal, because I think triangles are a bit
 * quicker to render. And perhaps we should even use a bit different shapes."): from a piece's number alone,
 * so it needs no random draw and is the same every run. A piece has three corners (60%), four (25%) or five
 * (15%), each at its own angle (up to 0.35 of an even share off it) and its own reach (0.6 to 1.15 of the
 * piece's size), so no two neighbours are alike.
 */
public final class Shards {

    /** The most corners a shard has. */
    public static final int MOST = 5;
    /** How far a corner's angle is off an even share of the turn, either way, as a share of it. */
    static final float SPREAD = 0.35F;
    static final float NEAREST = 0.6F;
    static final float FARTHEST = 1.15F;

    private Shards() {
    }

    /** How many corners piece {@code piece} has: 3, 4 or 5. */
    public static int corners(int piece) {
        float u = share(piece, 0);
        return u < 0.6F ? 3 : u < 0.85F ? 4 : 5;
    }

    /** The angle of corner {@code k} of {@code n} of piece {@code piece}, radians from its own turn. */
    public static float angle(int piece, int k, int n) {
        return (float) (2D * Math.PI / n) * (k + (share(piece, 1 + k * 2) * 2F - 1F) * SPREAD);
    }

    /** How far out corner {@code k} of piece {@code piece} is, as a share of the piece's size. */
    public static float reach(int piece, int k) {
        return NEAREST + (FARTHEST - NEAREST) * share(piece, 2 + k * 2);
    }

    /** A number from 0 to 1, the same for the same piece and question. */
    private static float share(int piece, int question) {
        int h = piece * 0x9E3779B9 + question * 0x85EBCA6B;
        h ^= h >>> 16;
        h *= 0x7FEB352D;
        h ^= h >>> 15;
        h *= 0x846CA68B;
        h ^= h >>> 16;
        return (h >>> 8) / (float) (1 << 24);
    }
}
