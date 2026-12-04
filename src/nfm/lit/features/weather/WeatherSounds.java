package nfm.lit.features.weather;

import nfm.lit.features.GameHooks;
import nfm.lit.features.sounds.Recordings;

/**
 * The weather's sounds, each a real recording ({@code sounds\sources.tsv}
 * names them) looping around the listener through the 3D sound, so Classic
 * sound never hears them: rain falling all around, rain drumming on the
 * roof from inside a closed car, and the wind of a snowfall.
 */
final class WeatherSounds {

    static final String RAIN = "wx-rain";
    static final String ROOF = "wx-roof";
    static final String WIND = "wx-wind";
    /* later details' sounds, given with the rest: a splash, a lump of snow landing */
    static final String SPLASH = "wx-splash";
    static final String HIT = "wx-hit";
    /*
     * the cars' tyres on the weather's ground, laid grain by grain at each car by the 3D sound (Sound3D's tyre
     * voice, which names them too): a hiss on the wet road and the water thrown up at speed; a press through
     * snow and the swish of wet snow at speed
     */
    static final String TYRE_WET = "wx-tyrewet";
    static final String SPRAY = "wx-spray";
    static final String TYRE_SNOW = "wx-tyresnow";
    static final String SLUSH = "wx-tyreslush";
    /** One wipe of a blade over wet glass, heard from inside the car. */
    static final String WIPE = "wx-wipe";
    /** Thunder, a second or so after its lightning. */
    static final String THUNDER = "wx-thunder";

    /*
     * How loud the beds are against the cars. At first the rain alone was 2.5 to 6 dB louder than every car
     * together, and the rain and the snow's wind pushed the mix to its limiter (the sound harness, 2026-12-04):
     * now they lie under the engines, heard all around.
     */
    static final float RAIN_LEVEL = 0.32F;
    static final float WIND_LEVEL = 0.5F;

    /** The 3D sound's beds the weather uses. */
    static final int RAIN_BED = 0;
    static final int ROOF_BED = 1;
    static final int WIND_BED = 2;

    private WeatherSounds() {
    }

    /** Gives the 3D sound the recordings, once for the game. */
    static synchronized void make() {
        Recordings.give(RAIN, "rain", false);
        Recordings.give(ROOF, "rainroof", false);
        Recordings.give(WIND, "snowwind", false);
        Recordings.give(SPLASH, "splash", false);
        Recordings.give(TYRE_WET, "tyrewet", false);
        Recordings.give(SPRAY, "spray", false);
        Recordings.give(TYRE_SNOW, "tyresnow", false);
        Recordings.give(SLUSH, "tyreslush", false);
        Recordings.give(HIT, "snowhit", false);
        Recordings.give(WIPE, "wipewet", false);
        Recordings.give(THUNDER, "thunder", false);
    }

    /**
     * What is heard all around this tick: {@code snow} or rain, the
     * listener at {@code speed} of their car's top speed (0 to 1) and, if
     * {@code inside}, under the roof of a closed car (the helmet cam);
     * {@code gust} how hard the wind gusts (0 to 1): the rain and the wind
     * are louder in a squall. The tyres are not heard here but at each car.
     */
    static void around(GameHooks hooks, boolean snow, float speed, boolean inside, float gust) {
        if (!hooks.sound3d()) {
            return;
        }
        if (snow) {
            hooks.bed(RAIN_BED, null, 0F, 1F);
            hooks.bed(ROOF_BED, null, 0F, 1F);
            hooks.bed(WIND_BED, WIND, WIND_LEVEL * (0.3F + 0.3F * speed + 0.4F * gust) * (inside ? 0.55F : 1F),
                    0.92F + 0.2F * speed + 0.12F * gust);
        } else {
            // the wind is heard in the rain only while it gusts
            float wind = Math.max(0F, gust - 0.3F) * 0.7F;
            hooks.bed(WIND_BED, wind > 0.02F ? WIND : null, WIND_LEVEL * wind * (inside ? 0.55F : 1F),
                    0.9F + 0.2F * gust);
            hooks.bed(RAIN_BED, RAIN, RAIN_LEVEL * (inside ? 0.26F + 0.1F * gust : 0.5F + 0.2F * speed + 0.25F * gust),
                    1F);
            hooks.bed(ROOF_BED, inside ? ROOF : null, inside ? RAIN_LEVEL * 0.6F : 0F, 1F);
        }
    }

    /** Nothing more is heard of the weather. */
    static void silence(GameHooks hooks) {
        for (int bed = RAIN_BED; bed <= WIND_BED; bed++) {
            hooks.bed(bed, null, 0F, 1F);
        }
    }
}
