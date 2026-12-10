package nfm.lit.features.night;

import static nfm.lit.features.ExtrasCheck.check;
import static nfm.lit.features.ExtrasCheck.n;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import nfm.lit.features.ExtrasCheck;
import nfm.lit.features.FeatureSettings;
import nfm.lit.features.StageAir;

/**
 * Checks night mode (night, "Night mode"): every stage file's air read by
 * day and at night, as the game reads it, and the colours it ends with
 * after the stage's light; the night stages 10 and 14 left alone. That the
 * game then lights the lamps and puts the stars out is shown by a hidden
 * run's log ({@code -Dnfm.night=night}: "the race: ... lamps lit, 40
 * stars, made night by night mode").
 */
public final class NightCheck {

    private static final String F = NightFeature.ID;

    private NightCheck() {
    }

    public static void run() {
        int was = FeatureSettings.get(F);
        try {
            dayStageAtNight();
        } finally {
            FeatureSettings.set(F, was);
        }
    }

    /** Stage 1 by day and at night; the night stages the same either way; every stage darker at night. */
    private static void dayStageAtNight() {
        float[] day = stage("nfm2/1", NightFeature.OFF);
        float[] night = stage("nfm2/1", NightFeature.NIGHT);
        boolean third = night[0] <= day[0] / 3F && night[1] <= day[1] / 3F && night[2] <= day[2] / 3F;
        boolean nightStages = true;
        StringBuilder same = new StringBuilder();
        for (String s : new String[] {"nfm2/10", "nfm2/14"}) {
            float[] off = stage(s, NightFeature.OFF);
            float[] on = stage(s, NightFeature.NIGHT);
            boolean alike = java.util.Arrays.equals(off, on) && !darkened;
            nightStages &= alike;
            same.append(same.isEmpty() ? "" : ", ").append(s).append(alike ? " the same" : " CHANGED");
        }
        // every stage the game has: night ones untouched, day ones at night no brighter than the darkest of the
        // game's own night stages (stage 14) in sky, ground and fog: "dark as the game's own night stages are"
        float[] gameNight = stage("nfm2/14", NightFeature.OFF);
        int stages = 0;
        int darker = 0;
        float brightest = 0F;
        for (String set : new String[] {"nfm1", "nfm2", "mp"}) {
            for (int k = 1; k <= 20; k++) {
                Path file = Path.of("data/stages", set, k + ".txt");
                if (!Files.exists(file)) {
                    continue;
                }
                stages++;
                float[] off = stage(set + "/" + k, NightFeature.OFF);
                float[] on = stage(set + "/" + k, NightFeature.NIGHT);
                if (!darkened && java.util.Arrays.equals(off, on)) {
                    darker++; // a night stage: left as it is
                    continue;
                }
                float share = 0F;
                for (int i = 0; i < 3; i++) {
                    share = Math.max(share, on[i] / Math.max(1F, gameNight[i]));
                }
                brightest = Math.max(brightest, share);
                if (share <= 1F) {
                    darker++;
                }
            }
        }
        check(F, "a day stage at night: sky, ground and fog at most a third as bright; the night stages as they were",
                third && nightStages && stages > 30 && darker == stages,
                "stage 1's sky " + n(night[0]) + " against " + n(day[0]) + " by day, ground " + n(night[1])
                        + " against " + n(day[1]) + ", fog " + n(night[2]) + " against " + n(day[2]) + "; " + same
                        + "; of " + stages + " stages " + darker + " night already or at night as dark as stage 14"
                        + " or darker (the brightest " + n(brightest) + " of stage 14's sky, ground or fog)");
        ExtrasCheck.waiting(F, "the owner signs off night mode", "the owner races a day stage at night, dry, in the"
                + " rain and in the snow, and says whether it reads as night");
    }

    /** Whether the last stage read was made night. */
    private static boolean darkened;

    /**
     * Stage {@code name}'s air read with the night switch at {@code value}:
     * the brightness (luma, 0 to 255) of its sky, ground and fog after the
     * stage's light, as the game colours them.
     */
    private static float[] stage(String name, int value) {
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of("data/stages", name + ".txt"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        FeatureSettings.set(F, value);
        NightFeature night = NightFeature.forCheck();
        int[] c = new int[5];
        c[0] = lines.stream().anyMatch(l -> l.trim().startsWith("lightson")) ? 1 : 0;
        night.air(StageAir.BEGIN, c);
        int[] snap = {0, 0, 0};
        float[] out = new float[3];
        for (String raw : lines) {
            String line = raw.trim();
            int what = line.startsWith("snap") ? StageAir.SNAP : line.startsWith("sky") ? StageAir.SKY
                    : line.startsWith("ground") ? StageAir.GROUND : line.startsWith("fog") ? StageAir.FOG : -1;
            if (what < 0) {
                continue;
            }
            String[] parts = line.substring(line.indexOf('(') + 1, line.indexOf(')')).split(",");
            for (int k = 0; k < 3; k++) {
                c[k] = Integer.parseInt(parts[k].trim());
            }
            night.air(what, c);
            if (what == StageAir.SNAP) {
                System.arraycopy(c, 0, snap, 0, 3);
            } else {
                // the game's colour: the file's, plus the stage's light, within 0 to 255
                float[] rgb = new float[3];
                for (int k = 0; k < 3; k++) {
                    rgb[k] = Math.max(0F, Math.min(255F, c[k] + c[k] * snap[k] / 100F));
                }
                out[what == StageAir.SKY ? 0 : what == StageAir.GROUND ? 1 : 2] = 0.299F * rgb[0] + 0.587F * rgb[1]
                        + 0.114F * rgb[2];
            }
        }
        darkened = night.darkened();
        return out;
    }
}
