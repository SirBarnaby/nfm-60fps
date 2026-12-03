package nfm.lit.features;

import static nfm.lit.features.ExtrasCheck.check;

/**
 * Every race extra, each on its own: a race's start leaves nothing of the
 * race before in the race's state, so a race recorded after another replays
 * alone as it was played. Twice an extra kept the last race's values in its
 * state (the powerups' empty slots, 2026-11-27, and the craters,
 * 2026-12-03); this finds the next one, in an extra added later too.
 * {@code java -cp madness.jar nfm.lit.features.ExtrasCheck race}.
 */
final class RaceStartCheck {

    private static final String F = "race";
    /** What a race is taken to leave in every value of its state: 1234.5 as a float, a large number as an int, true. */
    private static final int LEFT = Float.floatToRawIntBits(1234.5F);
    private static final long SEED = 20261203L;

    private RaceStartCheck() {
    }

    static void run() {
        try {
            for (String id : Features.everyRaceId()) {
                startsClean(id);
            }
        } finally {
            Features.playRecorded("");
            Features.raceStarting(new CheckRace(1, 1), 0L); // no extra plays after the check
            Features.playRecorded(null);
        }
    }

    /**
     * Sets race extra {@code id} up on a made-up race twice: once after
     * something was written into every value of the race's state, as a race
     * played to its end leaves it, and once after nothing (0 and false).
     * The two must be the same: a value the set-up does not set would differ.
     */
    private static void startsClean(String id) {
        CheckRace race = new CheckRace(4, 4);
        Features.playRecorded(id);
        Features.raceStarting(race, SEED);
        RaceInts after = setUpAfter(race, LEFT);
        boolean failed = Features.raceFailedAny();
        RaceInts afterNothing = setUpAfter(race, 0);
        failed |= Features.raceFailedAny();
        int kept = after.differing(afterNothing);
        check(F, id + " starts a race with nothing of the race before in its state",
                after.size() > 0 && kept == 0 && !failed && id.equals(Features.raceIds()),
                kept + " of " + after.size() + " values kept from the race before"
                        + (failed ? "; it failed setting the race up" : ""));
    }

    /** The race's state after {@code bits} was written into its every value and the race set up again. */
    private static RaceInts setUpAfter(CheckRace race, int bits) {
        RaceInts left = saved();
        left.fill(bits);
        left.startRestoring();
        Features.syncRace(left);
        left.endRestoring();
        Features.raceStarting(race, SEED);
        return saved();
    }

    /** The race extras' state now. */
    private static RaceInts saved() {
        RaceInts s = new RaceInts();
        s.startSaving();
        Features.syncRace(s);
        s.endSaving();
        return s;
    }
}
