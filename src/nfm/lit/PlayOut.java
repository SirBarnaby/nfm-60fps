package nfm.lit;

/**
 * How far behind the race the presenter's frames are shown while the
 * player's car cannot move: the countdown, and a big custom game's
 * staggered start until the player's group goes.
 * <p>
 * A frame shows the race between the last two ticks the game thread has
 * handed over. When the game thread takes longer than a tick to record a
 * tick's scene (32 cars bunched on the grid on a laptop: 65-70 ms against a
 * 53 ms tick), the next ticks come late and in a burst, and the frames
 * stood still and then jumped, 0.6 to 1.4 s at a time (owner's PC,
 * 2026-12-01). Here every tick's poses are kept as they come (not only the
 * one a scene was recorded for), and the frames are shown far enough behind
 * that the tick they need has always come: the race moves evenly, a little
 * later than it happens.
 * <p>
 * Only while the player waits: then nothing the player presses moves their
 * car, so being behind adds no input lag. The delay goes back to nothing
 * by the time the player can drive, and in the race it is nothing, so a
 * race's frames are placed exactly as before. It grows and shrinks a
 * little at a time (the race shown runs at half speed while it grows and a
 * quarter faster while it shrinks), never with a jump. Presenter thread
 * only; the race never sees it.
 */
final class PlayOut {

    /** Ticks' poses kept: 0.85 s of them, more than the most the frames are ever behind. */
    static final int KEPT = 16;
    /** Never further behind than this. */
    static final long MOST_NANOS = 400_000_000L;
    /** How fast the delay may grow and shrink, as a share of the time that passes. */
    static final double RISE = 0.5D;
    static final double FALL = 0.25D;
    /** How late ticks came is taken over this long. */
    static final long WINDOW_NANOS = 2_000_000_000L;
    /**
     * How fast the most the ticks needed lets go once they need less: a
     * slow tick (the start's first, still compiling) holds the frames that
     * far behind only for a few seconds.
     */
    static final double PEAK_FALL = 0.1D;
    /** A little more than the latest tick needed, for a frame or a tick a little later than any yet. */
    static final long MARGIN_NANOS = 3_000_000L;
    private static final long LONGEST_STEP_NANOS = 50_000_000L;

    private final PoseSpan[] spans = new PoseSpan[KEPT];
    /* the ticks' poses as they came, oldest first from first, count of them */
    private int first;
    private int count;
    /* how late each tick came after it was due, and when, oldest first from lateFirst */
    private final long[] late = new long[64];
    private final long[] lateAt = new long[64];
    private int lateFirst;
    private int lateCount;
    private double delay;
    /** The most the ticks have needed lately, letting go slowly ({@link #PEAK_FALL}): the delay aims at it. */
    private long peak;
    private long lastShowAt;

    /** The span {@link #pick} chose, and how far through it. */
    PoseSpan chosen;
    float alpha;

    PlayOut() {
        for (int i = 0; i < KEPT; i++) {
            spans[i] = new PoseSpan();
        }
    }

    /**
     * Frames of a race are shown again after none were (a new race, a
     * pause, a test's screenshot): the next frame goes on from as far behind
     * as the last one was, as if no time had passed. Starting from nothing
     * again would take the frames a third of a second to fall behind again,
     * the race slowed all the while (owner's PC, round 8).
     */
    void resume() {
        lastShowAt = 0L;
    }

    /** Nothing kept: the ticks' clock started again. */
    private void forgetTicks() {
        count = 0;
        first = 0;
        lateCount = 0;
        lateFirst = 0;
    }

    /** A real tick's poses (never the run-ahead tick's), come at {@code arrivedNanos}. */
    void add(PoseSpan s, long arrivedNanos) {
        if (count > 0 && s.startNanos <= spans[(first + count - 1) % KEPT].startNanos) {
            forgetTicks(); // the ticks' clock started again
        }
        int at;
        if (count < KEPT) {
            at = (first + count++) % KEPT;
        } else {
            at = first;
            first = (first + 1) % KEPT;
        }
        spans[at].copyFrom(s);
        int l;
        if (lateCount < late.length) {
            l = (lateFirst + lateCount++) % late.length;
        } else {
            l = lateFirst;
            lateFirst = (lateFirst + 1) % late.length;
        }
        late[l] = arrivedNanos - s.startNanos;
        lateAt[l] = arrivedNanos;
    }

    /**
     * How far behind a frame shown at {@code showAt} is to be shown, moved on
     * from the last frame's: while {@code newest} (the span handed over last)
     * says the player's car is held, as far as the latest ticks needed and
     * never so far that it cannot be back to nothing when the player can
     * drive; otherwise going to nothing. {@code lead} is how long a frame
     * takes from being placed to being shown.
     */
    long delay(long showAt, PoseSpan newest, long lead) {
        boolean firstFrame = lastShowAt == 0L;
        long step = firstFrame ? 0L : Math.max(0L, Math.min(LONGEST_STEP_NANOS, showAt - lastShowAt));
        lastShowAt = showAt;
        long target = 0L;
        long held = newest.heldNanos > 0L ? newest.startNanos + newest.heldNanos - showAt : 0L;
        if (held > 0L && count > 0) {
            long need = 0L;
            for (int k = 0; k < lateCount; k++) {
                int i = (lateFirst + k) % late.length;
                if (showAt - lateAt[i] <= WINDOW_NANOS) {
                    need = Math.max(need, late[i]);
                }
            }
            // as far behind as the slowest tick lately needed, letting go slowly: shrinking at once and growing
            // again at the next slow tick would stop and jump
            peak = Math.max(Math.min(MOST_NANOS, need + lead + MARGIN_NANOS), peak - (long) (step * PEAK_FALL));
            target = Math.min(peak, (long) (held * FALL)); // back to nothing as the player's car is let go
        } else {
            peak = 0L;
        }
        if (firstFrame && delay == 0D) {
            delay = target; // the race's first frame: nothing shown yet to jump from
        } else if (target > delay) {
            delay = Math.min(target, delay + step * RISE);
        } else {
            delay = Math.max(target, delay - step * FALL);
        }
        return (long) delay;
    }

    /**
     * The span that shows the race at {@code moment} (on the clock the ticks
     * are due by, as {@link PoseSpan#motionAt} counts), into {@link #chosen}
     * and {@link #alpha}: {@code newest} if it is the run-ahead tick's and
     * the moment is in it, else the kept tick it falls in, the latest one
     * carried on a little if the moment is past it (as a frame does while
     * the next tick is worked out).
     *
     * @return false if no tick is kept: the frame is placed as before
     */
    boolean pick(long moment, PoseSpan newest) {
        if (count == 0) {
            return false;
        }
        if (newest.ahead && moment - (newest.startNanos + newest.lengthNanos) >= 0L) {
            chosen = newest;
            alpha = newest.alphaAt(moment - newest.lengthNanos, true);
            return true;
        }
        for (int k = count - 1; k >= 0; k--) {
            PoseSpan s = spans[(first + k) % KEPT];
            if (moment - s.startNanos >= 0L || k == 0) {
                chosen = s;
                // the latest carries on past its end as a frame does; an earlier one only reaches the next
                alpha = s.alphaAt(moment, k == count - 1);
                return true;
            }
        }
        return false;
    }
}
