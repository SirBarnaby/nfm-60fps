package nfm.lit.features.weather;

import nfm.lit.features.Rgb;
import nfm.lit.features.Canvas;
import nfm.lit.features.CarShape;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.RaceView;
import nfm.lit.features.realism.RealismFeature;

/**
 * Where the rain or the snow catches the cars' light (weather, "Rain shows
 * where light catches it"; the owner's pick of 2026-12-02, "Lit rain and
 * splashes"; 2026-12-04, the streaks clearly seen in the lights, and only
 * while the lights are on):
 * <ul>
 * <li>each car's lamps, worked out from its own model (the polygons it
 * marks as front and rear lights): on a stage whose lamps are lit (a night
 * stage) a drop or flake in a headlight's beam glitters warm white and one
 * by a tail light glows red, brighter and farther while its brake lamps
 * light; by day the headlights light nothing and the tail lights only the
 * rain of a car whose brake lamps light, and faintly ({@link #glitter}).
 * Only lamps that light do: a wrecked car's, and those a hard hit broke
 * ({@link #lamps}), light nothing, and the brake lamps light only as the car
 * is drawn with them ({@link #brakeLamps}: while Damage and heat is on and
 * the car brakes, not while it reverses with the brake key held). The fall
 * draws more of what falls in the light than the pattern alone holds
 * ({@link #regions}), so a beam is full of streaks. A beam reaches far and
 * its light fades out smoothly, as light does, towards its end and its
 * edges (the owner, 2026-12-05: "Further out, and smoother at the ends"):
 * fewer of what falls there are lit ({@link #glitterShare}) and each less
 * brightly, with no edge where the lit streaks stop;
 * <li>tiny splash crowns bouncing off each car's roof, bonnet and boot in
 * the rain, the faces of its body that look up ({@link #drawCar}).
 * </ul>
 * Only a look: it reads the race's copy and draws.
 */
final class RainLight {

    /**
     * How far a headlight's beam reaches, units; how wide it is to each side
     * and how tall up and down, at the lamp and for each unit of its length;
     * and how far its middle falls along it (it is aimed at the road ahead).
     * Its end and its edges lie where its light has faded to nothing
     * ({@link #BEAM_FADES}), past where it stopped at a line before (2,700
     * units long, a twelfth of its light left there).
     */
    static final float BEAM_LONG = 3060F;
    static final float LAMP_WIDE = 14.2F;
    static final float BEAM_OPENS = 0.59F;
    static final float LAMP_TALL = 7.1F;
    static final float BEAM_TALL = 0.19F;
    static final float BEAM_DIPS = 0.015F;
    /**
     * How a beam's light fades: as {@code exp(-BEAM_FADES (u² + r² - u² r²))},
     * u the share of its length and r 0 on its middle and 1 at its edge. So
     * along its middle as {@code exp(-BEAM_FADES u²)}, across it at the lamp
     * as {@code exp(-BEAM_FADES r²)}, and evener across it the farther out
     * it is, as light spreads in what falls while it fades: smoothly, down
     * to {@link Fall#GLITTERS}, the faintest light a drop still glitters in,
     * all round its edge and all over its end, so the lit streaks dim to
     * nothing there and none stop at a line (the owner, 2026-12-05: "too
     * harsh at the ends ... smoother at the ends").
     */
    static final float BEAM_FADES = (float) Math.log(1.0 / Fall.GLITTERS);
    /** A beam is looked at in this many boxes along it, as the light's own pattern of drops is narrower than a beam is long. */
    static final int BEAM_PARTS = 3;
    /** How far round a tail light what falls glows red, and while the car brakes; and how brightly at most. */
    static final float TAIL_GLOW = 170F;
    static final float BRAKE_GLOW = 260F;
    static final float TAIL_LEVEL = 0.7F;
    /**
     * Of the light's own drops, as many are lit as twice the light there
     * (all of them where it is half or more), so how many are lit fades
     * with the light; by day (only a braking car's tail lights light
     * anything) this share of them, each this bright against the night (the
     * owner, 2026-12-05: "too pronounced during daytime stages. Should be
     * more faint").
     */
    static final float LIT_SHARE = 2F;
    static final float DAY_SHARE = 0.2F;
    static final float DAY_LEVEL = 0.4F;
    /** Cars farther than this from the eye light no rain and splash on no roof. */
    static final float SEEN = 2200F;
    /** Splash sites on each car's upward faces. */
    static final int SITES = 20;
    static final int HEAD_RGB = 0xfff2d2;
    static final int TAIL_RGB = 0xff3a24;
    /** How many lamps a car has: two head and two tail lights. */
    private static final int LAMPS = 4;
    /** Lit regions a car may have in a frame: its beams' parts and its tail lights' glow. */
    private static final int CAR_REGIONS = BEAM_PARTS + 1;

    private int cars;
    /* each car's lamps in its own frame (x, y, z), heads first, then tails */
    private float[] lampLocal = new float[0];
    /* each car's splash sites in its own frame */
    private float[] siteLocal = new float[0];
    /* after the tick: each lamp in the world, and the way the car's nose points */
    private float[] lamp = new float[0];
    private float[] nose = new float[0];
    /* the way across each car's beams, level: x and z */
    private float[] across = new float[0];
    private float[] site = new float[0];
    private float[] carVX = new float[0];
    private float[] carVY = new float[0];
    private float[] carVZ = new float[0];
    private boolean[] lit = new boolean[0];
    private boolean[] braking = new boolean[0];
    /* whether each car's headlights and its tail lights still light */
    private boolean[] heads = new boolean[0];
    private boolean[] tails = new boolean[0];
    private int tick;
    /** Whether the cars' lamps are lit (a night stage). */
    private boolean lampsOn;

    /** Whether car {@code car}'s headlights, or with {@code rear} its tail and brake lights, still light. */
    interface Lamps {
        boolean work(int car, boolean rear);
    }

    /** The cars' lamps as they are drawn: realism's, whose hard hits break them; a check may give its own. */
    Lamps lamps = RealismFeature.FEATURE::lampsWork;

    /** Whether car {@code car}'s brake lamps are drawn lit now. */
    interface BrakeLamps {
        boolean lit(int car);
    }

    /**
     * The cars' brake lamps as they are drawn: realism's, lit while a car
     * brakes; the game's own cars have none (their tail lights light only at
     * night). A check may give its own.
     */
    BrakeLamps brakeLamps = RealismFeature.FEATURE::brakeLampsLit;

    /* the cars near enough to light the frame being drawn */
    private int[] near = new int[0];
    private int nearCount;
    /**
     * In the frame being drawn, where what falls is lit: each a box about
     * {@code (regionX, regionY, regionZ)} reaching {@code regionHalfX},
     * {@code regionHalfY} and {@code regionHalfZ} to each side, round a
     * headlight pair's beams or a car's tail lights' glow. The fall draws
     * the drops lit there besides its own pattern's.
     */
    int regions;
    float[] regionX = new float[0];
    float[] regionY = new float[0];
    float[] regionZ = new float[0];
    float[] regionHalfX = new float[0];
    float[] regionHalfY = new float[0];
    float[] regionHalfZ = new float[0];
    /* whose lamps light each region, whether they are its headlights (else its tail lights), and how far they glow */
    private int[] regionCar = new int[0];
    private boolean[] regionHeads = new boolean[0];
    private float[] regionGlow = new float[0];
    /* the box being found for a region: least and most x, y, z */
    private final float[] box = new float[6];
    private float eyeX;
    private float eyeY;
    private float eyeZ;
    private final float[] look = new float[9];
    private final float[] p = new float[3];
    private final float[] q = new float[3];
    private final float[] cx = new float[3];
    private final float[] cy = new float[3];
    private final float[] cz = new float[3];
    private final float[] mx = new float[3];
    private final float[] my = new float[3];
    private final float[] mz = new float[3];

    /** The colour {@link #glitter} found: a headlight's or a tail light's. */
    int glitterRgb;
    /**
     * Of what falls where {@link #glitter} looked, the share lit (0 to 1):
     * each drop or flake has a share of its own, fixed, and is drawn lit
     * only while it is below this, so how many are lit fades with the light.
     */
    float glitterShare;
    /** For the checks: crowns drawn on cars in the last frame. */
    int crowns;

    /** A race starts in the rain: each car's lamps and the faces of its body the rain bounces off. */
    void start(RaceView r) {
        cars = r.cars;
        if (lit.length < cars) {
            lampLocal = new float[cars * LAMPS * 3];
            siteLocal = new float[cars * SITES * 3];
            lamp = new float[cars * LAMPS * 3];
            nose = new float[cars * 3];
            across = new float[cars * 2];
            site = new float[cars * SITES * 3];
            carVX = new float[cars];
            carVY = new float[cars];
            carVZ = new float[cars];
            lit = new boolean[cars];
            braking = new boolean[cars];
            heads = new boolean[cars];
            tails = new boolean[cars];
            near = new int[cars];
            regionX = new float[cars * CAR_REGIONS];
            regionY = new float[cars * CAR_REGIONS];
            regionZ = new float[cars * CAR_REGIONS];
            regionHalfX = new float[cars * CAR_REGIONS];
            regionHalfY = new float[cars * CAR_REGIONS];
            regionHalfZ = new float[cars * CAR_REGIONS];
            regionCar = new int[cars * CAR_REGIONS];
            regionHeads = new boolean[cars * CAR_REGIONS];
            regionGlow = new float[cars * CAR_REGIONS];
        }
        for (int c = 0; c < cars; c++) {
            lamps(r.shape[c], r.radius[c], c);
            sites(r.shape[c], r.radius[c], c);
            lit[c] = false;
        }
        tick = r.tick;
        lampsOn = r.lightsOn;
        regions = 0;
    }

    /** Whether the cars' lamps are lit on this stage (a night stage): only then do the headlights light what falls. */
    boolean lampsOn() {
        return lampsOn;
    }

    /** Car {@code c}'s four lamps: the middles of its model's left and right front and rear lights, or where they would be. */
    private void lamps(CarShape s, float radius, int c) {
        boolean sized = s != null && s.maxX > s.minX && s.maxZ > s.minZ;
        float half = sized ? (s.maxX - s.minX) / 2F : radius * 0.45F;
        float midY = sized ? (s.minY + s.maxY) / 2F : -10F;
        for (int k = 0; k < LAMPS; k++) {
            boolean head = k < 2;
            float side = k % 2 == 0 ? -1F : 1F;
            float sx = 0F;
            float sy = 0F;
            float sz = 0F;
            float n = 0F;
            if (sized) {
                for (int i = 0; i < s.planes; i++) {
                    if (s.light[i] != (head ? 1 : 2)) {
                        continue;
                    }
                    s.middle(i, p);
                    if ((p[0] < 0F) == (side < 0F)) {
                        sx += p[0];
                        sy += p[1];
                        sz += p[2];
                        n++;
                    }
                }
            }
            int at = (c * LAMPS + k) * 3;
            if (n > 0F) {
                lampLocal[at] = sx / n;
                lampLocal[at + 1] = sy / n;
                lampLocal[at + 2] = sz / n;
            } else {
                lampLocal[at] = side * half * 0.66F;
                lampLocal[at + 1] = midY;
                lampLocal[at + 2] = sized ? head ? s.maxZ : s.minZ : head ? radius : -radius;
            }
        }
    }

    /**
     * Car {@code c}'s splash sites: points on the faces of its body that
     * look up (roof, bonnet, boot), chosen the same way every race, more on
     * the bigger faces.
     */
    private void sites(CarShape s, float radius, int c) {
        float total = 0F;
        int faces = s == null ? 0 : s.planes;
        float[] area = new float[faces];
        float cxm = s == null ? 0F : (s.minX + s.maxX) / 2F;
        float cym = s == null ? 0F : (s.minY + s.maxY) / 2F;
        float czm = s == null ? 0F : (s.minZ + s.maxZ) / 2F;
        for (int i = 0; i < faces; i++) {
            if (s.wheel[i] >= 0) {
                continue;
            }
            float a = s.normal(i, q);
            s.middle(i, p);
            if (q[0] * (p[0] - cxm) + q[1] * (p[1] - cym) + q[2] * (p[2] - czm) < 0F) {
                q[1] = -q[1];
            }
            // the model's y grows downwards: a face that looks up has its outward normal's y well below 0
            if (q[1] < -0.6F && a > 1F) {
                area[i] = a;
                total += a;
            }
        }
        for (int k = 0; k < SITES; k++) {
            int at = (c * SITES + k) * 3;
            if (total <= 0F) {
                siteLocal[at] = (Fall.hash(c, k, 31) - 0.5F) * radius * 0.6F;
                siteLocal[at + 1] = -radius * 0.25F;
                siteLocal[at + 2] = (Fall.hash(c, k, 32) - 0.5F) * radius * 1.4F;
                continue;
            }
            float pick = Fall.hash(c, k, 33) * total;
            int face = 0;
            for (int i = 0; i < faces; i++) {
                if (area[i] > 0F) {
                    face = i;
                    pick -= area[i];
                    if (pick <= 0F) {
                        break;
                    }
                }
            }
            // somewhere inside the face: its middle pulled a random way towards one of its corners
            s.middle(face, p);
            int corner = s.first[face] + (int) (Fall.hash(c, k, 34) * s.count[face]) % Math.max(1, s.count[face]);
            float toward = 0.15F + 0.6F * Fall.hash(c, k, 35);
            siteLocal[at] = p[0] + (s.x[corner] - p[0]) * toward;
            siteLocal[at + 1] = p[1] + (s.y[corner] - p[1]) * toward - 0.5F;
            siteLocal[at + 2] = p[2] + (s.z[corner] - p[2]) * toward;
        }
    }

    /** One tick: where each car's lamps and splash sites are now, and whether it brakes. */
    void tick(RaceView r) {
        if (r.cars != cars) {
            start(r);
        }
        tick = r.tick;
        lampsOn = r.lightsOn;
        for (int c = 0; c < cars; c++) {
            lit[c] = !r.wasted[c];
            if (!lit[c]) {
                continue;
            }
            // the brake lamps as the car is drawn with them: none by day while Damage and heat is off
            braking[c] = brakeLamps.lit(c);
            heads[c] = lamps.work(c, false);
            tails[c] = lamps.work(c, true);
            carVX[c] = r.vx[c];
            carVY[c] = r.vy[c];
            carVZ[c] = r.vz[c];
            r.toWorld(c, 0F, 0F, 0F, q);
            r.toWorld(c, 0F, 0F, 100F, p);
            nose[c * 3] = (p[0] - q[0]) / 100F;
            nose[c * 3 + 1] = (p[1] - q[1]) / 100F;
            nose[c * 3 + 2] = (p[2] - q[2]) / 100F;
            float level = (float) Math.sqrt(nose[c * 3] * nose[c * 3] + nose[c * 3 + 2] * nose[c * 3 + 2]);
            across[c * 2] = level > 1e-4F ? nose[c * 3 + 2] / level : 1F;
            across[c * 2 + 1] = level > 1e-4F ? -nose[c * 3] / level : 0F;
            for (int k = 0; k < LAMPS; k++) {
                int at = (c * LAMPS + k) * 3;
                r.toWorld(c, lampLocal[at], lampLocal[at + 1], lampLocal[at + 2], p);
                lamp[at] = p[0];
                lamp[at + 1] = p[1];
                lamp[at + 2] = p[2];
            }
            for (int k = 0; k < SITES; k++) {
                int at = (c * SITES + k) * 3;
                r.toWorld(c, siteLocal[at], siteLocal[at + 1], siteLocal[at + 2], p);
                site[at] = p[0];
                site[at + 1] = p[1];
                site[at + 2] = p[2];
            }
        }
    }

    /** The frame to be drawn looks from {@code (x, y, z)}: the cars near enough to light what falls, and where they light it. */
    void frame(float x, float y, float z) {
        eyeX = x;
        eyeY = y;
        eyeZ = z;
        nearCount = 0;
        regions = 0;
        for (int c = 0; c < cars; c++) {
            if (!lit[c] || !close(c, SEEN + BEAM_LONG)) {
                continue;
            }
            near[nearCount++] = c;
            if (lampsOn && heads[c]) {
                beams(c);
            }
            if (tails[c] && (lampsOn || braking[c])) {
                glow(c, braking[c] ? BRAKE_GLOW : TAIL_GLOW);
            }
        }
    }

    /**
     * Car {@code c}'s headlight beams as regions, one for each part of
     * their length ({@link #BEAM_PARTS}): the box round both beams there,
     * as their light glitters all the way to their edges.
     */
    private void beams(int c) {
        float nx = nose[c * 3];
        float ny = nose[c * 3 + 1];
        float nz = nose[c * 3 + 2];
        float ax = Math.abs(across[c * 2]);
        float az = Math.abs(across[c * 2 + 1]);
        for (int part = 0; part < BEAM_PARTS; part++) {
            open();
            // the beams' middles and their width at five places along the part: the box holds them all
            for (int n = 0; n <= 4; n++) {
                float along = BEAM_LONG * (part + n / 4F) / BEAM_PARTS;
                float wide = LAMP_WIDE + along * BEAM_OPENS;
                float tall = LAMP_TALL + along * BEAM_TALL;
                for (int k = 0; k < 2; k++) {
                    int at = (c * LAMPS + k) * 3;
                    take(lamp[at] + nx * along, lamp[at + 1] + (ny + BEAM_DIPS) * along, lamp[at + 2] + nz * along,
                            ax * wide + tall, tall, az * wide + tall);
                }
            }
            region(c, true, 0F);
        }
    }

    /**
     * How brightly a beam lights a point {@code along} it from the lamp and
     * {@code off} its middle (r², as {@link #off}), 0 to 1: 1 on its middle
     * at the lamp, {@link Fall#GLITTERS} at its edge and at its end.
     */
    private static float fade(float along, float off) {
        float u = along / BEAM_LONG;
        return (float) Math.exp(-BEAM_FADES * (u * u + off - u * u * off));
    }

    /** Car {@code c}'s tail lights' glow, reaching {@code glow} round each, as a region. */
    private void glow(int c, float glow) {
        open();
        for (int k = 2; k < LAMPS; k++) {
            int at = (c * LAMPS + k) * 3;
            take(lamp[at], lamp[at + 1], lamp[at + 2], glow, glow, glow);
        }
        region(c, false, glow);
    }

    private void open() {
        box[0] = Float.MAX_VALUE;
        box[1] = Float.MAX_VALUE;
        box[2] = Float.MAX_VALUE;
        box[3] = -Float.MAX_VALUE;
        box[4] = -Float.MAX_VALUE;
        box[5] = -Float.MAX_VALUE;
    }

    /** Widens the region's box to hold {@code (x, y, z)} give or take {@code (outX, outY, outZ)}. */
    private void take(float x, float y, float z, float outX, float outY, float outZ) {
        box[0] = Math.min(box[0], x - outX);
        box[1] = Math.min(box[1], y - outY);
        box[2] = Math.min(box[2], z - outZ);
        box[3] = Math.max(box[3], x + outX);
        box[4] = Math.max(box[4], y + outY);
        box[5] = Math.max(box[5], z + outZ);
    }

    /** The box found as region {@code regions}, lit by car {@code c}'s headlights or (glowing {@code glow}) tail lights. */
    private void region(int c, boolean heads, float glow) {
        regionCar[regions] = c;
        regionHeads[regions] = heads;
        regionGlow[regions] = glow;
        regionX[regions] = (box[0] + box[3]) / 2F;
        regionY[regions] = (box[1] + box[4]) / 2F;
        regionZ[regions] = (box[2] + box[5]) / 2F;
        regionHalfX[regions] = (box[3] - box[0]) / 2F;
        regionHalfY[regions] = (box[4] - box[1]) / 2F;
        regionHalfZ[regions] = (box[5] - box[2]) / 2F;
        regions++;
    }

    /** Whether {@code (x, y, z)} lies in region {@code r}'s box. */
    boolean holds(int r, float x, float y, float z) {
        return Math.abs(x - regionX[r]) <= regionHalfX[r] && Math.abs(z - regionZ[r]) <= regionHalfZ[r]
                && Math.abs(y - regionY[r]) <= regionHalfY[r];
    }

    /**
     * Whether the lamps that light region {@code r} (a car's headlights or
     * its tail lights) reach {@code (x, y, z)} at all: cheaper than
     * {@link #glitter}, which finds how brightly.
     */
    boolean reaches(int r, float x, float y, float z) {
        return level(r, x, y, z, false) > 0F;
    }

    /**
     * How brightly region {@code r}'s lamps light {@code (x, y, z)}, 0 to 1;
     * or ({@code bright} false) only whether they do, 1 or 0.
     */
    private float level(int r, float x, float y, float z, boolean bright) {
        int c = regionCar[r];
        float nx = nose[c * 3];
        float ny = nose[c * 3 + 1];
        float nz = nose[c * 3 + 2];
        float best = 0F;
        for (int k = regionHeads[r] ? 0 : 2, last = k + 2; k < last; k++) {
            int at = (c * LAMPS + k) * 3;
            float dx = x - lamp[at];
            float dy = y - lamp[at + 1];
            float dz = z - lamp[at + 2];
            float along = dx * nx + dy * ny + dz * nz;
            float level;
            if (regionHeads[r]) {
                float off = off(dx, dy, dz, along, c);
                if (off >= 1F) {
                    continue;
                }
                // brightest on the beam's middle and near the lamp, fading smoothly to nothing at its edges and its end
                level = bright ? fade(along, off) : 1F;
            } else {
                // a tail light lights only what is behind the car
                float glow = regionGlow[r];
                float d2 = dx * dx + dy * dy + dz * dz;
                if (along > 20F || d2 >= glow * glow) {
                    continue;
                }
                level = bright ? (1F - (float) Math.sqrt(d2) / glow) * (braking[c] ? 1F : TAIL_LEVEL) : 1F;
            }
            if (!bright) {
                return 1F;
            }
            best = Math.max(best, level);
        }
        return best;
    }

    private boolean close(int c, float far) {
        float dx = lamp[c * LAMPS * 3] - eyeX;
        float dz = lamp[c * LAMPS * 3 + 2] - eyeZ;
        return dx * dx + dz * dz < far * far;
    }

    /**
     * How brightly a drop or flake at {@code (x, y, z)} catches a car's
     * light, 0 (not at all) to 1, the light's colour into
     * {@link #glitterRgb} and the share of what falls there that is lit into
     * {@link #glitterShare}: the strongest of the headlight beams it falls
     * through (only while the lamps are lit) and the tail lights it falls by
     * (while they are lit, or the car brakes), as the lit regions hold them;
     * by day, when only a braking car's tail lights light anything, faintly.
     */
    float glitter(float x, float y, float z) {
        float best = 0F;
        int rgb = HEAD_RGB;
        int lastCar = -1;
        boolean lastHeads = false;
        for (int r = 0; r < regions; r++) {
            // a beam's parts are regions in a row: its lamps are looked at once
            if (!holds(r, x, y, z) || regionCar[r] == lastCar && regionHeads[r] == lastHeads) {
                continue;
            }
            lastCar = regionCar[r];
            lastHeads = regionHeads[r];
            float level = level(r, x, y, z, true);
            if (level > best) {
                best = level;
                rgb = regionHeads[r] ? HEAD_RGB : TAIL_RGB;
            }
        }
        glitterRgb = rgb;
        float share = Math.min(1F, LIT_SHARE * best);
        glitterShare = lampsOn ? share : DAY_SHARE * share;
        return lampsOn ? best : DAY_LEVEL * best;
    }

    /**
     * For the checks: how far off car {@code c}'s headlight beams a point
     * lies (below 1 inside, 0 on a beam's middle, as {@link #off}; past a
     * beam's end, as if the beam went on), the nearer of its two; how far
     * along that beam into {@link #beamAlong}.
     */
    float beamOff(int c, float x, float y, float z) {
        float best = Float.MAX_VALUE;
        for (int k = 0; k < 2; k++) {
            int at = (c * LAMPS + k) * 3;
            float dx = x - lamp[at];
            float dy = y - lamp[at + 1];
            float dz = z - lamp[at + 2];
            float along = dx * nose[c * 3] + dy * nose[c * 3 + 1] + dz * nose[c * 3 + 2];
            float off = along <= 0F ? Float.MAX_VALUE : offAt(dx, dy, dz, along, c, false);
            if (off < best || k == 0) {
                best = off;
                beamAlong = along;
            }
        }
        return best;
    }

    /** For the checks: how far along its beam the point {@link #beamOff} last looked at lies, units. */
    float beamAlong;

    /**
     * How far off car {@code c}'s headlight beam a point {@code (dx, dy, dz)}
     * from the lamp lies, {@code along} the nose: below 1 inside, 0 on its
     * middle; 1 or more outside it, behind the lamp or past its end. The
     * beam is wider than it is tall and its middle falls along it.
     */
    private float off(float dx, float dy, float dz, float along, int c) {
        if (along <= 0F || along >= BEAM_LONG) {
            return 1F;
        }
        return offAt(dx, dy, dz, along, c, true);
    }

    /**
     * {@link #off} for a point {@code along} the beam between the lamp and
     * its end; ({@code soon}) 1 as soon as it is found to the side of it.
     */
    private float offAt(float dx, float dy, float dz, float along, int c, boolean soon) {
        // off the beam's middle: to the side (level across the nose) and up or down
        float rx = dx - nose[c * 3] * along;
        float ry = dy - nose[c * 3 + 1] * along - BEAM_DIPS * along;
        float rz = dz - nose[c * 3 + 2] * along;
        float side = rx * across[c * 2] + rz * across[c * 2 + 1];
        float wide = LAMP_WIDE + along * BEAM_OPENS;
        if (soon && side * side >= wide * wide) {
            return 1F;
        }
        float upDown2 = Math.max(0F, rx * rx + ry * ry + rz * rz - side * side);
        float tall = LAMP_TALL + along * BEAM_TALL;
        return side * side / (wide * wide) + upDown2 / (tall * tall);
    }

    /**
     * The frame {@code queue} is filled for: where the cars light what falls
     * in it ({@link #frame}), and in the rain ({@code crowns}) the crowns on
     * each car near the eye, drawn over the car.
     */
    void queue(DrawQueue queue, int base, boolean crowns) {
        queue.look(look);
        frame(queue.eyeX(), queue.eyeY(), queue.eyeZ());
        this.crowns = 0;
        if (!crowns) {
            return;
        }
        for (int n = 0; n < nearCount; n++) {
            int c = near[n];
            float ahead = (lamp[c * LAMPS * 3] - eyeX) * look[0] + (lamp[c * LAMPS * 3 + 1] - eyeY) * look[1]
                    + (lamp[c * LAMPS * 3 + 2] - eyeZ) * look[2];
            if (close(c, SEEN) && ahead > Fall.NEAR + 60F) { // behind or at the eye a car's crowns are not seen
                queue.after(c, base + c);
            }
        }
    }

    /*
     * The light itself in the wet air (the owner, 2026-12-10: "make rain look
     * better in the headlights/taillights"): a headlight's beam is a faint
     * warm haze in the rain or the snow, brightest at the lamp and fading
     * out as its light does ({@link #fade}), drawn as two crossed sheets
     * along it (one level, one turned to the eye) so it reads from behind
     * the car as well as from the side; a tail light a soft red halo, more
     * while the car brakes. See-through and faint: the drops in it carry
     * the light, the haze says where it is.
     */
    /** How much of each pixel the haze covers at the lamp, and how far out it is drawn (its light is faint past that). */
    static final float HAZE = 0.16F;
    static final float HAZE_LONG = 0.75F * BEAM_LONG;
    /** Sheets of haze along a beam, and how wide a sheet is for the beam's width there. */
    static final int HAZE_PARTS = 6;
    static final float HAZE_WIDE = 0.7F;
    /** A tail light's halo: how far it reaches, braking and not, and how much it covers at its middle (by night; by day a third). */
    static final float HALO = 46F;
    static final float BRAKE_HALO = 70F;
    static final float HALO_COVER = 0.42F;
    /** The cars that have haze items. */
    static final int HAZE_CARS = 90;
    /** How far towards white a crown on a car is by night, from the night sky. */
    static final float CROWN_NIGHT = 0.45F;
    /** For the checks: haze sheets and halos drawn in the last frame. */
    int hazed;
    int haloed;

    /** Queues car {@code c}'s haze and halos ({@code base + c}), for each car near enough whose lamps light: over the car. */
    void queueHaze(DrawQueue queue, int base) {
        hazed = 0;
        haloed = 0;
        for (int n = 0; n < nearCount; n++) {
            int c = near[n];
            if (c < HAZE_CARS && (lampsOn && heads[c] || tails[c] && (lampsOn || braking[c]))) {
                queue.after(c, base + c);
            }
        }
    }

    /** Draws car {@code c}'s beams' haze and its tail lights' halos. */
    void drawHaze(Canvas canvas, int c) {
        if (c < 0 || c >= cars || !lit[c]) {
            return;
        }
        if (lampsOn && heads[c]) {
            for (int k = 0; k < 2; k++) {
                beamHaze(canvas, c, k);
            }
        }
        if (tails[c] && (lampsOn || braking[c])) {
            float reach = braking[c] ? BRAKE_HALO : HALO;
            float cover = HALO_COVER * (braking[c] ? 1.3F : 1F) * (lampsOn ? 1F : 1F / 3F);
            for (int k = 2; k < LAMPS; k++) {
                halo(canvas, c, k, reach, cover);
            }
        }
        canvas.glow(0F);
        canvas.dither(1F);
    }

    /** Headlight {@code k} of car {@code c}: its sheets of haze, the nearest part to the lamp the brightest. */
    private void beamHaze(Canvas canvas, int c, int k) {
        int at = (c * LAMPS + k) * 3;
        float nx = nose[c * 3];
        float ny = nose[c * 3 + 1] + BEAM_DIPS;
        float nz = nose[c * 3 + 2];
        float ax = across[c * 2];
        float az = across[c * 2 + 1];
        for (int part = 0; part < HAZE_PARTS; part++) {
            float a0 = HAZE_LONG * part / HAZE_PARTS;
            float a1 = HAZE_LONG * (part + 1) / HAZE_PARTS;
            float light = fade((a0 + a1) * 0.5F, 0F);
            float cover = HAZE * light;
            if (cover < 0.015F) {
                break;
            }
            float x0 = lamp[at] + nx * a0;
            float y0 = lamp[at + 1] + ny * a0;
            float z0 = lamp[at + 2] + nz * a0;
            float x1 = lamp[at] + nx * a1;
            float y1 = lamp[at + 1] + ny * a1;
            float z1 = lamp[at + 2] + nz * a1;
            float w0 = (LAMP_WIDE + a0 * BEAM_OPENS) * HAZE_WIDE;
            float w1 = (LAMP_WIDE + a1 * BEAM_OPENS) * HAZE_WIDE;
            int rgb = canvas.fog(HEAD_RGB, (x0 + x1) * 0.5F, (y0 + y1) * 0.5F, (z0 + z1) * 0.5F);
            canvas.color(rgb);
            canvas.glow(0.5F * light);
            // level, across the nose: seen from above and behind
            canvas.dither(cover * 0.6F);
            sheet(canvas, x0, y0, z0, x1, y1, z1, ax * w0, 0F, az * w0, ax * w1, 0F, az * w1, c);
            // turned to the eye about the beam's middle line: seen from the side
            float mxx = (x0 + x1) * 0.5F - eyeX;
            float myy = (y0 + y1) * 0.5F - eyeY;
            float mzz = (z0 + z1) * 0.5F - eyeZ;
            float bx = ny * mzz - nz * myy;
            float by = nz * mxx - nx * mzz;
            float bz = nx * myy - ny * mxx;
            float bl = (float) Math.sqrt(bx * bx + by * by + bz * bz);
            if (bl > 1e-3F) {
                float t0 = (LAMP_TALL + a0 * BEAM_TALL) * 2F / bl;
                float t1 = (LAMP_TALL + a1 * BEAM_TALL) * 2F / bl;
                canvas.dither(cover * 0.5F);
                sheet(canvas, x0, y0, z0, x1, y1, z1, bx * t0, by * t0, bz * t0, bx * t1, by * t1, bz * t1, c);
            }
            hazed++;
        }
    }

    /** A sheet from {@code (x0..)} to {@code (x1..)}, {@code (w0..)} and {@code (w1..)} to each side at its ends, moving with car {@code c}. */
    private void sheet(Canvas canvas, float x0, float y0, float z0, float x1, float y1, float z1, float wx0,
            float wy0, float wz0, float wx1, float wy1, float wz1, int c) {
        hx[0] = x0 - wx0;
        hy[0] = y0 - wy0;
        hz[0] = z0 - wz0;
        hx[1] = x0 + wx0;
        hy[1] = y0 + wy0;
        hz[1] = z0 + wz0;
        hx[2] = x1 + wx1;
        hy[2] = y1 + wy1;
        hz[2] = z1 + wz1;
        hx[3] = x1 - wx1;
        hy[3] = y1 - wy1;
        hz[3] = z1 - wz1;
        for (int n = 0; n < 4; n++) {
            hmx[n] = carVX[c];
            hmy[n] = carVY[c];
            hmz[n] = carVZ[c];
        }
        canvas.moving(hx, hy, hz, hmx, hmy, hmz, 4);
    }

    /* a halo's hexagon, its corners turned a little off square */
    private static final float[] HEX_COS = new float[6];
    private static final float[] HEX_SIN = new float[6];

    static {
        for (int n = 0; n < 6; n++) {
            double a = n * Math.PI / 3D + 0.26D;
            HEX_COS[n] = (float) Math.cos(a);
            HEX_SIN[n] = (float) Math.sin(a);
        }
    }

    /** Tail light {@code k} of car {@code c}: a soft red halo turned to the eye, a ring of fainter light round a brighter middle. */
    private void halo(Canvas canvas, int c, int k, float reach, float cover) {
        int at = (c * LAMPS + k) * 3;
        float x = lamp[at];
        float y = lamp[at + 1];
        float z = lamp[at + 2];
        canvas.color(canvas.fog(TAIL_RGB, x, y, z));
        for (int ring = 0; ring < 2; ring++) {
            float r = reach * (ring == 0 ? 1F : 0.45F);
            canvas.glow(ring == 0 ? 0.3F : 0.8F);
            canvas.dither(cover * (ring == 0 ? 0.45F : 1F));
            for (int n = 0; n < 6; n++) {
                float across = HEX_COS[n] * r;
                float up = HEX_SIN[n] * r;
                hx[n] = x + look[3] * across + look[6] * up;
                hy[n] = y + look[4] * across + look[7] * up;
                hz[n] = z + look[5] * across + look[8] * up;
                hmx[n] = carVX[c];
                hmy[n] = carVY[c];
                hmz[n] = carVZ[c];
            }
            canvas.moving(hx, hy, hz, hmx, hmy, hmz, 6);
        }
        haloed++;
    }

    private final float[] hx = new float[6];
    private final float[] hy = new float[6];
    private final float[] hz = new float[6];
    private final float[] hmx = new float[6];
    private final float[] hmy = new float[6];
    private final float[] hmz = new float[6];

    /**
     * Draws the crowns bouncing off car {@code c} this tick: at each site
     * whose turn it is, a little spike of water standing up and falling
     * back as it spreads, with a fleck to each side.
     */
    void drawCar(Canvas canvas, int c, int skyRgb) {
        if (c < 0 || c >= cars || !lit[c]) {
            return;
        }
        float dx = lamp[c * LAMPS * 3] - eyeX;
        float dz = lamp[c * LAMPS * 3 + 2] - eyeZ;
        float d = (float) Math.sqrt(dx * dx + dz * dz);
        // farther off a crown is drawn larger, or it would be less than a pixel
        float scale = 1F + d / 600F;
        // in the stage's light: by night a crown is only a faint glint, not a white spike
        canvas.color(Rgb.mix(skyRgb, 0xffffff, lampsOn ? CROWN_NIGHT : 0.88F));
        canvas.dither((lampsOn ? 0.6F : 0.9F) * (1F - 0.7F * d / SEEN));
        for (int k = 0; k < SITES; k++) {
            int period = 2 + (k * 5 + c) % 4;
            if ((tick + k * 3 + c) % period != 0) {
                continue;
            }
            int at = (c * SITES + k) * 3;
            float x = site[at];
            float y = site[at + 1];
            float z = site[at + 2];
            float w = 1.2F * scale;
            float h = (3.5F + 3F * Fall.hash(k, tick, c)) * scale;
            cx[0] = x - look[3] * w;
            cy[0] = y;
            cz[0] = z - look[5] * w;
            cx[1] = x + look[3] * w;
            cy[1] = y;
            cz[1] = z + look[5] * w;
            cx[2] = x;
            cy[2] = y - h;
            cz[2] = z;
            mx[0] = mx[1] = mx[2] = carVX[c];
            mz[0] = mz[1] = mz[2] = carVZ[c];
            my[0] = my[1] = carVY[c];
            my[2] = carVY[c] + h * 0.9F;
            canvas.moving(cx, cy, cz, mx, my, mz, 3);
            // a fleck thrown out to each side
            for (int side = -1; side <= 1; side += 2) {
                float fx = x + look[3] * side * w * 3F;
                float fz = z + look[5] * side * w * 3F;
                float f = 1F * scale;
                cx[0] = fx - look[3] * f;
                cy[0] = y - h * 0.4F;
                cz[0] = fz - look[5] * f;
                cx[1] = fx + look[3] * f;
                cy[1] = y - h * 0.4F;
                cz[1] = fz + look[5] * f;
                cx[2] = fx;
                cy[2] = y - h * 0.4F - f * 1.6F;
                cz[2] = fz;
                mx[0] = mx[1] = mx[2] = carVX[c] + look[3] * side * w * 2F;
                mz[0] = mz[1] = mz[2] = carVZ[c] + look[5] * side * w * 2F;
                my[0] = my[1] = my[2] = carVY[c] + h * 0.5F;
                canvas.moving(cx, cy, cz, mx, my, mz, 3);
            }
            crowns++;
        }
        canvas.dither(1F);
    }
}
