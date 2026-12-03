package nfm.lit.features;

/**
 * A feature that draws the cars' bodies somewhere other than on their rigid
 * frames: the suspension handling's body riding on its springs, pitched,
 * rolled and lowered over the wheels. The game asks it for every polygon of a
 * race car's body (not its wheels', which {@link CarLook#bend} may bend), on
 * the processor and for the kept scene alike. Every feature on that is one
 * is asked, in the features' order, each moving on from what the one before
 * made of the corners ({@link Features#carBody}): the springs, then a car's
 * own quirk on them. Its pose for a frame is worked out in
 * {@link Feature#queue}, which comes first, with the frame's
 * {@link DrawQueue#share}.
 * <p>
 * Called on the game thread only, many times a frame: nothing allocated.
 */
public interface CarBody {

    /**
     * Car {@code car}'s body polygon {@code plane}, corners {@code x, y, z}
     * ({@code n} of them, in the car's own numbers): if it is drawn
     * elsewhere, its corners as drawn into {@code outX, outY, outZ} and
     * true; false to draw it as it is.
     */
    boolean body(int car, int plane, int[] x, int[] y, int[] z, int n, int[] outX, int[] outY, int[] outZ);

    /**
     * True if what this feature does to a body is worked out again for every
     * frame (the springs' pose), so a kept scene keeps the corners as they
     * were before it and bends them for each frame itself; false if a kept
     * scene keeps the corners as this feature gives them for the tick.
     */
    default boolean bendsEachFrame() {
        return false;
    }
}
