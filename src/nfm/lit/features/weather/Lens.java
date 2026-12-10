package nfm.lit.features.weather;

import nfm.lit.features.Canvas;
import nfm.lit.features.Dice;
import nfm.lit.features.Rgb;

/**
 * The drops on one player's screen in the rain (weather, "Wipers and
 * droplets in the rain"): they land, sit, and some run, pushed outwards
 * from the middle by the air at speed and down by their weight, then dry
 * away. Following close behind another car throws its spray at the screen:
 * many more drops, most of them fine. In snow a few flakes land and melt.
 * <p>
 * A drop is a few flat polygons fixed on the picture: a pale see-through
 * body, a bright glint at its upper left, a darker rim below. A drop that
 * runs leaves a streak (the owner, 2026-12-10: "enhance rain streaks on the
 * screen"): the wet way it came, a see-through strip tapering back from the
 * drop through the places it passed; more of them run, and faster, at speed.
 * <p>
 * As on real glass (the owner, 2026-12-10: the rain streaks on the screen
 * "dont look the best"), a running drop goes in fits: it catches and creeps,
 * then slips on, so its way wanders; its streak is a faint wet film, darker
 * at its edge than the glass, with a few beads left along it, never a bright
 * line.
 */
final class Lens {

    static final int MAX = 192;
    /** The places a running drop's streak goes back through, one every {@link #TRAIL_EVERY} ticks. */
    static final int TRAIL = 7;
    static final int TRAIL_EVERY = 3;
    /** Drops landing a tick in clear air standing still, added at full speed, and added right behind another car. */
    static final float RAIN_RATE = 0.3F;
    static final float RAIN_SPEED_RATE = 0.45F;
    static final float RAIN_TAIL_RATE = 2F;
    static final float SNOW_RATE = 0.16F;
    static final float SNOW_SPEED_RATE = 0.2F;
    static final float SNOW_TAIL_RATE = 0.6F;
    /**
     * A running drop catches on the glass this often a tick, for between these many ticks, and creeps at this
     * share of its pace while caught.
     */
    static final float CATCHES = 0.03F;
    static final int CATCH_LEAST = 2;
    static final int CATCH_MOST = 7;
    static final float CREEPS = 0.3F;
    /** How much of each pixel a streak's film covers at the drop, and its beads. */
    static final float FILM = 0.16F;
    static final float BEADS = 0.3F;
    /** The middle the air pushes drops away from, shares of the picture. */
    private static final float MIDDLE_X = 0.5F;
    private static final float MIDDLE_Y = 0.45F;

    private final float[] x = new float[MAX];
    private final float[] y = new float[MAX];
    private final float[] r = new float[MAX];
    private final float[] age = new float[MAX];
    private final float[] life = new float[MAX];
    /** How readily the drop runs: 0 for one that sits where it landed. */
    private final float[] runs = new float[MAX];
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    /** Ticks a running drop stays caught on the glass. */
    private final int[] caught = new int[MAX];
    /** Each drop's streak: the places it passed, the newest first, and how many. */
    private final float[] trailX = new float[MAX * TRAIL];
    private final float[] trailY = new float[MAX * TRAIL];
    private final int[] trailLength = new int[MAX];
    /** How the wind leans the runners now: their sideways pull, shares of the picture a tick. */
    private float lean;
    private float speedNow;
    private final boolean[] fine = new boolean[MAX];
    private final boolean[] alive = new boolean[MAX];
    private final Dice dice = new Dice(0L, "weather lens");
    /** Whether a running drop catches on the glass: its own stream, so where drops land is as without it. */
    private final Dice catches = new Dice(0L, "weather lens catches");
    private float owed;
    private int oldest;
    int count;
    private boolean snow;

    private final float[] px = new float[Canvas.MAX_CORNERS];
    private final float[] py = new float[Canvas.MAX_CORNERS];

    void reset(long seed, int player, boolean snowing) {
        dice.reset(seed + player, "weather lens");
        catches.reset(seed + player, "weather lens catches");
        java.util.Arrays.fill(alive, false);
        count = 0;
        owed = 0F;
        oldest = 0;
        snow = snowing;
    }

    /**
     * One tick: the player at {@code speed} of their car's top speed (0 to
     * 1), {@code tail} close behind another car (0 not, 1 right behind).
     */
    void tick(float speed, float tail) {
        tick(speed, tail, 0F);
    }

    /** One tick, the wind gusting {@code gust} across the screen (-1 to 1: to the left or to the right). */
    void tick(float speed, float tail, float gust) {
        speedNow = speed;
        lean = 0.0025F * gust;
        owed += snow ? SNOW_RATE + SNOW_SPEED_RATE * speed + SNOW_TAIL_RATE * tail
                : RAIN_RATE + RAIN_SPEED_RATE * speed + RAIN_TAIL_RATE * tail;
        while (owed >= 1F) {
            owed -= 1F;
            land(tail);
        }
        for (int i = 0; i < MAX; i++) {
            if (!alive[i]) {
                continue;
            }
            age[i]++;
            if (runs[i] > 0F) {
                // the air at speed pushes it out from the middle; its weight pulls it down; the wind leans it
                float push = 0.04F * speed * runs[i];
                // it goes in fits: caught on the glass it creeps, then slips on
                if (caught[i] > 0) {
                    caught[i]--;
                } else if (catches.next() < CATCHES) {
                    caught[i] = CATCH_LEAST + (int) (catches.next() * (CATCH_MOST - CATCH_LEAST + 1));
                }
                float pace = caught[i] > 0 ? CREEPS : 1F;
                vx[i] += (((x[i] - MIDDLE_X) * push + lean * runs[i]) * pace - vx[i]) * 0.3F;
                vy[i] += (((y[i] - MIDDLE_Y) * push + 0.013F * runs[i] * r[i] / 0.02F) * pace - vy[i]) * 0.3F;
                if (age[i] % TRAIL_EVERY == 0F) {
                    // the streak: the place it is leaving
                    int at = i * TRAIL;
                    System.arraycopy(trailX, at, trailX, at + 1, TRAIL - 1);
                    System.arraycopy(trailY, at, trailY, at + 1, TRAIL - 1);
                    trailX[at] = x[i];
                    trailY[at] = y[i];
                    trailLength[i] = Math.min(TRAIL, trailLength[i] + 1);
                }
                x[i] += vx[i];
                y[i] += vy[i];
            }
            if (age[i] >= life[i] || x[i] < -0.05F || x[i] > 1.05F || y[i] < -0.05F || y[i] > 1.05F) {
                alive[i] = false;
                count--;
            }
        }
    }

    /** Water or snow thrown at the screen (a powerslide, a ram): {@code drops} drops or flakes at once. */
    void splash(int drops) {
        for (int k = 0; k < drops; k++) {
            land(0F);
        }
    }

    /**
     * A wiper's blade passes: the drops it crosses are wiped off. The
     * blade turns about {@code (px, py)} (shares of the picture), reaches
     * {@code reach} of the picture's height, and went from {@code from} to
     * {@code to} degrees up from pointing right, on a picture
     * {@code aspect} times as wide as high. Returns the drops wiped off.
     */
    int wipe(float px, float py, float reach, float from, float to, float aspect) {
        float low = Math.min(from, to) - 3F;
        float high = Math.max(from, to) + 3F;
        int off = 0;
        for (int i = 0; i < MAX; i++) {
            if (!alive[i]) {
                continue;
            }
            float dx = (x[i] - px) * aspect;
            float dy = py - y[i];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d > reach || d < reach * 0.14F) {
                continue;
            }
            float a = (float) Math.toDegrees(Math.atan2(dy, dx));
            if (a >= low && a <= high) {
                alive[i] = false;
                count--;
                off++;
            }
        }
        // the blade wipes the streaks it crosses: each ends where the blade passed
        for (int i = 0; i < MAX; i++) {
            if (!alive[i]) {
                continue;
            }
            for (int k = 0; k < trailLength[i]; k++) {
                float dx = (trailX[i * TRAIL + k] - px) * aspect;
                float dy = py - trailY[i * TRAIL + k];
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (d <= reach && d >= reach * 0.14F && a >= low && a <= high) {
                    trailLength[i] = k;
                    break;
                }
            }
        }
        return off;
    }

    /** For the checks: whether drop {@code i} is on the screen and runs. */
    boolean runner(int i) {
        return alive[i] && runs[i] > 0F;
    }

    /** For the checks: drop {@code i}'s place, its move a tick, its size, its streak's places: x and y. */
    float x(int i) {
        return x[i];
    }

    float y(int i) {
        return y[i];
    }

    float vx(int i) {
        return vx[i];
    }

    float vy(int i) {
        return vy[i];
    }

    float size(int i) {
        return r[i];
    }

    int trail(int i) {
        return trailLength[i];
    }

    /** For the checks: how long drop {@code i}'s streak is, in shares of the picture's height, on a picture {@code aspect} times as wide. */
    float streak(int i, float aspect) {
        float length = 0F;
        float lx = x[i];
        float ly = y[i];
        for (int k = 0; k < trailLength[i]; k++) {
            float tx = trailX[i * TRAIL + k];
            float ty = trailY[i * TRAIL + k];
            length += (float) Math.hypot((tx - lx) * aspect, ty - ly);
            lx = tx;
            ly = ty;
        }
        return length;
    }

    private void land(float tail) {
        int i = -1;
        for (int k = 0; k < MAX; k++) {
            if (!alive[k]) {
                i = k;
                break;
            }
        }
        if (i < 0) {
            i = oldest;
            oldest = (oldest + 1) % MAX;
        } else {
            count++;
        }
        alive[i] = true;
        x[i] = dice.between(0.02F, 0.98F);
        y[i] = dice.between(0.02F, 0.98F);
        age[i] = 0F;
        vx[i] = 0F;
        vy[i] = 0F;
        caught[i] = 0;
        trailLength[i] = 0;
        // spray from the car ahead is mostly fine drops that dry at once
        fine[i] = dice.next() < 0.3F + 0.5F * tail;
        if (snow) {
            r[i] = dice.between(0.005F, 0.012F);
            life[i] = dice.between(14F, 30F);
            runs[i] = 0F;
        } else if (fine[i]) {
            r[i] = dice.between(0.0035F, 0.007F);
            life[i] = dice.between(9F, 22F);
            runs[i] = 0F;
        } else {
            r[i] = dice.between(0.009F, 0.021F);
            life[i] = dice.between(35F, 95F);
            // more run at speed: the air drives them
            runs[i] = dice.next() < 0.45F + 0.35F * speedNow ? dice.between(0.4F, 1F) : 0F;
        }
    }

    /**
     * Draws the drops on a picture {@code aspect} times as wide as high:
     * bodies in {@code body}, glints in {@code glint}, rims in {@code rim}
     * (0xRRGGBB).
     */
    void draw(Canvas canvas, float aspect, int body, int glint, int rim) {
        for (int i = 0; i < MAX; i++) {
            if (!alive[i]) {
                continue;
            }
            float left = life[i] - age[i];
            float fade = Math.min(1F, left / 6F);
            float size = snow ? r[i] * (1F - age[i] / life[i] * 0.7F) : r[i] * Math.min(1F, (age[i] + 1F) / 2F);
            float rx = size / aspect;
            if (snow) {
                canvas.color(glint);
                canvas.dither(0.85F * fade);
                round(x[i], y[i], rx, size, 6, 0F);
                canvas.screen(px, py, 6);
                continue;
            }
            if (trailLength[i] > 0) {
                streak(canvas, i, aspect, size, body, rim, fade);
            }
            // a running drop is drawn out along its way
            float stretch = runs[i] > 0F ? Math.min(1.2F, (Math.abs(vx[i]) * aspect + Math.abs(vy[i])) / size) : 0F;
            canvas.color(body);
            canvas.dither((fine[i] ? 0.34F : 0.24F) * fade);
            round(x[i], y[i], rx, size, fine[i] ? 6 : 8, stretch);
            canvas.screen(px, py, fine[i] ? 6 : 8);
            if (fine[i]) {
                continue;
            }
            // the rim: a dark sliver along the lower edge
            canvas.color(rim);
            canvas.dither(0.34F * fade);
            for (int k = 0; k < 4; k++) {
                double a = Math.toRadians(25D + k * 43.3D);
                px[k] = x[i] + (float) Math.cos(a) * rx * 0.98F;
                py[k] = y[i] + (float) Math.sin(a) * size * 0.98F;
                px[7 - k] = x[i] + (float) Math.cos(a) * rx * 0.66F;
                py[7 - k] = y[i] + (float) Math.sin(a) * size * 0.6F;
            }
            canvas.screen(px, py, 8);
            // the glint: the sky's light, upper left
            canvas.color(glint);
            canvas.dither(0.8F * fade);
            float gx = x[i] - rx * 0.36F;
            float gy = y[i] - size * 0.38F;
            round(gx, gy, rx * 0.27F, size * 0.22F, 4, 0F);
            canvas.screen(px, py, 4);
        }
    }

    /**
     * Drop {@code i}'s streak: a faint film from the drop back through the
     * places it passed, a little narrower than the drop at its head and
     * narrowing to a thread, darker than the glass ({@code rim}); and on it a
     * bead of water left behind at every other place, in the drops' colour.
     */
    private void streak(Canvas canvas, int i, float aspect, float size, int body, int rim, float fade) {
        int n = trailLength[i] + 1; // the drop, then its streak's places: at most 8, 16 corners
        for (int j = 0; j < n; j++) {
            float ax = pointX(i, j);
            float ay = pointY(i, j);
            int before = Math.max(0, j - 1);
            int after = Math.min(n - 1, j + 1);
            // across the strip: square to its way there, in the picture's own units (its height 1)
            float dx = (pointX(i, before) - pointX(i, after)) * aspect;
            float dy = pointY(i, before) - pointY(i, after);
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len < 1e-5F) {
                dx = 0F;
                dy = 1F;
                len = 1F;
            }
            float half = size * 0.4F * (1F - 0.85F * j / (float) Math.max(1, n - 1));
            float ox = -dy / len * half / aspect;
            float oy = dx / len * half;
            px[j] = ax + ox;
            py[j] = ay + oy;
            px[2 * n - 1 - j] = ax - ox;
            py[2 * n - 1 - j] = ay - oy;
        }
        canvas.color(Rgb.mix(body, rim, 0.6F));
        canvas.dither(FILM * fade);
        canvas.screen(px, py, 2 * n);
        // the beads it left: small, older ones smaller
        canvas.color(body);
        canvas.dither(BEADS * fade);
        for (int j = 2; j < n; j += 2) {
            float bead = size * 0.24F * (1F - 0.5F * j / (float) n);
            round(pointX(i, j), pointY(i, j), bead / aspect, bead, 5, 0F);
            canvas.screen(px, py, 5);
        }
    }

    /** Point {@code j} of drop {@code i}'s streak: the drop itself, then the places it passed, the newest first. */
    private float pointX(int i, int j) {
        return j == 0 ? x[i] : trailX[i * TRAIL + j - 1];
    }

    private float pointY(int i, int j) {
        return j == 0 ? y[i] : trailY[i * TRAIL + j - 1];
    }

    /** A rounded shape of {@code n} corners about {@code (mx, my)}, its trailing side drawn out by {@code stretch}. */
    private void round(float mx, float my, float rx, float ry, int n, float stretch) {
        for (int k = 0; k < n; k++) {
            double a = 2D * Math.PI * (k + 0.5D) / n;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            px[k] = mx + c * rx;
            py[k] = my + s * ry * (s < 0F ? 1F + stretch : 1F);
        }
    }
}
