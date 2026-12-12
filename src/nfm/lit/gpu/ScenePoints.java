package nfm.lit.gpu;

/**
 * A kept scene's points, for placing them on the graphics card: what
 * {@code RetainedScene} records once a tick (each corner the game drew, as
 * a point on a car, in the world or on screen), and what changes with each
 * frame's moment (the camera and the cars), as the shader's constants.
 * <p>
 * The arrays are the recording's own, not copies: a kept scene is not
 * written again while it is drawn. Filled on the thread that draws.
 */
public final class ScenePoints {

    /** Point kinds, as RetainedScene numbers them; CONSTANT is a value the game worked out itself. */
    public static final int CAMERA = 0;
    public static final int CAR = 1;
    public static final int SHADOW = 2;
    public static final int HORIZON = 3;
    public static final int SCREEN = 4;
    public static final int SCREEN_TRAIL = 5;
    public static final int CONSTANT = 6;
    /** An extra's particle, moving through the world at a steady speed. */
    public static final int MOVING = 7;
    /** An offset from a car's middle along the world's axes (RetainedScene.CAR_AT). */
    public static final int CAR_AT = 8;
    /** A corner of a tumbling piece, turned about its middle, a MOVING point (RetainedScene.TURNING). */
    public static final int TURNING = 9;
    /** Floats per point in {@link #points}. */
    public static final int STRIDE = 8;

    /**
     * What {@link #depthPoint} gives for a corner on a sky or ground band's
     * edge, or of the far scenery (mountains, clouds): it lies behind
     * everything, so whatever has a depth hides it and it hides nothing (the
     * owner, 2026-12-10: whatever is nearest shows).
     */
    public static final int FARTHEST = -2;

    /**
     * The point a corner takes its depth from, the one its x comes from,
     * else its y's ({@code codeX}, {@code codeY}: a point's number twice and
     * which coordinate, -1 for none, as recorded), with {@code kinds} the
     * points' kinds: -1 for a corner kept as a value, which lies on the lens
     * (a drop on it, a flash) and so in front of everything;
     * {@link #FARTHEST} for one on a sky or ground band's edge, and for one
     * of the far scenery ({@link #farScenery}). A corner the game worked out
     * on screen (a dust puff, a burning wreck's shape) has the depth of what
     * it belongs to, as near as that reaches (RetainedScene.reach). The one
     * rule the card's depth test (SceneGeometry) and software's
     * (RetainedScene.cornerDepth, which the draw-order probe reads too) read
     * a corner's depth by, with {@code points} the points' data.
     */
    public static int depthPoint(int[] kinds, float[] points, int codeX, int codeY) {
        int point = codeX >= 0 ? codeX >> 1 : codeY >= 0 ? codeY >> 1 : -1;
        return point < 0 ? -1 : kinds[point] == HORIZON || farScenery(kinds, points, point) ? FARTHEST : point;
    }

    /**
     * Whether {@code point} is one of the far scenery's: a point that moves
     * with the camera divided (the game places mountains in a world 30 times
     * smaller, clouds 20 times, so they creep past as if very far off;
     * RetainedScene.camera's divisor). Its placed depth is the small
     * world's, a thirtieth of the real one (a twentieth for the clouds), so
     * it would hide a car or a hoop well in front of the real mountain; the
     * real one lies past everything on the stage, so it lies behind it all.
     */
    static boolean farScenery(int[] kinds, float[] points, int point) {
        return kinds[point] == CAMERA && points[point * STRIDE + 3] != 1F;
    }
    /** Car slots the shader has constants for: as many as a race can have. */
    public static final int CAR_SLOTS = 51;
    /** float4s of camera constants, and of constants per car. */
    static final int CAMERA_VEC4S = 5;
    static final int CAR_VEC4S = 4;

    /* the recording */
    public int[] kinds;
    public float[] points;
    public int pointCount;
    /** Per polygon in the scene's list: where its exact x corners start, its corner count, its first code. */
    public int[] polygons;
    public int polygonCount;
    /** Per corner coordinate (x corners, then y): the point times 2 (+ 1 for y), or -1 for the value recorded. */
    public int[] codes;

    /** The frame's camera: see the projected vertex shader. */
    public final float[] camera = new float[4 * CAMERA_VEC4S];
    /** The frame's cars, CAR_VEC4S float4s each. */
    public final float[] cars = new float[4 * CAR_VEC4S * CAR_SLOTS];
    /** Car slots in use this frame. */
    public int carCount;

    /**
     * Where single points are at the two ends of the moments a kept scene's
     * frames are placed for, for the card's check that a polygon cut in bands
     * stays as it was cut, and whether a polygon comes near the camera (see
     * SceneGeometry); null for no check.
     */
    public Probe probe;

    /** Places a kept scene's points at other moments than the one it was cut at. */
    public interface Probe {
        /** Point {@code id}'s x and y at end {@code end} (0 or 1) into {@code xy}. */
        void place(int end, int id, float[] xy);

        /**
         * How far in front of the nearest depth the game projects at point
         * {@code id} stays, at the least: where it was cut, at both ends, and
         * a tick on from end 1 (frames placed for the next tick's span before
         * its scene is ready). Below 0 the game holds it at that depth, which
         * is no longer a perspective, and a polygon with such a corner can
         * fold where a flat one seen from in front would not; the card fills
         * one that comes near it with the stencil.
         */
        default float clearance(int id) {
            return Float.POSITIVE_INFINITY;
        }
    }
}
