package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import nfm.lit.features.Canvas;
import nfm.lit.features.Craters;
import nfm.lit.features.Dice;
import nfm.lit.features.DrawQueue;

/**
 * The rain or the snow falling: every drop and flake has a place in the
 * world, so driving, turning and jumping move you through it (it is not a
 * picture laid over the screen).
 * <p>
 * Nothing is kept from tick to tick. The drops are a pattern that repeats
 * through the world in three layers, fine and close, wider, and far and
 * coarse; where each drop is follows from the tick alone (its place in the
 * pattern, plus its fall and the wind's push for that many ticks), so a
 * race replayed rains the same. For a frame, the drops of each layer inside
 * the picture and that layer's stretch of distance are found, sorted into
 * the game's back-to-front order by distance, and drawn as thin streaks
 * along the way they move past the camera (so they slant back at speed), or
 * as small flakes. The rain also makes splashes on the flat ground.
 * <p>
 * Rain shows where light catches it (the owner's pick of 2026-12-02, "Lit
 * rain and splashes"): against the bright sky a drop is almost invisible,
 * against the ground and darker things it shows, and in a car's headlight
 * beam or by its tail lights it glitters in their colour ({@link RainLight}).
 * At night, while the cars' lamps are lit, the rain and the snow are seen
 * clearly in the lights (the owner, 2026-12-04): what falls in a beam or by
 * a tail light is drawn bright and thick, from a denser pattern of its own
 * ({@link #BEAM_DROPS}), and what falls in the dark faintly. How many are
 * lit and how brightly fade with the light, so a beam fades out smoothly
 * towards its end and its edges, and by day a braking car's tail lights
 * light only a few, faintly (the owner, 2026-12-05).
 */
final class Fall {

    static final int LAYERS = 3;
    /** Nothing falls nearer the eye than this along the view: the game leaves out a polygon that reaches the eye. */
    static final float NEAR = 40F;
    /** Each layer's stretch of distance ends here (and the next begins). */
    static final float[] FAR = {350F, 950F, 2600F};
    /** Each layer's pattern: how wide it is (it repeats beyond), how high, and how far ahead of the eye its middle is kept. */
    private static final float[] SIDE = {1204F, 3270F, 8950F};
    private static final float[] HIGH = {600F, 1000F, 2200F};
    private static final float[] MIDDLE = {217F, 590F, 1610F};
    /** Drops in each layer's pattern; about one in sixteen is inside the picture at a time. */
    private static final int[] DROPS = {4350, 5400, 3900};
    /** The game's distance measure (the root of the distance) goes this high for the farthest drop. */
    static final int SHELLS = 64;
    /** The flat ground's height. */
    static final float GROUND = 250F;
    /**
     * At most this many drops of the three layers are drawn in a frame; at
     * most {@link #SHOWN_LIT} more lit by the lights of the car nearest the
     * eye (the player's: as many as when only it lit the rain, weather,
     * "The rain in the player's lights is as full as when only the player
     * lit it"), and as many by each other car's, all the others together at
     * most {@link #SHOWN_LIT_OTHERS}.
     */
    static final int SHOWN_FALL = 3000;
    static final int SHOWN_LIT = 2400;
    static final int SHOWN_LIT_OTHERS = 4800;
    static final int SHOWN = SHOWN_FALL + SHOWN_LIT + SHOWN_LIT_OTHERS;
    /**
     * The drops only seen in the cars' light: a pattern of its own, this
     * many over a square this wide and from the ground this high, looked at
     * about each place a car lights ({@link RainLight#regions}).
     */
    static final int BEAM_DROPS = 12000;
    private static final float BEAM_SIDE = 2600F;
    static final float BEAM_HIGH = 300F;
    /** Each tick that pattern is sorted into this many cells each way, so a lit place looks only at the drops near it. */
    private static final int CELLS = 24;
    /** The light's own drops are drawn this far from the eye: a beam's far end ({@link RainLight#BEAM_LONG}) is in the picture from the chase camera, and from farther back. */
    static final float LIT_FAR = 4000F;
    private static final float CELL = BEAM_SIDE / CELLS;

    /** How fast rain and snow fall, units a tick, and how many times the wind's speed they drift. */
    static final float RAIN_FALL = 46F;
    static final float SNOW_FALL = 6.5F;
    private static final float RAIN_DRIFT = 6F;
    private static final float SNOW_DRIFT = 2.5F;
    /** How far a flake sways to each side, units, in the nearest layer. */
    private static final float SWAY = 9F;
    /**
     * The gusts: at a squall's peak the rain drifts this many times farther
     * with the wind than in the calm, the snow this many, and what falls
     * comes down this much faster; in the calm this share of the drops
     * falls, at the peak all of them.
     */
    static final float RAIN_GUSTS = 3F;
    static final float SNOW_GUSTS = 5F;
    private static final float GUST_FALLS = 0.25F;
    static final float CALM = 0.8F;
    /** A flake's sway in a lull, and how much more at a gust's peak: it swirls in a gust. */
    private static final float SWIRL_LULL = 1F;
    private static final float SWIRL_GUST = 0.6F;

    /** A flake is at most this long, units, in the nearest layer: what it is in the calm seen from a standing car. */
    static final float FLAKE_LONG = 3.2F;
    /** Driving thins the snowfall out: at this camera speed and above only {@link #SNOW_AT_SPEED} of the flakes are shown. */
    static final float THIN_FULL = 70F;
    static final float SNOW_AT_SPEED = 0.9F;
    /** How much of a raindrop seen against the sky is hidden: against the bright sky rain is almost invisible. */
    static final float SKY_HIDES = 0.8F;
    /** A drop catching a light at least this much is drawn lit. */
    static final float GLITTERS = 0.04F;
    /**
     * A lit drop or flake, by the light it catches over the faintest it
     * glitters in ({@link #litLook}, from none at {@link #GLITTERS}, so the
     * lit fade out with the light and no edge shows where they stop): this
     * many times that towards the light's colour; covering this much more of
     * each pixel for it (its brightness is in its colour, so a streak is
     * never broken into dots; the light's own drops, not seen in the dark,
     * covering only that); this much wider; and glowing this much for it.
     */
    static final float LIT_TINT = 1.5F;
    static final float LIT_COVERS = 3F;
    static final float LIT_WIDER = 0.3F;
    static final float LIT_GLOW = 0.4F;
    /**
     * The least a drop glints in a light, of the most (each drop has its own
     * share, from its size), so the lit streaks are a scatter of brighter
     * and dimmer ones as in a real beam, not one even sheet; and a lit
     * streak tapers this much to its tail, a fine line (the owner,
     * 2026-12-10: the rain in the lights "feels a bit weird").
     */
    static final float GLINT_LEAST = 0.45F;
    static final float LIT_TAPER = 0.7F;
    /**
     * A lit flake: a flake has no streak to carry the light, so it is this
     * much wider again for each share of light, still as long as it is wide.
     */
    static final float FLAKE_LIT_WIDER = 3.2F;
    /** A flake in a tail lamp's light is widened and tinted this share of what a headlight's does: a faint red glow, not sparks (a blind review, 2026-12-11: the night spray "reads as sparks"). */
    static final float TAIL_FLAKE = 0.35F;
    /**
     * At night (the cars' lamps lit) what falls in the dark is drawn this
     * much as plainly as by day, rain and snow, and in these colours: the
     * night sky's in the rain, white greyed by it in the snow.
     */
    static final float NIGHT_DROPS = 0.35F;
    static final float NIGHT_FLAKES = 0.45F;
    /**
     * How much of each pixel a near drop and a near flake cover in the dark (the fall in the calm, before the
     * fog thins it): light enough that the race reads through it (the owner, 2026-12-10: "the game is so
     * barely visible with rain. Its too heavy").
     */
    static final float DROP_COVER = 0.32F;
    static final float FLAKE_COVER = 0.62F;
    /** The longest a raindrop's streak gets at any speed, units, in the nearest layer. */
    static final float RAIN_LONG = 40F;

    /** Splash sites in the pattern, how wide it is, and how many ticks a splash lasts. */
    private static final int SITES = 600;
    private static final float SITE_SIDE = 2600F;
    private static final float SITE_MIDDLE = 760F;
    private static final float SITE_FAR = 1500F;
    static final int SPLASH_TICKS = 3;

    private final float[][] bx = new float[LAYERS][];
    private final float[][] by = new float[LAYERS][];
    private final float[][] bz = new float[LAYERS][];
    /** Each drop's own share of the fall's speed, and where in its sway a flake starts. */
    private final float[][] pace = new float[LAYERS][];
    private final float[][] phase = new float[LAYERS][];
    /* the pattern of drops only seen in the light */
    private final float[] lx = new float[BEAM_DROPS];
    private final float[] ly = new float[BEAM_DROPS];
    private final float[] lz = new float[BEAM_DROPS];
    private final float[] lpace = new float[BEAM_DROPS];
    private final float[] lphase = new float[BEAM_DROPS];
    /* where the tick has carried each of them: within one side (one height) of the pattern's corner */
    private final float[] litX = new float[BEAM_DROPS];
    private final float[] litY = new float[BEAM_DROPS];
    private final float[] litZ = new float[BEAM_DROPS];
    /* those drops by cell: the drops of cell k are inCell[cellFirst[k]] up to inCell[cellFirst[k + 1]] */
    private final int[] cellFirst = new int[CELLS * CELLS + 1];
    private final int[] cellFill = new int[CELLS * CELLS];
    private final int[] inCell = new int[BEAM_DROPS];
    /* the drops in the cells a lit place's box covers */
    private final int[] picked = new int[BEAM_DROPS];

    private boolean snow;
    private Gusts gusts;
    private float reach;
    /** How hard it gusts in the frame being drawn, 0 to 1. */
    float gust;
    /** How far what falls slants in that frame: its drift a tick over its fall a tick. */
    float slant;
    private float fall;
    private float driftX;
    private float driftZ;
    /* the frame's wind: how far it has carried what falls, and which way it pushes now (strength left out) */
    private final double[] carried = new double[2];
    private final float[] way = new float[2];
    private int rgb;
    private int nightRgb;
    private int fogRgb;

    /* the drops shown in the frame being drawn: each one's low end, its move a tick, its streak back and its half width */
    final float[] sx = new float[SHOWN];
    final float[] sy = new float[SHOWN];
    final float[] sz = new float[SHOWN];
    private final float[] svx = new float[SHOWN];
    private final float[] svy = new float[SHOWN];
    private final float[] svz = new float[SHOWN];
    private final float[] tx = new float[SHOWN];
    private final float[] ty = new float[SHOWN];
    private final float[] tz = new float[SHOWN];
    private final float[] half = new float[SHOWN];
    /* each raindrop's backdrop (1: the sky behind it); how much light each catches and whose (read by the checks too) */
    private final float[] backing = new float[SHOWN];
    final float[] shine = new float[SHOWN];
    final int[] shineRgb = new int[SHOWN];
    /** How brightly each drop shown glints in a light, for its own size: some catch it more than others, so a beam is not one even sheet. */
    private final float[] glint = new float[SHOWN];
    /** The cars' lights the rain or the snow catches. */
    RainLight lights;
    /** For the checks, in the last frame drawn: drops or flakes lit by a car's light, and raindrops against the sky. */
    int glittering;
    /** For the checks: of those lit, how many by a tail light (the rest by a headlight). */
    int glitteringRed;
    int skyBacked;
    /** For the checks: of the drops drawn in the last frame, how many come from the pattern only seen in the light. */
    int litOnly;
    private final int[] next = new int[SHOWN];
    private final int[] first = new int[SHELLS];
    int shown;
    /** For the checks: the drops lit in the last frame by each car's light. */
    int[] litByCar = new int[0];
    /**
     * For the checks only: when set, each lit drop shown is also counted in
     * {@link #sharedByCar} for every car whose light holds it, not only for
     * the car whose region showed it first, so a car beside another is not
     * counted short where their beams cross.
     */
    boolean countShared;
    /** The lit drops in each car's light this frame, a drop two cars light counted for both (see {@link #countShared}). */
    int[] sharedByCar = new int[0];
    /* in a frame: each car's budget of lit drops, and how many of its regions are still to look at */
    private int[] litBudget = new int[0];
    private int[] regionsLeft = new int[0];
    /** Of the nearest layer's pattern, how many drops fall in the frame being drawn. */
    int fallingNow;
    /**
     * For the checks: the layers' drops or flakes looked at in the last
     * frame, their moves a tick sideways (each over its own pace) added up,
     * and how many: how hard and which way the wind carries what falls, as
     * it is drawn.
     */
    double sidewaysX;
    double sidewaysZ;
    int sidewaysCount;
    /** The longest drop or flake shown in the last frame, units. */
    float longest;
    /** The nearest a drop shown in the last frame is to the eye along the view, and how many were looked at. */
    float nearest;

    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];
    private int frameTick;

    private final float[] cx = new float[6];
    private final float[] cy = new float[6];
    private final float[] cz = new float[6];
    private final float[] mx = new float[6];
    private final float[] my = new float[6];
    private final float[] mz = new float[6];

    /** Rain (or snow, {@code snowing}) for the race started from {@code seed}, in wind {@code windX, windZ}. */
    void start(long seed, boolean snowing, float windX, float windZ, int skyRgb, int fog, Gusts blowing) {
        snow = snowing;
        gusts = blowing;
        reach = snowing ? SNOW_GUSTS : RAIN_GUSTS;
        fall = snowing ? SNOW_FALL : RAIN_FALL;
        driftX = windX * (snowing ? SNOW_DRIFT : RAIN_DRIFT);
        driftZ = windZ * (snowing ? SNOW_DRIFT : RAIN_DRIFT);
        fogRgb = fog;
        // rain catches the sky's light; snow is white, a little of the sky in it (more of it at night)
        rgb = snowing ? Rgb.mix(0xffffff, skyRgb, 0.1F) : Rgb.mix(skyRgb, 0xffffff, 0.5F);
        nightRgb = snowing ? Rgb.mix(0xffffff, skyRgb, 0.35F) : Rgb.mix(skyRgb, 0xffffff, 0.2F);
        Dice dice = new Dice(seed, "weather fall");
        for (int l = 0; l < LAYERS; l++) {
            int n = DROPS[l];
            if (bx[l] == null) {
                bx[l] = new float[n];
                by[l] = new float[n];
                bz[l] = new float[n];
                pace[l] = new float[n];
                phase[l] = new float[n];
            }
            for (int i = 0; i < n; i++) {
                bx[l][i] = dice.next() * SIDE[l];
                by[l][i] = dice.next() * HIGH[l];
                bz[l][i] = dice.next() * SIDE[l];
                pace[l][i] = dice.between(0.86F, 1.14F);
                phase[l][i] = dice.between(0F, 6.2832F);
            }
        }
        for (int i = 0; i < BEAM_DROPS; i++) {
            lx[i] = dice.next() * BEAM_SIDE;
            ly[i] = dice.next() * BEAM_HIGH;
            lz[i] = dice.next() * BEAM_SIDE;
            lpace[i] = dice.between(0.86F, 1.14F);
            lphase[i] = dice.between(0F, 6.2832F);
        }
    }

    /**
     * Finds what falls in the frame {@code queue} is being filled for,
     * {@code tick} real ticks into the race, the camera moving
     * {@code (camVX, camVY, camVZ)} a tick, and queues it: one item per
     * distance from {@code base} on.
     */
    void queue(DrawQueue queue, int tick, float camVX, float camVY, float camVZ, int base) {
        eyeX = queue.eyeX();
        eyeY = queue.eyeY();
        eyeZ = queue.eyeZ();
        queue.look(look);
        frameTick = tick;
        shown = 0;
        sidewaysX = 0D;
        sidewaysZ = 0D;
        sidewaysCount = 0;
        glittering = 0;
        glitteringRed = 0;
        skyBacked = 0;
        litOnly = 0;
        longest = 0F;
        nearest = Float.MAX_VALUE;
        java.util.Arrays.fill(first, -1);
        // the picture's edges as slopes, widened: between ticks the camera turns a little further
        float slopeX = 0.72F * queue.aspect() * 1.15F;
        float slopeY = 0.72F * 1.15F;
        if (lights != null && lights.regions > 0) {
            lit(tick, camVX, camVY, camVZ, slopeX, slopeY);
        }
        litOnly = shown;
        for (int l = 0; l < LAYERS; l++) {
            layer(l, tick, camVX, camVY, camVZ, slopeX, slopeY);
        }
        for (int k = SHELLS - 1; k >= 0; k--) {
            if (first[k] >= 0) {
                float d = (k + 0.5F) * (k + 0.5F);
                queue.at(eyeX + look[0] * d, eyeY + look[1] * d, eyeZ + look[2] * d, base + k);
            }
        }
    }

    /** The wind at {@code tick}: how hard it blows, how far it has carried what falls and which way it pushes now. */
    private void windNow(int tick) {
        gust = gusts.at(tick);
        gusts.carried(tick, reach, driftX, driftZ, carried);
        gusts.way(tick, driftX, driftZ, way);
    }

    private void layer(int l, int tick, float camVX, float camVY, float camVZ, float slopeX, float slopeY) {
        float side = SIDE[l];
        float high = HIGH[l];
        float from = l == 0 ? NEAR : FAR[l - 1];
        float to = FAR[l];
        // the pattern is looked at around a point ahead of the eye, and from the ground up (or around a high eye)
        float midX = eyeX + look[0] * MIDDLE[l];
        float midZ = eyeZ + look[2] * MIDDLE[l];
        float top = Math.min(GROUND - high, eyeY - high * 0.6F);
        float[] x0 = bx[l];
        float[] y0 = by[l];
        float[] z0 = bz[l];
        float[] p = pace[l];
        // where the wind has carried the drops by now, and how fast it carries them: more in a gust
        windNow(tick);
        double carriedX = carried[0];
        double carriedZ = carried[1];
        double fell = tick + GUST_FALLS * gusts.sum(tick);
        float blow = 1F + reach * gust;
        float falls = 1F + GUST_FALLS * gust;
        slant = (float) Math.sqrt(driftX * driftX + driftZ * driftZ) * blow / (fall * falls);
        // in the calm fewer fall: the last of the pattern only come down in a squall
        int falling = (int) (x0.length * (CALM + (1F - CALM) * Math.min(1F, gust * 1.6F)));
        if (snow) {
            // flakes rush at a moving camera: fewer of them the faster it goes, so the picture stays as calm as at rest
            float cam = (float) Math.sqrt(camVX * camVX + camVY * camVY + camVZ * camVZ);
            falling = (int) (falling * (1F - (1F - SNOW_AT_SPEED) * Math.min(1F, cam / THIN_FULL)));
        }
        fallingNow = falling;
        float fx = look[0];
        float fy = look[1];
        float fz = look[2];
        for (int i = 0; i < falling && shown - litOnly < SHOWN_FALL; i++) {
            float vy = fall * p[i];
            float x = midX + wrap((float) ((x0[i] + p[i] * carriedX - midX) % side), side);
            float z = midZ + wrap((float) ((z0[i] + p[i] * carriedZ - midZ) % side), side);
            float vx = way[0] * p[i] * blow;
            float vz = way[1] * p[i] * blow;
            float rx = x - eyeX;
            float rz = z - eyeZ;
            // level distance first: most drops are out of the layer's stretch whatever their height
            float level = rx * fx + rz * fz;
            if (level < from - high || level > to + high) {
                continue;
            }
            float down = (float) ((y0[i] + vy * fell - top) % high);
            vy *= falls;
            float y = top + (down < 0F ? down + high : down);
            float ry = y - eyeY;
            float d = level + ry * fy;
            if (d < from || d >= to || y > GROUND) {
                continue;
            }
            float across = rx * look[3] + rz * look[5];
            if (Math.abs(across) > d * slopeX + 40F) {
                continue;
            }
            float below = rx * look[6] + ry * look[7] + rz * look[8];
            if (Math.abs(below) > d * slopeY + 60F) {
                continue;
            }
            if (snow) {
                // a flake sways about its line: where it is now, and its move from where it was a tick ago; it
                // swirls more in a gust
                float sway = SWAY * (1F + l * 1.5F) * (SWIRL_LULL + SWIRL_GUST * gust);
                float w = 0.11F + 0.05F * p[i];
                float a = (float) (tick * (double) w) + phase[l][i];
                float nowX = (float) Math.sin(a) * sway;
                float nowZ = (float) Math.cos(a * 0.83F) * sway;
                x += nowX;
                z += nowZ;
                vx += nowX - (float) Math.sin(a - w) * sway;
                vz += nowZ - (float) Math.cos((a - w) * 0.83F) * sway;
            }
            float s = lights == null ? 0F : lights.glitter(x, y, z);
            if (s > 0F && hash(i, l, 61) >= lights.glitterShare) {
                s = 0F; // as many are lit as the light there makes: this one is drawn as in the dark
            }
            sidewaysX += vx / p[i];
            sidewaysZ += vz / p[i];
            sidewaysCount++;
            show(x, y, z, vx, vy, vz, d, p[i], camVX, camVY, camVZ, s, lights == null ? rgb : lights.glitterRgb);
        }
    }

    /**
     * The drops of the pattern only seen in the light that fall in the
     * lit regions ({@link RainLight#regions}) and in the picture: each
     * where the tick puts it, as the layers' drops, shown only as far as a
     * car's light catches it (as many as the light there makes,
     * {@link RainLight#glitterShare}), and once where two regions overlap.
     */
    private void lit(int tick, float camVX, float camVY, float camVZ, float slopeX, float slopeY) {
        windNow(tick);
        double fell = tick + GUST_FALLS * gusts.sum(tick);
        float blow = 1F + reach * gust;
        float falls = 1F + GUST_FALLS * gust;
        // as many of them fall as of the layers' drops: fewer in the calm, and in the snow fewer at speed
        int falling = (int) (BEAM_DROPS * (CALM + (1F - CALM) * Math.min(1F, gust * 1.6F)));
        if (snow) {
            float cam = (float) Math.sqrt(camVX * camVX + camVY * camVY + camVZ * camVZ);
            falling = (int) (falling * (1F - (1F - SNOW_AT_SPEED) * Math.min(1F, cam / THIN_FULL)));
        }
        // where the tick puts each, once for all the regions, and by cell
        java.util.Arrays.fill(cellFirst, 0);
        for (int i = 0; i < falling; i++) {
            litX[i] = around(lx[i] + lpace[i] * carried[0], BEAM_SIDE);
            litZ[i] = around(lz[i] + lpace[i] * carried[1], BEAM_SIDE);
            litY[i] = around(ly[i] + fall * lpace[i] * fell, BEAM_HIGH);
            cellFirst[cell(litX[i], litZ[i]) + 1]++;
        }
        for (int k = 0; k < CELLS * CELLS; k++) {
            cellFirst[k + 1] += cellFirst[k];
            cellFill[k] = cellFirst[k];
        }
        for (int i = 0; i < falling; i++) {
            inCell[cellFill[cell(litX[i], litZ[i])]++] = i;
        }
        float far = LIT_FAR;
        if (litByCar.length < lights.cars) {
            litByCar = new int[lights.cars];
            litBudget = new int[lights.cars];
            regionsLeft = new int[lights.cars];
            sharedByCar = new int[lights.cars];
        }
        java.util.Arrays.fill(litByCar, 0);
        java.util.Arrays.fill(sharedByCar, 0);
        budgets();
        for (int r = 0; r < lights.regions; r++) {
            // each region of a car an even share of what is left of that car's budget
            int car = lights.regionCar[r];
            int left = litBudget[car] - litByCar[car];
            int cap = shown + (left <= 0 ? 0 : Math.max(1, left / Math.max(1, regionsLeft[car])));
            regionsLeft[car]--;
            float midX = lights.regionX[r];
            float midY = lights.regionY[r];
            float midZ = lights.regionZ[r];
            // the box is never wider than the pattern: each drop is in it once at most
            float halfX = Math.min(lights.regionHalfX[r], BEAM_SIDE / 2F - 1F);
            float halfY = lights.regionHalfY[r];
            float halfZ = Math.min(lights.regionHalfZ[r], BEAM_SIDE / 2F - 1F);
            float top = litTop(midY);
            if (!inView(midX, midY, midZ, (float) Math.sqrt(halfX * halfX + halfY * halfY + halfZ * halfZ), far,
                    slopeX, slopeY)) {
                continue;
            }
            // the pattern's corner as seen from the region's middle, and the drops in the cells its box covers
            float cornerX = around(midX, BEAM_SIDE);
            float cornerZ = around(midZ, BEAM_SIDE);
            float cornerY = around(top, BEAM_HIGH);
            // a flake is looked at where its sway has taken it: the drops are picked that far wider, then kept by
            // where they are, so the sway takes as many into the box as out of it
            float sway = snow ? SWAY * 2.5F * (SWIRL_LULL + SWIRL_GUST * gust) : 0F;
            int picks = pick(cornerX, Math.min(halfX + sway, BEAM_SIDE / 2F - 1F), cornerZ,
                    Math.min(halfZ + sway, BEAM_SIDE / 2F - 1F));
            for (int n = 0; n < picks && shown < cap; n++) {
                int i = picked[n];
                float dx = wrap(litX[i] - cornerX, BEAM_SIDE);
                float dz = wrap(litZ[i] - cornerZ, BEAM_SIDE);
                float vx = way[0] * lpace[i] * blow;
                float vy = fall * lpace[i] * falls;
                float vz = way[1] * lpace[i] * blow;
                if (snow) {
                    float w = 0.11F + 0.05F * lpace[i];
                    float a = (float) (tick * (double) w) + lphase[i];
                    float nowX = (float) Math.sin(a) * sway;
                    float nowZ = (float) Math.cos(a * 0.83F) * sway;
                    dx += nowX;
                    dz += nowZ;
                    vx += nowX - (float) Math.sin(a - w) * sway;
                    vz += nowZ - (float) Math.cos((a - w) * 0.83F) * sway;
                }
                if (Math.abs(dx) > halfX || Math.abs(dz) > halfZ) {
                    continue;
                }
                float down = litY[i] - cornerY;
                float x = midX + dx;
                float y = top + (down < 0F ? down + BEAM_HIGH : down);
                float z = midZ + dz;
                if (y > GROUND || Math.abs(y - midY) > halfY || !lights.reaches(r, x, y, z)) {
                    continue;
                }
                float rx = x - eyeX;
                float ry = y - eyeY;
                float rz = z - eyeZ;
                float d = rx * look[0] + ry * look[1] + rz * look[2];
                if (d < NEAR || d >= far || Math.abs(rx * look[3] + rz * look[5]) > d * slopeX + 40F
                        || Math.abs(rx * look[6] + ry * look[7] + rz * look[8]) > d * slopeY + 60F
                        || litBefore(r, x, y, z)) {
                    continue;
                }
                float s = lights.glitter(x, y, z);
                if (s > GLITTERS && hash(i, 0, 59) < lights.glitterShare) {
                    show(x, y, z, vx, vy, vz, d, lpace[i], camVX, camVY, camVZ, s, lights.glitterRgb);
                    litByCar[lights.regionCar[r]]++;
                    if (countShared) {
                        share(r, x, y, z);
                    }
                }
            }
        }
    }

    /**
     * Each car's budget of lit drops this frame ({@link #litBudget}) and
     * its regions ({@link #regionsLeft}): the car nearest the eye
     * {@link #SHOWN_LIT}, as when its light alone lit the rain; each other
     * car with a lit region an even share of {@link #SHOWN_LIT_OTHERS}, at
     * most as much as the nearest's.
     */
    private void budgets() {
        java.util.Arrays.fill(regionsLeft, 0);
        for (int r = 0; r < lights.regions; r++) {
            regionsLeft[lights.regionCar[r]]++;
        }
        int eyeCar = lights.nearestCar();
        int others = 0;
        for (int c = 0; c < lights.cars; c++) {
            if (c != eyeCar && regionsLeft[c] > 0) {
                others++;
            }
        }
        int each = others == 0 ? 0 : Math.min(SHOWN_LIT, SHOWN_LIT_OTHERS / others);
        for (int c = 0; c < lights.cars; c++) {
            litBudget[c] = regionsLeft[c] == 0 ? 0 : c == eyeCar ? SHOWN_LIT : each;
        }
    }

    /**
     * Into {@link #picked}: the drops of the light's pattern in the cells
     * that a box reaching {@code halfX} and {@code halfZ} either way of
     * {@code (cornerX, cornerZ)} covers, each cell once; how many.
     */
    private int pick(float cornerX, float halfX, float cornerZ, float halfZ) {
        int fromX = (int) Math.floor((cornerX - halfX) / CELL);
        int fromZ = (int) Math.floor((cornerZ - halfZ) / CELL);
        int acrossX = Math.min(CELLS, (int) Math.floor((cornerX + halfX) / CELL) - fromX + 1);
        int acrossZ = Math.min(CELLS, (int) Math.floor((cornerZ + halfZ) / CELL) - fromZ + 1);
        int picks = 0;
        for (int a = 0; a < acrossX; a++) {
            int column = Math.floorMod(fromX + a, CELLS) * CELLS;
            for (int b = 0; b < acrossZ; b++) {
                int k = column + Math.floorMod(fromZ + b, CELLS);
                for (int at = cellFirst[k]; at < cellFirst[k + 1]; at++) {
                    picked[picks++] = inCell[at];
                }
            }
        }
        return picks;
    }

    /** Whether any of a ball about {@code (x, y, z)}, {@code round} across, may be in the picture, nearer than {@code far}. */
    private boolean inView(float x, float y, float z, float round, float far, float slopeX, float slopeY) {
        float rx = x - eyeX;
        float ry = y - eyeY;
        float rz = z - eyeZ;
        float d = rx * look[0] + ry * look[1] + rz * look[2];
        if (d + round < NEAR || d - round >= far) {
            return false;
        }
        float reachX = (d + round) * slopeX + 40F + round;
        float reachY = (d + round) * slopeY + 60F + round;
        return Math.abs(rx * look[3] + rz * look[5]) <= reachX
                && Math.abs(rx * look[6] + ry * look[7] + rz * look[8]) <= reachY;
    }

    /** The cell of the light's pattern that a drop {@code (x, z)} of it lies in. */
    private static int cell(float x, float z) {
        return Math.min(CELLS - 1, (int) (x / CELL)) * CELLS + Math.min(CELLS - 1, (int) (z / CELL));
    }

    /** The top of the slab of the light's pattern about a lit place at height {@code midY}: never below the ground. */
    private static float litTop(float midY) {
        return Math.min(GROUND - BEAM_HIGH, midY - BEAM_HIGH / 2F);
    }

    /** Whether a lit region before {@code r} holds the drop at {@code (x, y, z)} in its light: it was shown there. */
    /** Counts the drop at {@code (x, y, z)} that region {@code r} showed in {@link #sharedByCar} for each car whose light holds it. */
    private void share(int r, float x, float y, float z) {
        int car = lights.regionCar[r];
        sharedByCar[car]++;
        long counted = 1L << car;
        for (int q = 0; q < lights.regions; q++) {
            int c = lights.regionCar[q];
            if ((counted & 1L << c) == 0 && inRegion(q, x, y, z)) {
                sharedByCar[c]++;
                counted |= 1L << c;
            }
        }
    }

    private boolean litBefore(int r, float x, float y, float z) {
        for (int q = 0; q < r; q++) {
            if (inRegion(q, x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** Whether lit region {@code q} looks at the light's own drops at {@code (x, y, z)}: in its box, in its band of the pattern, and in its light. */
    private boolean inRegion(int q, float x, float y, float z) {
        float topQ = litTop(lights.regionY[q]);
        return y >= topQ && y < topQ + BEAM_HIGH
                && Math.abs(x - lights.regionX[q]) <= Math.min(lights.regionHalfX[q], BEAM_SIDE / 2F - 1F)
                && Math.abs(z - lights.regionZ[q]) <= Math.min(lights.regionHalfZ[q], BEAM_SIDE / 2F - 1F)
                && Math.abs(y - lights.regionY[q]) <= lights.regionHalfY[q] && lights.reaches(q, x, y, z);
    }

    /**
     * Whether one of the light's own drops may fall at {@code (x, y, z)}
     * (above the ground, where a lit region looks at them, as
     * {@link #lit} places them), so a check can tell how many are lit for
     * the room they have.
     */
    boolean inLitRoom(float x, float y, float z) {
        if (lights == null || y > GROUND) {
            return false;
        }
        for (int q = 0; q < lights.regions; q++) {
            if (inRegion(q, x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** {@code v} into 0 up to {@code side}, as the pattern repeats. */
    private static float around(double v, float side) {
        return (float) (v - side * Math.floor(v / side));
    }

    /** {@code v} (already within one {@code side} of 0 either way) into the half side either way of 0. */
    private static float wrap(float v, float side) {
        float halfSide = side / 2F;
        return v < -halfSide ? v + side : v >= halfSide ? v - side : v;
    }

    /**
     * One drop in the picture, {@code d} from the eye along the view,
     * catching light {@code lit} (0 to 1) in colour {@code litRgb}: its
     * streak, and its place in the order.
     */
    private void show(float x, float y, float z, float vx, float vy, float vz, float d, float size, float camVX,
            float camVY, float camVZ, float lit, int litRgb) {
        int i = shown++;
        shine[i] = lit;
        shineRgb[i] = litRgb;
        float f = size * 97.13F;
        glint[i] = GLINT_LEAST + (1F - GLINT_LEAST) * (f - (float) Math.floor(f));
        nearest = Math.min(nearest, d);
        sx[i] = x;
        sy[i] = y;
        sz[i] = z;
        svx[i] = vx;
        svy[i] = vy;
        svz[i] = vz;
        // the way it moves past the camera: its streak lies back along that
        float rx = vx - camVX;
        float ry = vy - camVY;
        float rz = vz - camVZ;
        float speed = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (speed < 1e-3F) {
            rx = 0F;
            ry = 1F;
            rz = 0F;
            speed = 1F;
        }
        float length;
        if (snow) {
            // a flake a few pixels across at any distance. It stays a flake however fast the camera passes
            // it: as long as it is standing still in the snowfall, never drawn out into a streak
            // (a tail lamp's dim red only tints a flake a little and widens it less: a big red triangle read as a spark)
            float wider = FLAKE_LIT_WIDER * litLook(lit) * (shineRgb[i] == RainLight.TAIL_RGB ? TAIL_FLAKE : 1F);
            half[i] = (0.25F + 0.32F * (size - 0.86F) / 0.28F) * (1F + d / 190F) * (1F + wider);
            length = Math.max(2F * half[i], Math.min(FLAKE_LONG, speed * 0.45F) * (1F + d / 1400F));
        } else {
            half[i] = Math.max(0.22F, d * 0.0014F) * (1F + 0.5F * gust);
            // what is behind it: the sky if the line from the eye through it goes on up, else the ground
            float ex = x - eyeX;
            float ey = y - eyeY;
            float ez = z - eyeZ;
            float up = -ey / Math.max(1F, (float) Math.sqrt(ex * ex + ey * ey + ez * ez));
            backing[i] = Math.max(0F, Math.min(1F, (up + 0.015F) / 0.06F));
            half[i] *= 1F + LIT_WIDER * litLook(lit);
            // what a drop moves in a short exposure: at speed only a little longer than standing (the owner,
            // 2026-12-01: "the streaks extend a lot when driving")
            length = Math.max(14F, Math.min(RAIN_LONG, speed * 0.24F)) * (1F + d / 1100F);
        }
        longest = Math.max(longest, length);
        tx[i] = -rx / speed * length;
        ty[i] = -ry / speed * length;
        tz[i] = -rz / speed * length;
        // the tail must not reach the eye either
        float tail = d + tx[i] * look[0] + ty[i] * look[1] + tz[i] * look[2];
        if (tail < NEAR) {
            float keep = Math.max(0F, (d - NEAR) / Math.max(1e-3F, d - tail));
            tx[i] *= keep;
            ty[i] *= keep;
            tz[i] *= keep;
        }
        int shell = Math.min(SHELLS - 1, (int) Math.sqrt(distance(x, y, z)));
        next[i] = first[shell];
        first[shell] = i;
    }

    private float distance(float x, float y, float z) {
        float dx = x - eyeX;
        float dy = y - eyeY;
        float dz = z - eyeZ;
        return (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Draws the drops at distance {@code shell}. */
    void draw(Canvas canvas, int shell) {
        if (shell < 0 || shell >= SHELLS || first[shell] < 0) {
            return;
        }
        // farther off they sink into the fog and thin out; at night only what the lights catch is plain
        boolean night = lights != null && lights.lampsOn();
        float far = Math.min(1F, shell * shell / FAR[LAYERS - 1]);
        int colour = Rgb.mix(night ? nightRgb : rgb, fogRgb, 0.75F * far);
        float cover = (snow ? FLAKE_COVER * (1F - 0.42F * far) : DROP_COVER * (1F + 0.3F * gust - 0.55F * far))
                * (night ? snow ? NIGHT_FLAKES : NIGHT_DROPS : 1F);
        canvas.color(colour);
        canvas.dither(cover);
        boolean litLast = false;
        for (int i = first[shell]; i >= 0; i = next[i]) {
            streak(i);
            float s = shine[i];
            if (s > GLITTERS) {
                // it glitters in the light it falls through, as brightly as that light; at the faintest it glitters
                // in, it looks as in the dark (the light's own drops, not seen in the dark, not at all)
                float look = litLook(s);
                boolean tail = shineRgb[i] == RainLight.TAIL_RGB;
                float tint = LIT_TINT * look * glint[i] * (snow && tail ? TAIL_FLAKE : 1F);
                canvas.color(Rgb.mix(colour, shineRgb[i], Math.min(1F, tint)));
                canvas.glow(LIT_GLOW * look);
                canvas.dither(Math.min(1F, (i < litOnly ? 0F : cover) + LIT_COVERS * look));
                litLast = true;
                glittering++;
                if (tail) {
                    glitteringRed++;
                }
            } else {
                if (litLast) {
                    canvas.color(colour);
                    canvas.glow(0F);
                    litLast = false;
                }
                if (snow) {
                    canvas.dither(cover);
                } else {
                    canvas.dither(cover * (1F - SKY_HIDES * backing[i]));
                    if (backing[i] > 0.5F) {
                        skyBacked++;
                    }
                }
            }
            canvas.moving(cx, cy, cz, svx[i], svy[i], svz[i], snow ? 3 : 4);
        }
        if (litLast) {
            canvas.glow(0F);
        }
    }

    /** Drop {@code i}'s four corners: from its low end back along its streak, facing the eye. */
    private void streak(int i) {
        float lx = tx[i];
        float ly = ty[i];
        float lz = tz[i];
        float ex = sx[i] - eyeX;
        float ey = sy[i] - eyeY;
        float ez = sz[i] - eyeZ;
        float ax = ly * ez - lz * ey;
        float ay = lz * ex - lx * ez;
        float az = lx * ey - ly * ex;
        float len = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        if (len < 1e-4F) {
            // seen end on: any way across will do
            ax = look[3];
            ay = look[4];
            az = look[5];
            len = 1F;
        }
        float w = half[i] / len;
        ax *= w;
        ay *= w;
        az *= w;
        if (snow) {
            // a flake: a small triangle, as concept B's (the owner, 2026-12-12, picked it), its point to its low
            // end or its far one, flake by flake; as much of the view as the four-cornered flake was
            boolean down = (i & 1) == 0;
            float bx = sx[i] + (down ? lx : 0F);
            float by = sy[i] + (down ? ly : 0F);
            float bz = sz[i] + (down ? lz : 0F);
            cx[0] = down ? sx[i] : sx[i] + lx;
            cy[0] = down ? sy[i] : sy[i] + ly;
            cz[0] = down ? sz[i] : sz[i] + lz;
            cx[1] = bx + ax;
            cy[1] = by + ay;
            cz[1] = bz + az;
            cx[2] = bx - ax;
            cy[2] = by - ay;
            cz[2] = bz - az;
            return;
        }
        // a streak tapers to its tail; a lit one less, a fine bright line
        float taper = shine[i] > GLITTERS ? LIT_TAPER : 0.35F;
        cx[0] = sx[i] - ax;
        cy[0] = sy[i] - ay;
        cz[0] = sz[i] - az;
        cx[1] = sx[i] + ax;
        cy[1] = sy[i] + ay;
        cz[1] = sz[i] + az;
        cx[2] = sx[i] + lx + ax * taper;
        cy[2] = sy[i] + ly + ay * taper;
        cz[2] = sz[i] + lz + az * taper;
        cx[3] = sx[i] + lx - ax * taper;
        cy[3] = sy[i] + ly - ay * taper;
        cz[3] = sz[i] + lz - az * taper;
    }

    /* ---------------------------------------------------------- splashes */

    /** Splashes drawn by the last {@link #splashes}. */
    int splashed;

    /**
     * Draws the rain's splashes on the flat ground in front of the eye:
     * each a ring that spreads and fades over {@link #SPLASH_TICKS} ticks,
     * with a little crown standing in its first. A ground item: everything
     * that stands on the ground covers them.
     */
    void splashes(Canvas canvas) {
        splashed = 0;
        if (snow || eyeY >= GROUND - 4F) {
            return;
        }
        float midX = eyeX + look[0] * SITE_MIDDLE;
        float midZ = eyeZ + look[2] * SITE_MIDDLE;
        float slope = 0.72F * 16F / 9F * 1.6F;
        for (int s = 0; s < SITES; s++) {
            int period = 5 + s % 8;
            int since = frameTick + s * 7;
            int age = since % period;
            if (age >= SPLASH_TICKS) {
                continue;
            }
            // a new place every time the site comes round
            int round = since / period;
            float x = midX + wrap(hash(s, round, 1) * SITE_SIDE - mod(midX, SITE_SIDE), SITE_SIDE);
            float z = midZ + wrap(hash(s, round, 2) * SITE_SIDE - mod(midZ, SITE_SIDE), SITE_SIDE);
            float rx = x - eyeX;
            float rz = z - eyeZ;
            float d = rx * look[0] + (GROUND - eyeY) * look[1] + rz * look[2];
            if (d < NEAR + 30F || d > SITE_FAR || Math.abs(rx * look[3] + rz * look[5]) > d * slope) {
                continue;
            }
            splash(canvas, x, z, age, d, 0.7F + 0.6F * hash(s, round, 3));
            splashed++;
        }
    }

    private void splash(Canvas canvas, float x, float z, int age, float d, float size) {
        // farther off a splash is drawn larger, or it would be less than a pixel
        float scale = size * (1F + d / 500F);
        float grows = 2.2F * scale;
        float r = 1.2F * scale + grows * age;
        float y = Craters.SEEN.ground(x, z) - 0.5F; // the flat ground, or a crater's bowl or lip
        float fade = 1F - age / (float) SPLASH_TICKS;
        canvas.color(Rgb.mix(rgb, fogRgb, 0.5F * Math.min(1F, d / SITE_FAR)));
        canvas.dither(0.35F * fade);
        for (int k = 0; k < 6; k++) {
            float a = k * 1.0472F;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            cx[k] = x + c * r;
            cy[k] = y;
            cz[k] = z + s * r;
            mx[k] = c * grows;
            my[k] = 0F;
            mz[k] = s * grows;
        }
        canvas.moving(cx, cy, cz, mx, my, mz, 6);
        if (age == 0) {
            // the crown: a little spike of water standing where the drop hit, facing the eye, falling back
            float w = 1.1F * scale;
            float h = 6F * scale;
            canvas.dither(0.7F);
            cx[0] = x - look[3] * w;
            cy[0] = y;
            cz[0] = z - look[5] * w;
            cx[1] = x + look[3] * w;
            cy[1] = y;
            cz[1] = z + look[5] * w;
            cx[2] = x;
            cy[2] = y - h;
            cz[2] = z;
            mx[0] = mx[1] = mx[2] = 0F;
            mz[0] = mz[1] = mz[2] = 0F;
            my[0] = my[1] = 0F;
            my[2] = h * 0.8F;
            canvas.moving(cx, cy, cz, mx, my, mz, 3);
        }
    }

    private static float mod(float v, float side) {
        float m = v % side;
        return m < 0F ? m + side : m;
    }

    /** How lit a drop catching light {@code s} looks: none at {@link #GLITTERS} and below, 1 in a light's full. */
    static float litLook(float s) {
        return Math.max(0F, (s - GLITTERS) / (1F - GLITTERS));
    }

    /** A number from 0 to 1 from three whole numbers, the same every time. */
    static float hash(int a, int b, int c) {
        int h = a * 0x9E3779B1 + b * 0x85EBCA77 + c * 0xC2B2AE3D;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h >>> 8) / (float) (1 << 24);
    }
}
