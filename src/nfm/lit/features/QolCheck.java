package nfm.lit.features;

import static nfm.lit.features.ExtrasCheck.check;

/**
 * The checks of the conveniences around the extras and the races (the
 * owner's picks of 2 December 2026): the extras' presets, the results'
 * breakdown ({@link nfm.lit.ResultsCheck}), the pads' stick steering and
 * button names ({@link nfm.lit.PadCheck}) and the chase camera's settings
 * ({@link nfm.lit.CameraCheck}).
 * {@code java -cp madness.jar nfm.lit.features.ExtrasCheck qol}.
 */
final class QolCheck {

    private static final String F = "qol";

    private QolCheck() {
    }

    static void run() {
        int[] saved = new int[FeatureSettings.all().length];
        FeatureSettings.Switch[] all = FeatureSettings.all();
        for (int i = 0; i < all.length; i++) {
            saved[i] = all[i].value();
        }
        try {
            presets();
            nfm.lit.ResultsCheck.run(F);
            nfm.lit.PadCheck.run(F);
            nfm.lit.CameraCheck.run(F);
        } finally {
            for (int i = 0; i < all.length; i++) {
                FeatureSettings.set(all[i].id, saved[i]);
            }
        }
    }

    /** Classic turns every extra off, LIT the look and sound ones on, Everything all; the weather and details keep theirs. */
    private static void presets() {
        FeatureSettings.set("weather", 3);
        FeatureSettings.set("skiddetail", 0);
        FeatureSettings.preset(FeatureSettings.LIT, true);
        boolean lit = FeatureSettings.on("skidmarks") && FeatureSettings.on("enginesound")
                && FeatureSettings.on("physx") && !FeatureSettings.on("powerups") && !FeatureSettings.on("handling")
                && !FeatureSettings.on("customgame") && FeatureSettings.preset() == FeatureSettings.LIT;
        FeatureSettings.preset(FeatureSettings.EVERYTHING, true);
        boolean everything = FeatureSettings.on("powerups") && FeatureSettings.on("tailwhip")
                && FeatureSettings.on("realism") && FeatureSettings.preset() == FeatureSettings.EVERYTHING;
        FeatureSettings.set("wingtrail", 0);
        boolean custom = FeatureSettings.preset() == FeatureSettings.CUSTOM;
        FeatureSettings.preset(FeatureSettings.CLASSIC, true);
        int on = 0;
        for (FeatureSettings.Switch s : FeatureSettings.all()) {
            on += s.owner.equals(s.id) && s.on() && !"weather".equals(s.id) ? 1 : 0;
        }
        boolean classic = on == 0 && FeatureSettings.preset() == FeatureSettings.CLASSIC;
        boolean kept = FeatureSettings.get("weather") == 3 && FeatureSettings.get("skiddetail") == 0;
        boolean named = FeatureSettings.presetNamed("lit") == FeatureSettings.LIT
                && FeatureSettings.presetNamed("Custom") < 0;
        // for one run: -Dnfm.features=lit
        String before = System.getProperty("nfm.features");
        System.setProperty("nfm.features", "lit");
        FeatureSettings.load(cookie -> "xtraweather".equals(cookie) ? 2 : -1);
        boolean property = FeatureSettings.preset() == FeatureSettings.LIT && FeatureSettings.get("weather") == 2;
        if (before == null) {
            System.clearProperty("nfm.features");
        } else {
            System.setProperty("nfm.features", before);
        }
        check(F, "the extras' presets set every extra at once", lit && everything && custom && classic && kept && named
                && property,
                "LIT: the look and sound extras on, the race ones off " + lit + "; Everything: all on " + everything
                        + "; one changed shows Custom " + custom + "; Classic: " + on + " extras left on; the weather"
                        + " and the skidmarks' detail kept their choice " + kept + "; named by text " + named
                        + "; -Dnfm.features=lit gives LIT with the saved weather " + property);
    }
}
