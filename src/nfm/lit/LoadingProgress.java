package nfm.lit;

/**
 * How far the game has got making a stage ready, for the loading screen's
 * bar: set by the game thread as it plays the ticks that warm a race up,
 * read when the screen is drawn. Outside the race and the menus' state on
 * purpose: the warm-up check (RaceSession.checksWarmUp) compares everything
 * those hold before and after the warm-up, and this is meant to change.
 */
final class LoadingProgress {

    /** The share of the warm-up played, 0 to 1. */
    static volatile float ready;

    private LoadingProgress() {
    }
}
