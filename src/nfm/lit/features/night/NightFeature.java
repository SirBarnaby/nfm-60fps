package nfm.lit.features.night;

import nfm.lit.features.Canvas;
import nfm.lit.features.CarLook;
import nfm.lit.features.DrawQueue;
import nfm.lit.features.Feature;
import nfm.lit.features.FeatureSettings;
import nfm.lit.features.RaceView;
import nfm.lit.features.StageAir;

/**
 * Night mode (night, "Night mode"; the owner, 2026-12-10: "work a bit for a
 * night mode"): a day stage raced at night, graded as the game's own night
 * stages are, darker still, with the cars' lamps lit and the stars out.
 * <p>
 * Its switch has three values: Off; Lights, every racer's lights whenever
 * the lamps are lit (the night stages 10 and 14, and night mode); and
 * Night, which also turns each day stage into night as it is read. A stage
 * whose file says {@code lightson} is night already and is left exactly as
 * it is. Only the look changes: the fog the race reads stays the stage's
 * own, and nothing in a race reads the lamps.
 * <p>
 * With either value on, every racer whose lamps are lit lights the road
 * ahead and the cars and walls in its beams, shadowed by what stands in
 * them, and glows red behind ({@link NightLights}); and the checkpoint each
 * player is to pass next glows ({@link GateGlow}).
 */
public final class NightFeature implements Feature, CarLook {

    public static final String ID = "night";
    /** The switch's values. */
    public static final int OFF = 0;
    public static final int LIGHTS = 1;
    public static final int NIGHT = 2;
    public static final NightFeature FEATURE = new NightFeature();

    /**
     * The night's light, percent added to red, green and blue of everything
     * on the stage (as stage 14's {@code snap(-50,-65,0)}, darker and
     * bluer), and the share of the stage's own light kept in it, so a red
     * evening keeps a trace of its red.
     */
    static final int[] NIGHT_SNAP = {-60, -66, -24};
    static final float OWN_LIGHT = 0.2F;
    /**
     * Before the light, the sky, fog and clouds are dimmed by these shares
     * of red, green and blue (towards a night blue), the ground and its
     * patches by these (towards a dark grey-blue).
     */
    static final float[] SKY_DIM = {0.72F, 0.78F, 0.86F};
    static final float[] GROUND_DIM = {0.68F, 0.7F, 0.8F};

    /* what the frame draws: each car's fan, red glow and lamp glare */
    private static final int FAN = 0;
    private static final int REAR = 1000;
    private static final int GLARE = 2000;
    private static final int GATES = 3000;

    /** Every racer's lights and the shadows in them. */
    final NightLights lights = new NightLights();
    /** At night the next checkpoint glows. */
    final GateGlow gates = new GateGlow();
    /** The stage being read says {@code lightson}: night already. */
    private boolean nightFile;
    /** The stage being read, or last read, is turned into night. */
    private boolean darkening;

    private NightFeature() {
    }

    @Override
    public String id() {
        return ID;
    }

    /** A fresh one for the checks (its own stage state). */
    public static NightFeature forCheck() {
        return new NightFeature();
    }

    /**
     * True if the stage last read was turned into night: the game then
     * lights the cars' lamps and puts out the stars, as a night stage's
     * {@code lightson} does.
     */
    public static boolean darkens() {
        return FeatureSettings.get(ID) == NIGHT && FEATURE.darkening;
    }

    /** True if the stage last read was turned into night by this one (for the checks). */
    public boolean darkened() {
        return darkening;
    }

    @Override
    public void air(int what, int[] c) {
        if (what == StageAir.BEGIN) {
            nightFile = c[0] != 0;
            darkening = FeatureSettings.get(ID) == NIGHT && !nightFile;
            return;
        }
        if (!darkening) {
            return;
        }
        switch (what) {
            case StageAir.SNAP -> {
                for (int k = 0; k < 3; k++) {
                    c[k] = Math.round(NIGHT_SNAP[k] + OWN_LIGHT * c[k]);
                }
            }
            case StageAir.SKY, StageAir.FOG, StageAir.CLOUDS -> dim(c, SKY_DIM);
            case StageAir.GROUND, StageAir.POLYS, StageAir.TEXTURE -> dim(c, GROUND_DIM);
            default -> {
            }
        }
    }

    /** Dims the colour {@code c[0..2]} by the shares {@code by}. */
    private static void dim(int[] c, float[] by) {
        for (int k = 0; k < 3; k++) {
            c[k] = Math.round(c[k] * by[k]);
        }
    }

    @Override
    public void raceStarted(RaceView race) {
        lights.start(race);
        gates.start(race);
    }

    @Override
    public void afterTick(RaceView race) {
        lights.tick(race);
        gates.tick(race);
    }

    @Override
    public void raceEnded(RaceView race) {
        lights.end();
        gates.end();
    }

    @Override
    public void queue(DrawQueue queue) {
        lights.queue(queue, FAN, REAR, GLARE);
        gates.queue(queue, GATES);
    }

    @Override
    public void draw(Canvas canvas, int item) {
        if (item >= GATES) {
            gates.draw(canvas, item - GATES);
        } else if (item >= GLARE) {
            lights.drawGlare(canvas, item - GLARE);
        } else if (item >= REAR) {
            lights.drawRear(canvas, item - REAR);
        } else {
            lights.drawFan(canvas, item - FAN);
        }
    }

    @Override
    public int color(int car, int plane, int rgb) {
        return lights.shade(car, plane, rgb);
    }

    @Override
    public int lamp() {
        return -1;
    }

    @Override
    public boolean bend(int car, int plane, int[] x, int[] y, int[] z, int n, int[] outX, int[] outY, int[] outZ) {
        return false;
    }
}
