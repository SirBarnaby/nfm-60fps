package nfm.lit.features;

/**
 * How a feature draws into the race's scene: flat polygons, as the game's
 * own models are made of, given in the world, moving through it or on a
 * car. The polygons go into the scene the graphics card draws (the kept
 * scene, placed again for every frame), so they are smooth between ticks
 * like everything else; in software they are drawn straight away.
 * <p>
 * Only valid inside {@link Feature#draw}. Corner arrays are read, never
 * kept; polygons have at most {@link #MAX_CORNERS} corners.
 */
public interface Canvas {

    int MAX_CORNERS = 16;

    /** The colour of the next polygons, 0xRRGGBB. */
    void color(int rgb);

    /**
     * {@code rgb} as the stage shows it at world point {@code (x, y, z)}: in
     * its light, faded into its fog with the distance, as the game shows the
     * road and the cars.
     */
    int fog(int rgb, float x, float y, float z);

    /**
     * {@code rgb}, already in the stage's light (worked out from a colour
     * the stage shows, as the snow's are), as it is shown at world point
     * {@code (x, y, z)}: only faded into the stage's fog with the distance,
     * so the stage's light is not put on it twice.
     */
    int shown(int rgb, float x, float y, float z);

    /**
     * How much of each pixel the next polygons cover, 0 to 1: below 1 they
     * are see-through, drawn in a fine fixed pattern of pixels (dithered).
     * Back to 1 for every item.
     */
    void dither(float coverage);

    /**
     * Whether the next polygons are a mark laid on what is behind them (a
     * scorch, a patch of light on the ground): the card's depth test draws
     * them where they are seen but never lets them hide anything; software
     * draws them as any polygon. Back to off for every item.
     */
    default void mark(boolean on) {
    }

    /** How much the next polygons glow (flames, hot brakes), 0 to 1; only an HDR display shows it. */
    void glow(float level);

    /** A polygon fixed in the world. */
    void world(float[] x, float[] y, float[] z, int n);

    /**
     * A polygon moving through the world: its corners after the last real
     * tick, and how far it moves in a tick. Each frame shows it where it is
     * at that moment between the ticks.
     */
    void moving(float[] x, float[] y, float[] z, float vx, float vy, float vz, int n);

    /**
     * A polygon whose corners each move their own way: corner {@code v}
     * after the last real tick and how far it moves in a tick (zero for a
     * corner fixed in the world), so a trail can start at a moving car and
     * end where it was left in the air.
     */
    void moving(float[] x, float[] y, float[] z, float[] vx, float[] vy, float[] vz, int n);

    /**
     * A polygon on a piece tumbling through the world: its corners after the
     * last real tick, the middle the piece turns about then
     * ({@code midX/midY/midZ}) and how far that moves in a tick
     * ({@code vx/vy/vz}), and the piece's turn in a tick: about the axis
     * {@code (tx, ty, tz)}, by the axis's length in radians. Each frame shows
     * it moved and turned by that moment's share of the tick, so its corners
     * go round as the piece turns instead of straight across.
     */
    void turning(float[] x, float[] y, float[] z, float midX, float midY, float midZ, float vx, float vy, float vz,
            float tx, float ty, float tz, int n);

    /**
     * A polygon fixed on the picture (a drop on the lens): its corners as
     * shares of the picture's width and height, (0, 0) its top left corner
     * and (1, 1) its bottom right. It covers whatever was drawn before it.
     */
    void screen(float[] x, float[] y, int n);

    /**
     * A polygon that follows car {@code car}'s middle but stays upright and does not turn with it (a marker
     * over its roof): its corners as offsets from the car's middle along the world's axes. Each frame puts it
     * where the car is in that frame, as smoothly as the car itself.
     */
    void atCar(int car, float[] x, float[] y, float[] z, int n);

    /** A polygon on car {@code car}, in the car's own frame (as its model's corners are): it moves with the car. */
    void onCar(int car, float[] x, float[] y, float[] z, int n);

    /**
     * A polygon on car {@code car}'s body, in the car's own frame (a drop on
     * its roof, the glare on a lamp): as {@link #onCar}, and where the
     * suspension plays it also rides the body on its springs, as the body's
     * own polygons do, so it stays on the face it lies on.
     */
    void onBody(int car, float[] x, float[] y, float[] z, int n);

    /**
     * A mark on the ground that goes with car {@code car} (its lights'
     * patch on the road): its corners in the car's own frame after the last
     * real tick ({@code x, y, z}, as {@link CarFrame#toCar} gives them), and
     * the height of the ground under each in the world ({@code groundY}).
     * Each frame turns it and carries it over the ground with the car, its
     * heights left as they are, as the car's own shadow is.
     */
    void onGround(int car, float[] x, float[] y, float[] z, float[] groundY, int n);

    /**
     * A polygon on one of car {@code car}'s wheels, in the car's own frame:
     * it moves with the car, spins with the wheels about the hub
     * {@code (hubY, hubZ)} and, on a front wheel ({@code steerX} not 0, as
     * {@link CarShape#steerX}), steers about {@code (steerX, hubZ)}, as the
     * wheel's own polygons do.
     */
    void onWheel(int car, float[] x, float[] y, float[] z, int n, int steerX, int hubY, int hubZ);
}
