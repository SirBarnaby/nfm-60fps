package nfm.lit;

import static nfm.lit.features.ExtrasCheck.check;

/**
 * The race's extras go on wherever the race is shown: in every phase whose 3D
 * scene the frames draw ({@link GameSparker#isScenePhase}), and in the moment
 * the game catches before its highlight replay. The highlight the game plays as
 * a race ends was left out of the phases that keep them, so it showed no snow
 * bed, no ruts and the stage's own colours (the card's pictures of a race ended
 * by "You wasted 'em", 2026-12-13). Out of the race (the fade to the results,
 * the results, the menus) they end. In a replay the race takes no tick: its extras stand as its last tick left
 * them, and the weather falls on with the replay (WeatherCheck).
 * {@code java -cp madness.jar nfm.lit.features.ExtrasCheck race}.
 */
public final class ReplayExtrasCheck {

    private static final String F = "race";

    private ReplayExtrasCheck() {
    }

    public static void run() {
        StringBuilder dropped = new StringBuilder();
        int shown = 0;
        for (Phase phase : Phase.values()) {
            if (GameSparker.isScenePhase(phase) || phase == Phase.CAUGHTHIGHLIGHT) {
                shown++;
                if (!FeatureBridge.keepsRace(phase, false)) {
                    dropped.append(' ').append(phase);
                }
            }
        }
        check(F, "the race's extras go on in every phase that shows the race, its highlight replay too",
                shown >= 4 && dropped.isEmpty(),
                shown + " phases show the race" + (dropped.isEmpty() ? ", none ends the extras"
                        : "; these end the extras:" + dropped));
        boolean overRace = FeatureBridge.keepsRace(Phase.SETTINGS, true);
        boolean alone = FeatureBridge.keepsRace(Phase.SETTINGS, false);
        StringBuilder kept = new StringBuilder();
        for (Phase phase : new Phase[] {Phase.POSTGAMEFADEOUT, Phase.POSTGAME, Phase.MAINMENU, Phase.CARSELECT}) {
            if (FeatureBridge.keepsRace(phase, false)) {
                kept.append(' ').append(phase);
            }
        }
        check(F, "out of the race the extras end; the settings opened over the race keep them",
                overRace && !alone && kept.isEmpty(),
                "settings over the race " + (overRace ? "keep" : "end") + " them, on their own "
                        + (alone ? "keep" : "end") + " them" + (kept.isEmpty() ? "; the results and menus end them"
                                : "; kept in:" + kept));
        standStillInReplays();
    }

    /**
     * In a replay the race takes no tick, so what moves is drawn where its last tick left it: a moving polygon
     * drawn at the start of a replay tick and at its end covers the same pixels, where in the race it moves
     * between them. (Moved on and jumping back at each of the replay's ticks, the falling snow shimmered in
     * place.)
     */
    private static void standStillInReplays() {
        int[] was = {Medium.x, Medium.y, Medium.z, Medium.xz, Medium.zy};
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(Medium.w, Medium.h,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        int[] left = new int[4];
        try {
            Precise.end(); // no fractions of the camera left from a frame before
            Medium.x = Medium.y = Medium.z = Medium.xz = Medium.zy = 0;
            Precise.cameraAngles();
            FeatureCanvas canvas = new FeatureCanvas();
            float x0 = Medium.cx - 40F;
            float x1 = Medium.cx + 40F;
            float[] xs = {x0, x1, x1, x0};
            float[] ys = {Medium.cy - 30F, Medium.cy - 30F, Medium.cy + 30F, Medium.cy + 30F};
            float[] zs = {Medium.cz + 500F, Medium.cz + 500F, Medium.cz + 500F, Medium.cz + 500F};
            for (int k = 0; k < 4; k++) {
                g.setColor(java.awt.Color.BLACK);
                g.fillRect(0, 0, image.getWidth(), image.getHeight());
                g.setColor(java.awt.Color.WHITE);
                canvas.begin(g, k % 2, 1F, new ContO[0], 0); // the replay tick's start, then its end
                canvas.still(k < 2); // in a replay, then in the race
                canvas.moving(xs, ys, zs, 40F, 0F, 0F, 4);
                left[k] = leftmost(image, Medium.cy);
            }
        } finally {
            g.dispose();
            Medium.x = was[0];
            Medium.y = was[1];
            Medium.z = was[2];
            Medium.xz = was[3];
            Medium.zy = was[4];
            Precise.cameraAngles();
        }
        check(F, "in a replay the extras' moving pieces stand still, in the race they move between the ticks",
                left[0] >= 0 && left[0] == left[1] && left[2] >= 0 && left[3] - left[2] > 10,
                "a piece moving 40 a tick drawn at the replay tick's start and end from x " + left[0] + " and "
                        + left[1] + "; in the race from " + left[2] + " and " + left[3]);
    }

    /** The first lit pixel along row {@code y}, or -1. */
    private static int leftmost(java.awt.image.BufferedImage image, int y) {
        for (int x = 0; x < image.getWidth(); x++) {
            if ((image.getRGB(x, y) & 0xffffff) != 0) {
                return x;
            }
        }
        return -1;
    }
}
