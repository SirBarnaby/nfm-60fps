package nfm.lit;

/**
 * The player's race as the results screen sums it up (race screens, "The
 * results show how the race went"): the time and each lap's, the top speed,
 * the time in the air and the longest jump, the stunts and the best of them,
 * the damage taken and the repairs. Read from the player's car once a real
 * race tick, after the tick; it never writes the race, so races, replays and
 * run-ahead are as before.
 * <p>
 * Ticks are counted from the countdown, as the race's replay counts them
 * ({@link RaceLog#finishTick}); the race's time runs from the first tick the
 * cars drive, {@link #GO} ticks later.
 */
public final class RaceStats {

    /** The countdown's ticks: the first tick the cars drive, counted from the countdown's first. */
    public static final int GO = 39;
    /** Laps beyond this many are summed up in the last split shown. */
    public static final int MOST_LAPS = 8;
    /* the world's scale (60 units a metre) and a tick of 53 ms: a speed in units a tick as km/h */
    private static final float KMH = 3.6F / (60F * 0.053F);

    private boolean on;
    private int race;
    private int ticks;
    private int goAt = -1;
    private int finishAt = -1;
    private int laps;
    private int nlaps;
    private final int[] lapEnds = new int[MOST_LAPS];
    private float topSpeed;
    private int airTicks;
    private int jump;
    private int longestJump;
    private int stunts;
    private float bestStunt;
    private float damage;
    private int lastHit;
    private int repairs;
    private boolean wasted;

    /** The countdown of a race begins: its numbers start again. Split screen's races are not summed up. */
    public void start() {
        on = !SplitRace.on;
        race++;
        Replays.lastSaved = null; // until this race's replay is written
        ticks = 0;
        goAt = -1;
        finishAt = -1;
        laps = 0;
        nlaps = 0;
        topSpeed = 0F;
        airTicks = 0;
        jump = 0;
        longestJump = 0;
        stunts = 0;
        bestStunt = 0F;
        damage = 0F;
        lastHit = 0;
        repairs = 0;
        wasted = false;
    }

    /**
     * A real race tick has ended. {@code drove} is true if the cars drove in
     * it (the countdown was over), {@code car} is the player's car and
     * {@code cp} the race's standings.
     */
    void afterTick(Madness car, CheckPoints cp, boolean drove) {
        tick(drove, cp.clear[0], cp.nlaps, cp.nsp, car.speed, car.mtouch, car.dest, car.trcnt == 10 ? car.powerup : -1F,
                car.hitmag, car.stat.maxmag);
    }

    /**
     * A real race tick has ended, as the player's car and the standings stand
     * after it: {@code cleared} checkpoints passed of {@code nsp} a lap over
     * {@code nlaps}, the car's {@code speed}, whether a wheel touches, whether
     * it is wasted, the power of a stunt it landed in this tick (or below 0
     * for none) and its damage of {@code maxmag}.
     */
    public void tick(boolean drove, int cleared, int nlapsNow, int nspNow, float speed, boolean touching,
            boolean dest, float landed, int hitmag, int maxmagNow) {
        int tick = ticks++;
        if (!on || finishAt >= 0 || !drove) {
            return;
        }
        if (goAt < 0) {
            goAt = tick;
            lastHit = hitmag;
        }
        nlaps = Math.max(1, nlapsNow);
        int nsp = Math.max(1, nspNow);
        while (laps < nlaps && cleared >= (laps + 1) * nsp) {
            lapEnds[Math.min(laps, MOST_LAPS - 1)] = tick;
            laps++;
        }
        if (laps >= nlaps) {
            finishAt = tick;
        }
        if (!dest) {
            topSpeed = Math.max(topSpeed, Math.abs(speed));
        }
        if (!touching && !dest) {
            airTicks++;
            jump++;
            longestJump = Math.max(longestJump, jump);
        } else {
            jump = 0;
        }
        if (landed >= 1F) { // a landing judged this tick that earned power, as the HUD praises it
            stunts++;
            bestStunt = Math.max(bestStunt, landed);
        }
        int maxmag = Math.max(1, maxmagNow);
        if (hitmag > lastHit) {
            damage += (hitmag - lastHit) / (float) maxmag;
        } else if (hitmag < lastHit && !dest) {
            repairs++; // a repair hoop fixed it all
        }
        lastHit = hitmag;
        wasted |= dest;
    }

    /** Which race this is: a new number for each. */
    public int race() {
        return race;
    }

    /** True if a race was run and is summed up. */
    public boolean shown() {
        return on && goAt >= 0;
    }

    public boolean finished() {
        return finishAt >= 0;
    }

    /** The race's time in ticks, from the first tick the cars drove to the one the player finished in. */
    public int raceTicks() {
        return finishAt - goAt + 1;
    }

    /** How many laps the stage has and how many the player finished. */
    public int laps() {
        return nlaps;
    }

    public int lapsDone() {
        return laps;
    }

    /** Lap {@code i}'s time in ticks (the last shown sums the laps after it too). */
    public int lapTicks(int i) {
        int start = i == 0 ? goAt - 1 : lapEnds[i - 1];
        return lapEnds[i] - start;
    }

    /** The fastest the player's car went, km/h. */
    public int topKmh() {
        return Math.round(topSpeed * KMH);
    }

    public int airTicks() {
        return airTicks;
    }

    public int longestJump() {
        return longestJump;
    }

    public int stunts() {
        return stunts;
    }

    /** The best stunt's power, as the HUD gives it ("Power Up n%"). */
    public int bestStuntPercent() {
        return (int) (100F * bestStunt / 98F);
    }

    /** The damage taken, as a share of what the car can take (more than 1 with repairs between). */
    public float damage() {
        return damage;
    }

    public int repairs() {
        return repairs;
    }

    public boolean wasted() {
        return wasted;
    }

    /** {@code ticks} race ticks as seconds with one decimal, "2.4 s". */
    public static String seconds(int ticks) {
        long tenths = Math.round(ticks * 0.53);
        return tenths / 10 + "." + tenths % 10 + " s";
    }
}
