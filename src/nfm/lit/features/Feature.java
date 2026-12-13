package nfm.lit.features;

/**
 * One extra the game can switch on: skidmarks, the wing trail, damage and
 * heat, the helmet cam, the rebuilt engine sound, powerups, the suspension.
 * <p>
 * Each lives in a folder of its own under {@code nfm.lit.features} and is
 * listed once in {@link Features}. The game calls it through that list: when
 * a race starts, after every real race tick (never a run-ahead tick), when
 * the race ends, and for every frame drawn. A feature that only changes the
 * look or the sound reads the race through {@link RaceView}, a copy, so it
 * cannot change a race; one that changes races ({@link #changesRaces}) keeps
 * its state in the race state instead (see the powerups).
 * <p>
 * Called on the game thread only.
 */
public interface Feature {

    /** The switch's id in {@link FeatureSettings}, also its folder's name. */
    String id();

    /** True if it changes races (its state is part of the race), false if it only changes the look or the sound. */
    default boolean changesRaces() {
        return false;
    }

    /**
     * False for an extra that is only a way into a race (the custom game):
     * it has a switch, but no part in a race's calls, and a recording does
     * not name it.
     */
    default boolean playsInRaces() {
        return true;
    }

    /*
     * A race extra (changesRaces) is also called inside the race: set up when
     * the stage loads, ticked in every race tick (run-ahead's and the
     * verifier's too), its state saved, restored and hashed with the race's.
     * Its look and sound still come from the calls below, after real ticks.
     */

    /** A race extra: the stage has loaded for a race started from {@code seed}; forget the last race. */
    default void raceSetUp(RaceTick race, long seed) {
    }

    /** A race extra: one tick of the race proper, after every car has driven. */
    default void raceTick(RaceTick race) {
    }

    /** A race extra: saves, restores or visits everything {@link #raceTick} changes, always in the same order. */
    default void sync(RaceInts state) {
    }

    /** A race extra: what it adds to car {@code car}'s boost this tick (the stunt power's, which sets its pull and top speed). */
    default float boost(int car) {
        return 0F;
    }

    /** A race extra: the share of car {@code car}'s grip it leaves this tick, 1 for all of it (nitrous burning leaves less). */
    default float grip(int car) {
        return 1F;
    }

    /**
     * A race extra: the degrees more car {@code car} turns this tick, asked
     * as it steers on the ground. {@code steer} is how far its wheels are
     * turned (positive left) and {@code steered} the degrees that has just
     * turned it, {@code bothBrakes} says the brake and the handbrake are
     * both held, {@code moving} is its speed over the ground and
     * {@code along} how much of that is along its heading (negative sliding
     * backwards). 0 for none (the tailwhip gives some).
     */
    default int turn(int car, int steer, int steered, boolean bothBrakes, float along, float moving) {
        return 0;
    }

    /**
     * A race extra: how far car {@code car} turns this tick, from
     * {@code turn}, the game's own: its steering on the ground, or in the
     * air ({@code air}) the spin it carries over from the steering at
     * take-off. {@code nose} is where the car points before the turn and
     * {@code path} where it goes (where it went when it left the ground),
     * in degrees; {@code speed} is the game's. {@code turn} for none (the
     * powerups' nitrous holds the nose).
     */
    default int heldTurn(int car, int turn, int nose, int path, float speed, boolean air) {
        return turn;
    }

    /** A race extra: corner {@code wheel} of car {@code car} and corner {@code otherWheel} of car {@code other} touch this tick. */
    default void touch(int car, int wheel, int other, int otherWheel) {
    }

    /**
     * A stage is loading, and its file says {@code what} of its air (one of
     * {@link StageAir}'s) with the values {@code c}: change them to change
     * the stage's sky, light, ground or fog (the weather). Asked of every
     * extra whose switch is on, before any race starts.
     */
    default void air(int what, int[] c) {
    }

    /** A race starts (or the feature was switched on during one): forget the last race, read the cars. */
    default void raceStarted(RaceView race) {
    }

    /** A real race tick has ended; {@code race} holds where everything is now and the tick's hits. */
    default void afterTick(RaceView race) {
    }

    /** The race has ended, been left, or the feature was switched off during it. */
    default void raceEnded(RaceView race) {
    }

    /**
     * The race was won or lost and the game plays its highlight next, with the extras still on
     * ({@link #raceEnded} follows after it): what a feature keeps from a race is saved now, as the
     * player may quit the game during the highlight.
     */
    default void raceFinished(RaceView race) {
    }

    /**
     * A tick of a replay of the race has played (the instant replay, the highlight as the race ends):
     * the race stands at its last tick while the replay's cars move. What a feature draws from a clock
     * of its own (the falling weather) goes on with this one.
     */
    default void replayTick() {
    }

    /**
     * Whether item {@code item} of those queued is drawn from the replay's clock ({@link #replayTick}),
     * so it moves between the ticks in a replay as in the race. Every other item stands still in a
     * replay, where the race's last tick left it, rather than moving on towards a tick the race never
     * takes and jumping back at each of the replay's.
     */
    default boolean movesInReplays(int item) {
        return false;
    }

    /**
     * A frame of the race is about to be drawn: say what this feature draws
     * in it, and where in the game's back-to-front order ({@link DrawQueue}).
     */
    default void queue(DrawQueue queue) {
    }

    /** Draws item {@code item} of those queued, in its place in the order. */
    default void draw(Canvas canvas, int item) {
    }
}
