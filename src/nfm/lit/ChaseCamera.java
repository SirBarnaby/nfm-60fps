package nfm.lit;

/**
 * The chase view as the player sets it (camera, "The chase camera is the
 * player's to set"): how wide it sees, how far behind and how high it
 * follows the car, and how smoothly it swings round behind it and follows
 * it up and down. Drawing only: the race keeps the game's own chase camera
 * ({@link Medium#follow}, 800 behind and 250 above, looking down 10
 * degrees), which the race reads (what is on screen, for the repair hoops
 * and the chips), and each frame is drawn from it moved where the player
 * wants it. At the game's own settings nothing is moved.
 * <p>
 * The smoothing eases the heading the camera looks along and the height it
 * follows, once a real race tick, from where they were a tick before; the
 * frames between two ticks are drawn between the two, as the game's own
 * camera is.
 */
final class ChaseCamera {

    /** The game's own chase camera: how far behind the car, how high above it and how far it looks down. */
    static final int DISTANCE = 800;
    static final int HEIGHT = 250;
    static final int PITCH = 10;
    /* the game view's centre, which the camera's place is measured from (Medium.gameView) */
    private static final int CX = GameFacts.GAME_WIDTH / 2;
    private static final int CZ = 50;

    static final int FOV_MIN = 75;
    static final int FOV_MAX = 130;
    static final int SCALE_MIN = 50;
    static final int SCALE_MAX = 200;
    /** Smoothing: none (the game's own), light, medium, heavy. */
    static final int SMOOTHING_OFF = 0;
    static final int SMOOTHING_HEAVY = 3;
    /** The share of the last tick's heading and height a tick keeps, by smoothing. */
    private static final float[] KEEP = {0F, 0.35F, 0.55F, 0.7F};

    private static volatile int fov = 100;
    private static volatile int distance = 100;
    private static volatile int height = 100;
    private static volatile int smoothing = SMOOTHING_OFF;

    /** Each player's eased heading (degrees) and height, a tick ago and now. */
    static final class Track {
        boolean beforeValid;
        float beforeHeading;
        float beforeY;
        boolean valid;
        float heading;
        float y;
    }

    private static final Track[] TRACKS = {new Track(), new Track()};

    private ChaseCamera() {
    }

    static Track track(int player) {
        return TRACKS[player];
    }

    /** True with the game's own chase camera: nothing to move. */
    static boolean classic() {
        return fov == 100 && distance == 100 && height == 100 && smoothing == SMOOTHING_OFF;
    }

    static int fov() {
        return fov;
    }

    /** How wide the chase view sees, % of the game's own. */
    static void setFov(int percent) {
        fov = Math.max(FOV_MIN, Math.min(FOV_MAX, percent));
    }

    static int distance() {
        return distance;
    }

    /** How far behind the car the chase camera follows, % of the game's own. */
    static void setDistance(int percent) {
        distance = Math.max(SCALE_MIN, Math.min(SCALE_MAX, percent));
    }

    static int height() {
        return height;
    }

    /** How high above the car the chase camera follows, % of the game's own. */
    static void setHeight(int percent) {
        height = Math.max(SCALE_MIN, Math.min(SCALE_MAX, percent));
    }

    static int smoothing() {
        return smoothing;
    }

    static void setSmoothing(int value) {
        smoothing = Math.max(SMOOTHING_OFF, Math.min(SMOOTHING_HEAVY, value));
    }

    static String smoothingName(int value) {
        return switch (value) {
            case 1 -> "Light";
            case 2 -> "Medium";
            case 3 -> "Heavy";
            default -> "Off";
        };
    }

    /** The smoothing named, or -1. */
    static int smoothingNamed(String name) {
        for (int v = SMOOTHING_OFF; v <= SMOOTHING_HEAVY; v++) {
            if (smoothingName(v).equalsIgnoreCase(name.trim())) {
                return v;
            }
        }
        return -1;
    }

    /** The game's focus (Medium.focus_point) for drawing the chase view: wider sees more, so a shorter focus. */
    static int focus(int gameFocus) {
        return Math.round(gameFocus * 100F / fov);
    }

    /** A real race tick begins: what the camera eased to is now a tick ago. */
    static void tickStarts() {
        for (Track t : TRACKS) {
            t.beforeValid = t.valid;
            t.beforeHeading = t.heading;
            t.beforeY = t.y;
        }
    }

    /**
     * A real race tick has ended with player {@code player}'s camera at
     * {@code cam} (x, y, z, xz, zy) following a car at {@code carX, carY,
     * carZ}, if {@code chasing}: the eased heading and height step towards
     * it. Not chasing, the next chase starts where the camera is.
     */
    static void tickEnded(int player, boolean chasing, int[] cam, int carX, int carY, int carZ) {
        Track t = TRACKS[player];
        if (!chasing) {
            t.valid = false;
            return;
        }
        float[] next = step(t.valid, t.heading, t.y, heading(cam, carX, carZ), carY);
        t.heading = next[0];
        t.y = next[1];
        t.valid = true;
    }

    /**
     * The eased heading and height a tick on from {@code heading, y} (or
     * none, {@code valid} false), towards the game's {@code rawHeading} and
     * the car's height {@code carY}: by the smoothing, the share of the way
     * left a tick keeps.
     */
    static float[] step(boolean valid, float heading, float y, float rawHeading, float carY) {
        if (!valid) {
            return new float[] {rawHeading, carY};
        }
        float keep = KEEP[smoothing];
        float turn = wrap(heading - rawHeading);
        if (Math.abs(turn) > 120F) {
            keep = 0F; // a look back's swing, or the camera put elsewhere: no lag that would show the side
        }
        return new float[] {wrap(rawHeading + turn * keep), carY + (y - carY) * keep};
    }

    /** The heading the game's chase camera at {@code cam} looks along at a car at {@code carX, carZ}, degrees. */
    static float heading(int[] cam, int carX, int carZ) {
        float dx = cam[0] + CX - carX;
        float dz = cam[2] + CZ - carZ;
        return (float) Math.toDegrees(Math.atan2(dx, -dz));
    }

    /**
     * Moves the game's chase camera {@code cam} (x, y, z, xz, zy), following a
     * car at {@code carX, carY, carZ}, to the player's: as far behind and as
     * high above as set, along the eased {@code heading}, at the eased
     * height {@code easedY}, looking down so the car stands where the game
     * shows it. The game's own shake and look-back stay in it.
     */
    static void place(int[] cam, int carX, int carY, int carZ, float heading, float easedY) {
        float dx = cam[0] + CX - carX;
        float dz = cam[2] + CZ - carZ;
        float behind = (float) Math.hypot(dx, dz) * distance / 100F;
        float raw = (float) Math.toDegrees(Math.atan2(dx, -dz));
        double h = Math.toRadians(heading);
        cam[0] = Math.round(carX - CX + behind * (float) Math.sin(h));
        cam[2] = Math.round(carZ - CZ - behind * (float) Math.cos(h));
        cam[3] = Math.round(wrap360(cam[3] - wrap(heading - raw)));
        float up = HEIGHT * height / 100F;
        float back = DISTANCE * distance / 100F;
        cam[1] = Math.round(cam[1] + (easedY - carY) - (up - HEIGHT));
        cam[4] = Math.round(cam[4] + (float) Math.toDegrees(Math.atan2(up, back) - Math.atan2(HEIGHT, DISTANCE)));
    }

    /** An angle in degrees, -180 to 180. */
    private static float wrap(float degrees) {
        float a = degrees % 360F;
        if (a > 180F) {
            a -= 360F;
        } else if (a < -180F) {
            a += 360F;
        }
        return a;
    }

    private static float wrap360(float degrees) {
        float a = degrees % 360F;
        return a < 0F ? a + 360F : a;
    }

    /** One line on the chase camera, for the console. */
    static String describe() {
        return "The chase camera: field of view " + fov + "%, distance " + distance + "%, height " + height
                + "%, smoothing " + smoothingName(smoothing).toLowerCase(java.util.Locale.ROOT)
                + (classic() ? " (the game's own)." : ".");
    }
}
