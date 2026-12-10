package nfm.lit.features;

/**
 * The weather of the race being played, for the extras whose look changes
 * with it (smoke sinks in rain, a landing throws snow), and what they tell
 * the weather (the explosions, the lumps of snow thrown). The weather extra
 * sets which it is; with that extra off it is dry. Only a look and a sound:
 * nothing in a race reads it.
 */
public final class Weather {

    public static final int DRY = 0;
    public static final int RAIN = 1;
    public static final int RAIN_FOG = 2;
    public static final int SNOW = 3;

    private static volatile int kind;

    /** At most this many explosions are kept; the oldest make way. */
    public static final int BLASTS = 32;
    private static final float[] blastX = new float[BLASTS];
    private static final float[] blastGround = new float[BLASTS];
    private static final float[] blastZ = new float[BLASTS];
    private static final float[] blastSize = new float[BLASTS];
    private static int blasts;

    private Weather() {
    }

    /** A race starts: no explosions yet. */
    public static void raceStarts() {
        blasts = 0;
        lumps = 0;
    }

    /**
     * An explosion's look says where it went off, for what the weather
     * does with it (a blast clears snow, the pieces fly): over ground at
     * height {@code ground}, {@code size} 1 for a dynamite stick.
     */
    public static void blast(float x, float ground, float z, float size) {
        int i = blasts % BLASTS;
        blastX[i] = x;
        blastGround[i] = ground;
        blastZ[i] = z;
        blastSize[i] = size;
        blasts++;
    }

    /** Explosions since the race started; the last {@link #BLASTS} are kept, explosion {@code n} in slot {@code n % BLASTS}. */
    public static int blasts() {
        return blasts;
    }

    public static float blastX(int slot) {
        return blastX[slot];
    }

    public static float blastGround(int slot) {
        return blastGround[slot];
    }

    public static float blastZ(int slot) {
        return blastZ[slot];
    }

    public static float blastSize(int slot) {
        return blastSize[slot];
    }

    /* ------------------------------------------------------------- lumps */

    /** At most this many lumps of snow are kept; the oldest make way. */
    public static final int LUMPS = 64;
    private static final float[] lump = new float[LUMPS * 7];
    private static int lumps;

    /**
     * The snow's look says a lump of it was thrown (a heap run over, a
     * hard landing, a car ploughing): from {@code (x, y, z)}, moving
     * {@code (vx, vy, vz)} a tick, {@code size} units across. For an extra
     * that lets it tumble (PhysX); with none it is only the snow's own puffs.
     */
    public static void lump(float x, float y, float z, float vx, float vy, float vz, float size) {
        int at = lumps % LUMPS * 7;
        lump[at] = x;
        lump[at + 1] = y;
        lump[at + 2] = z;
        lump[at + 3] = vx;
        lump[at + 4] = vy;
        lump[at + 5] = vz;
        lump[at + 6] = size;
        lumps++;
    }

    /** Lumps thrown since the race started; the last {@link #LUMPS} are kept, lump {@code n} in slot {@code n % LUMPS}. */
    public static int lumps() {
        return lumps;
    }

    /** Value {@code k} of the lump in {@code slot}: 0 to 2 its place, 3 to 5 its move a tick, 6 its size. */
    public static float lump(int slot, int k) {
        return lump[slot * 7 + k];
    }

    /** {@link #DRY}, {@link #RAIN}, {@link #RAIN_FOG} or {@link #SNOW}. */
    public static int kind() {
        return kind;
    }

    public static boolean raining() {
        return kind == RAIN || kind == RAIN_FOG;
    }

    public static boolean snowing() {
        return kind == SNOW;
    }

    /** The weather extra says what the weather is. */
    public static void set(int weather) {
        kind = weather;
    }

    /** How high the snow's bed stands over the ground at a place, units. */
    public interface Bed {
        float above(float x, float z);
    }

    private static Bed bed;

    /** The weather extra says where the snow's bed lies (null: none). */
    public static void bed(Bed b) {
        bed = b;
    }

    /** How high the snow's bed stands over the ground at {@code (x, z)}: 0 unless it snows. */
    public static float bedAbove(float x, float z) {
        Bed b = bed;
        return b == null || kind != SNOW ? 0F : b.above(x, z);
    }

    /** The surface seen at {@code (x, z)}, for a mark lying on it: the ground with its craters as drawn, under the snow's bed. */
    public static float surface(float x, float z) {
        return Craters.SEEN.ground(x, z) - bedAbove(x, z);
    }

    /** The weather's splash sound, which a crater's water plays too. */
    public static final String SPLASH_SOUND = "wx-splash";
}
