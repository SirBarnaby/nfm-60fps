package nfm.lit.features;

/**
 * What a race extra (a feature that {@link Feature#changesRaces changes
 * races}) reads and moves inside the race tick: the cars as they are after
 * driving this tick, the keys the tick latched, the track, and a few pushes
 * into the race. It is the race itself, not a copy: everything a race extra
 * does through it is part of the race, played again by run-ahead and the
 * verifier, so it may only depend on the race (never on the clock, the
 * screen or {@code Math.random}) and keep its own state in
 * {@link Feature#sync}.
 * <p>
 * Units are {@link RaceView}'s: world units, y growing downwards (the flat
 * ground at 250), angles in degrees, velocities per tick.
 */
public interface RaceTick {

    /** Cars in the race. */
    int cars();

    /** People driving (2 in split screen); their cars are 0 and 1. */
    int humans();

    float x(int car);

    float y(int car);

    float z(int car);

    /** The way the car points, degrees (the model's {@code xz}): it drives along (-sin, cos) of it. */
    int yaw(int car);

    /** The car's pitch, degrees ({@code pzy}, positive nose up); 0 where a check does not say. */
    default int pitch(int car) {
        return 0;
    }

    /** The car's roll, degrees ({@code pxy}, positive right side down); 0 where a check does not say. */
    default int roll(int car) {
        return 0;
    }

    /** How fast the engine drives the car along its heading (negative backwards). */
    float speed(int car);

    /** The car's top speed, to compare {@link #speed} with. */
    float topSpeed(int car);

    /** How the car moves, the mean of its wheels, per tick. */
    float vx(int car);

    float vy(int car);

    float vz(int car);

    /** The car's radius. */
    int radius(int car);

    /** How far below the car's centre its wheels touch the ground; 0 where a check does not say. */
    default int wheelDrop(int car) {
        return 0;
    }

    /** Where wheel {@code wheel} of the car is, across the ground (its place on the car turned by the yaw). */
    float wheelX(int car, int wheel);

    float wheelZ(int car, int wheel);

    /** True if wheel {@code wheel} of the car is one of its rear wheels. */
    default boolean rearWheel(int car, int wheel) {
        return wheel >= 2;
    }

    /** Some wheel touches the ground. */
    boolean grounded(int car);

    boolean wasted(int car);

    /** The throttle is held (the key or the computer's choice) this tick. */
    boolean throttle(int car);

    /** Steering either way this tick. */
    boolean steering(int car);

    /** The player's Use powerup key is down this tick (always false for a computer car). */
    boolean useKey(int car);

    /** How many cars are ahead of the car in the race (0 for the leader). */
    int place(int car);

    /** Points along the track (the computer drivers' path and the checkpoints), in order. */
    int points();

    float pointX(int point);

    float pointY(int point);

    float pointZ(int point);

    /** 0 or below for a point of the path, 1 for a checkpoint gate across x, 2 for one across z. */
    int pointKind(int point);

    /** The top of the ground under point {@code (x, y, z)}: the nearest flat surface at or below it (250 without one, lower in a crater's bowl and higher on its lip). */
    float ground(float x, float y, float z);

    /**
     * How far {@code (x, z)} is from the nearest of the stage's pieces that
     * is not a road on the flat ground (a wall, a ramp, a raised road),
     * looked for within {@code within}: {@code within} if none is that near.
     * Where a crater has room to be dug ({@link Craters#dig}).
     */
    default float clearOfPieces(float x, float z, float within) {
        return within;
    }

    /** Adds {@code (vx, vy, vz)} to wheel {@code wheel}'s velocity, as a crash does. */
    void push(int car, int wheel, float vx, float vy, float vz);

    /** Turns the car {@code degrees} about its upright, as its steering turns it (positive as left does). */
    default void turn(int car, int degrees) {
    }

    /**
     * Damages the car by {@code share} of what wastes it, struck at wheel
     * {@code wheel} from below, and shakes its driver's screen.
     */
    void damage(int car, int wheel, float share);
}
