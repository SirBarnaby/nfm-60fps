package nfm.lit;

import static nfm.lit.features.ExtrasCheck.check;

import nfm.lit.features.CheckRace;
import nfm.lit.features.Features;

/**
 * The way a car goes, as the race works it out from its wheels
 * ({@link Madness#travelHeading}). The owner, 2026-12-03: "The reversing bug
 * still happens, when driving forward." A car going exactly along -z, the
 * map's north-south line, came out going the opposite way at many speeds
 * (its cosine rounded just past -1), so the camera swung round and, after a
 * landing, the car backed up. With a race extra on it goes the way it
 * drives at every speed; a classic race, and a race recorded before the
 * rule, keep the original's maths. Run with the race extras' checks:
 * {@code java -cp madness.jar nfm.lit.features.ExtrasCheck race}.
 */
public final class HeadingCheck {

    /** Speeds a car's four wheels together go along -z, a seventh apart (so not round numbers), up to more than any car's top speed. */
    private static final int SPEEDS = 4800;
    private static final float APART = 7F;

    private HeadingCheck() {
    }

    public static void run(String f) {
        int original = 0;
        int classic = 0;
        int extras = 0;
        int older = 0;
        try {
            Features.playRecorded("");
            Features.raceStarting(new CheckRace(1, 1), 0L);
            for (int k = 1; k <= SPEEDS; k++) {
                float sumZ = -k / APART;
                original += backwards(original(sumZ));
                classic += backwards(Madness.travelHeading(0F, sumZ, 1));
            }
            Features.playRecorded("tailwhip");
            Features.raceStarting(new CheckRace(1, 1), 0L);
            for (int k = 1; k <= SPEEDS; k++) {
                extras += backwards(Madness.travelHeading(0F, -k / APART, 1));
            }
            Features.playByRules(Features.CRATERS); // a race recorded before the rule (format 10)
            for (int k = 1; k <= SPEEDS; k++) {
                older += backwards(Madness.travelHeading(0F, -k / APART, 1));
            }
        } finally {
            Features.playByRules(Features.EVERY_RULE);
            Features.playRecorded("");
            Features.raceStarting(new CheckRace(1, 1), 0L);
            Features.playRecorded(null);
        }
        check(f, "with a race extra on, a car going exactly along -z goes that way at every speed", extras == 0,
                extras + " of " + SPEEDS + " speeds come out the opposite way");
        check(f, "a classic race, and one recorded before the rule, work it out as the original did",
                classic == original && older == original && original > 0,
                classic + " and " + older + " of " + SPEEDS + " speeds the opposite way, as the original's "
                        + original);
    }

    /** 1 if {@code heading} (degrees) is the opposite way to -z, more than 90 degrees off it; 0 if it is that way (180, or 179 by the game's rounding). */
    private static int backwards(int heading) {
        return Math.abs(heading) < 90 ? 1 : 0;
    }

    /** The original game's line, as it stood: the heading of travel {@code (0, sumZ)}, degrees. */
    private static int original(float sumZ) {
        float sumX = 0F;
        double cosHeading = sumZ / Math.sqrt(sumX * sumX + sumZ * sumZ);
        return (int) ((StrictMath.acos(cosHeading) / 0.017453292519943295D) * 1);
    }
}
