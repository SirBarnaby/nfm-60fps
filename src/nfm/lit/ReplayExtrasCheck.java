package nfm.lit;

import static nfm.lit.features.ExtrasCheck.check;

/**
 * The race's extras go on wherever the race is shown: in every phase whose 3D
 * scene the frames draw ({@link GameSparker#isScenePhase}), and in the moment
 * the game catches before its highlight replay. The highlight the game plays as
 * a race ends was left out of the phases that keep them, so it showed no snow
 * bed, no ruts and the stage's own colours (the card's pictures of a race ended
 * by "You wasted 'em", 2026-12-13). Out of the race (the fade to the results,
 * the results, the menus) they end.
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
    }
}
