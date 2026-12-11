package nfm.lit.features;

/**
 * The few things of the game's own an extra's look and sound may use, after
 * real ticks only: a player's message line, the white flash, a controller's
 * rumble, the name of a key, and Classic sound. The game hands its own in
 * ({@link Features#setHooks}); until then (and in the checks) each does
 * nothing.
 */
public interface GameHooks {

    /** Classic sound commands. */
    int PLAY = 0;
    int LOOP = 1;
    int STOP = 2;

    /** Shows {@code text} in player {@code player}'s message line, as the game shows "Checkpoint!". */
    default void say(int player, String text) {
    }

    /** Car {@code car}'s name as the game shows it ("Tornado Shark"). */
    default String carName(int car) {
        return "Car " + (car + 1);
    }

    /** The game's white flash, for one drawn frame. */
    default void flash() {
    }

    /** Shakes player {@code player}'s controller as a crash of {@code force} would. */
    default void rumble(int player, float force) {
    }

    /** The name of player {@code player}'s Use powerup key, such as "Ctrl". */
    default String useKey(int player) {
        return "Ctrl";
    }

    /** True if the 3D sound plays the race; false for Classic. */
    default boolean sound3d() {
        return false;
    }

    /** Classic sound: plays, loops or stops clip {@code clip} for player {@code player}, unless their sounds are off. */
    default void classic(int player, String clip, int command) {
    }

    /** Gives Classic sound clip {@code name}: 16-bit mono samples at {@code rate} a second. */
    default void classicClip(String name, short[] pcm, int rate) {
    }

    /**
     * The stage's ground from now on: its colour and its patches' colour
     * (0xRRGGBB as a stage file gives them, before the stage's light; -1
     * leaves the patches as the ground makes them). Snow falling whitens it.
     */
    default void ground(int rgb, int patches) {
    }

    /**
     * What lies on the world's upward faces from now on (snow, the wet of
     * rain): colour {@code rgb} as shown, mixed into the stage's pieces'
     * colours by {@code roads} and the cars' by {@code cars}, 0 (none) to 1.
     */
    default void cover(int rgb, float roads, float cars) {
    }

    /**
     * How much of each pixel the game's own dust covers from now on, 0 to 1:
     * powder thrown up from snow is seen through, not a solid puff; 1 leaves
     * the game's own.
     */
    default void dust(float cover) {
    }

    /**
     * What the weather makes of the stage's pieces where the cover does not
     * lie (their sides, walls, steep faces) and of its far hills, from now
     * on: the sides mixed by {@code sides} (0 to 1) toward {@code sidesRgb}
     * (the faces that hold the cover too by {@code tops} of that), the hills
     * by {@code hills} toward {@code hillsRgb} (0xRRGGBB as shown), as snow
     * frosts the sides cold and white and rain darkens and dulls every face;
     * 0 leaves the game's own.
     */
    default void grade(int sidesRgb, float sides, float tops, int hillsRgb, float hills) {
    }

    /**
     * The colour a car's shadow takes on that cover from now on (0xRRGGBB
     * as shown, mixed in as much as the cover lies on the roads), as a
     * shadow on snow is blue; -1 leaves the game's own (what it falls on,
     * darker).
     */
    default void shadow(int rgb) {
    }

    /**
     * Car {@code car}'s shadow lies {@code above} units over the stage's
     * ground from now on, on the snow it stands on (0: on the ground, as the
     * game lays it); a car of -1 lays every car's on the ground again. A
     * shadow on a raised piece stays on the piece.
     */
    default void shadowLift(int car, float above) {
    }

    /**
     * The 3D sound's bed {@code slot} (0 to 5): clip {@code clip} looping
     * around the listener at {@code gain}, as rain is all around; the gain
     * follows over a third of a second, and 0 or a null clip ends it.
     */
    default void bed(int slot, String clip, float gain, float pitch) {
    }

    /**
     * How far from the eye the game last measured polygon {@code plane} of
     * car {@code car} (what it sorts the car's polygons by), or 0 if it is
     * not known.
     */
    default int polygonDepth(int car, int plane) {
        return 0;
    }
}
