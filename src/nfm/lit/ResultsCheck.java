package nfm.lit;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import nfm.lit.features.ExtrasCheck;

/**
 * The check of the results' breakdown (race screens, "The results show how
 * the race went"), run with the conveniences' checks
 * ({@code java -cp madness.jar nfm.lit.features.ExtrasCheck qol}): a race
 * of three laps fed to {@link RaceStats} tick by tick sums up as it was
 * run, and a race kept from the results outlives tidying.
 */
public final class ResultsCheck {

    private ResultsCheck() {
    }

    public static void run(String feature) {
        breakdown(feature);
        kept(feature);
    }

    /**
     * Three laps of five checkpoints after the countdown: 100, 120 and 90
     * ticks, at most 200 units a tick, 12 ticks in the air in two jumps, two
     * stunts landed (40 and 70 power) and a bump that earned none, damage
     * of 30% and 50% with a repair between.
     */
    private static void breakdown(String feature) {
        RaceStats r = new RaceStats();
        r.start();
        int[] lapEnd = {RaceStats.GO + 99, RaceStats.GO + 219, RaceStats.GO + 309};
        int cleared = 0;
        int hit = 0;
        for (int t = 0; t < RaceStats.GO + 400; t++) {
            boolean drove = t >= RaceStats.GO;
            int lap = 0;
            while (lap < 3 && t >= lapEnd[lap]) {
                lap++;
            }
            cleared = lap * 5;
            int k = t - RaceStats.GO;
            boolean air = k >= 10 && k < 15 || k >= 50 && k < 57;
            float landed = k == 15 ? 40F : k == 57 ? 70F : k == 80 ? 0F : -1F;
            hit = k == 20 ? 30 : k == 30 ? 0 : k == 60 ? 50 : hit;
            r.tick(drove, cleared, 3, 5, k == 40 ? 200F : 150F, !air, false, landed, hit, 100);
        }
        boolean time = r.finished() && r.raceTicks() == 310 && r.lapsDone() == 3 && r.lapTicks(0) == 100
                && r.lapTicks(1) == 120 && r.lapTicks(2) == 90;
        boolean replay = Replays.raceTicks(RaceStats.GO + 309) == r.raceTicks();
        boolean speed = r.topKmh() == Math.round(200F * 3.6F / (60F * 0.053F));
        boolean air = r.airTicks() == 12 && r.longestJump() == 7 && "0.6 s".equals(RaceStats.seconds(12));
        boolean stunts = r.stunts() == 2 && r.bestStuntPercent() == 71;
        boolean damage = Math.abs(r.damage() - 0.8F) < 1e-4F && r.repairs() == 1 && !r.wasted();
        ExtrasCheck.check(feature, "the results sum up the race as it was run",
                time && replay && speed && air && stunts && damage,
                "time " + r.raceTicks() + " ticks in laps " + r.lapTicks(0) + ", " + r.lapTicks(1) + ", "
                        + r.lapTicks(2) + " (100, 120, 90) " + time + "; as its replay names it " + replay
                        + "; top " + r.topKmh() + " km/h " + speed + "; air " + r.airTicks() + " ticks, longest "
                        + r.longestJump() + " " + air + "; stunts " + r.stunts() + ", best " + r.bestStuntPercent()
                        + "% " + stunts + "; damage " + r.damage() + ", repairs " + r.repairs() + " " + damage);
    }

    /** A race kept from the results is renamed -kept and stays when tidying deletes the old ones round it. */
    private static void kept(String feature) {
        File folder;
        try {
            folder = Files.createTempDirectory("nfm-kept").toFile();
        } catch (IOException ex) {
            ExtrasCheck.check(feature, "a race kept from the results stays", false, "no temporary folder: " + ex);
            return;
        }
        try {
            File keep = touch(folder, Replays.fileName("20200101-000000-000", 3, -1));
            File kept = Replays.keep(keep);
            for (int i = 0; i < Replays.KEEP_LATEST + 5; i++) {
                touch(folder, Replays.fileName(String.format("20260101-%06d-000", i), 3, -1));
            }
            Replays.tidy(folder);
            int left = Replays.list(folder).size();
            boolean stays = kept != null && kept.isFile() && !keep.exists() && kept.getName().endsWith("-kept.nfmr");
            boolean listed = Replays.list(folder).stream().anyMatch(e -> e.kept() && e.file().equals(kept));
            ExtrasCheck.check(feature, "a race kept from the results stays", stays && listed
                    && left == Replays.KEEP_LATEST + 1,
                    "kept as " + (kept == null ? "nothing" : kept.getName()) + " " + stays + ", listed " + listed
                            + "; after tidying " + left + " left (the " + Replays.KEEP_LATEST + " newest and it)");
        } finally {
            File[] files = folder.listFiles();
            if (files != null) {
                for (File f : files) {
                    f.delete();
                }
            }
            folder.delete();
        }
    }

    private static File touch(File folder, String name) {
        File f = new File(folder, name);
        try {
            Files.write(f.toPath(), new byte[] {0});
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
        return f;
    }
}
