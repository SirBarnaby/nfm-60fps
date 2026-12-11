package nfm.lit;

import nfm.lit.features.ExtrasCheck;

/**
 * Checks the game's side of the weather's look (weather, "Snow lies on
 * ramps and obstacles", "The stage's far land and pieces suit the
 * weather"): how much of what falls a face holds by its slope, the cover
 * and the sides' grade laid on a face, the far hills graded, the dust a
 * wheel throws off a covered road.
 */
public final class WeatherLookCheck {

    private static final String F = "weather";
    private static final int TAN = 0xbea06e;

    private WeatherLookCheck() {
    }

    public static void run() {
        try {
            slopes();
            faces();
            hillsAndDust();
        } finally {
            FeatureBridge.coverRoads = 0;
            FeatureBridge.coverCars = 0;
            FeatureBridge.sidesShare = 0;
            FeatureBridge.sidesTops = 0;
            FeatureBridge.hillsShare = 0;
        }
    }

    /** A face {@code run} long and {@code wide} across, rising {@code rise} along its length (y grows downward). */
    private static int holds(int run, int wide, int rise) {
        return Plane.holds(new int[] {0, wide, wide, 0}, new int[] {250, 250, 250 - rise, 250 - rise},
                new int[] {0, 0, run, run}, 4);
    }

    private static void slopes() {
        int level = holds(200, 60, 0);
        int ramp = holds(200, 60, 100); // 26.6 degrees: the old test (no higher than half its narrower side) left it bare
        int thirty = holds(200, 60, 114); // 29.7 degrees
        int forty = holds(200, 60, 168); // 40 degrees
        int sixty = holds(100, 60, 173); // 60 degrees
        int wall = Plane.holds(new int[] {0, 60, 60, 0}, new int[] {250, 250, 150, 150}, new int[] {0, 0, 0, 0}, 4);
        int turned = Plane.holds(new int[] {0, 0, 60, 60}, new int[] {250, 150, 150, 250}, new int[] {0, 200, 200, 0}, 4);
        ExtrasCheck.check(F, "snow lies on a ramp as on a level road up to 30 degrees, less steeper, none on a wall",
                level == 256 && ramp == 256 && thirty == 256 && forty > 0 && forty < 256 && sixty == 0 && wall == 0
                        && turned == ramp,
                "of 256: level " + level + ", 26.6 degrees " + ramp + ", 29.7 " + thirty + ", 40 " + forty + ", 60 "
                        + sixty + ", a wall " + wall + ", the ramp wound the other way " + turned);
    }

    private static void faces() {
        FeatureBridge.coverRed = 0xee;
        FeatureBridge.coverGreen = 0xf1;
        FeatureBridge.coverBlue = 0xf6;
        FeatureBridge.coverRoads = 235;
        FeatureBridge.coverCars = 97;
        FeatureBridge.sidesRgb = 0xd2dbe8;
        FeatureBridge.sidesShare = 115;
        int top = Plane.weathered(TAN, 256, false, false, false);
        int side = Plane.weathered(TAN, 0, false, false, false);
        int slope = Plane.weathered(TAN, 128, false, false, false);
        // how much of its own colour each shows: the same face from black, against tan
        float ownTop = own(top, Plane.weathered(0, 256, false, false, false));
        float ownSide = own(side, Plane.weathered(0, 0, false, false, false));
        float ownSlope = own(slope, Plane.weathered(0, 128, false, false, false));
        int car = Plane.weathered(TAN, 0, true, false, false);
        int lamp = Plane.weathered(TAN, 0, false, false, true);
        int wheel = Plane.weathered(TAN, 256, true, true, false);
        FeatureBridge.coverRoads = 0;
        FeatureBridge.sidesTops = 256; // as rain grades every face
        int wetTop = Plane.weathered(TAN, 256, false, false, false);
        FeatureBridge.sidesTops = 0;
        FeatureBridge.coverCars = 0;
        FeatureBridge.sidesShare = 0;
        int dry = Plane.weathered(TAN, 0, false, false, false);
        boolean covered = blue(top) > 0xe0 && red(top) > 0xe0;
        boolean frosted = blue(side) - red(side) > blue(TAN) - red(TAN) + 30;
        boolean between = blue(slope) > blue(side) && blue(slope) < blue(top)
                && ownSlope <= (ownTop + ownSide) / 2F + 0.01F;
        ExtrasCheck.check(F, "a piece's top holds the snow, its side and steep faces are frosted cold, a car keeps its own",
                covered && frosted && between && car == TAN && lamp == TAN && wheel == TAN && dry == TAN
                        && wetTop == side,
                "a tan " + hex(TAN) + ": top " + hex(top) + ", side " + hex(side) + ", 45-degree face " + hex(slope)
                        + " (showing " + Math.round(ownTop * 100F) + "%, " + Math.round(ownSide * 100F) + "% and "
                        + Math.round(ownSlope * 100F) + "% of its own colour)"
                        + ", a car's side " + hex(car) + ", a lamp " + hex(lamp) + ", a wheel " + hex(wheel)
                        + ", a top graded as a side " + hex(wetTop) + ", dry " + hex(dry));
    }

    private static void hillsAndDust() {
        int[] hill = {128, 71, 0};
        boolean same = FeatureBridge.hills(hill) == hill;
        FeatureBridge.hillsRgb = 0xe2eaf6;
        FeatureBridge.hillsShare = 230;
        int[] snowy = FeatureBridge.hills(hill).clone();
        FeatureBridge.hillsShare = 0;
        int[] road = {190, 160, 110};
        boolean roadSame = FeatureBridge.covered(road) == road;
        FeatureBridge.coverRoads = 235;
        int[] dust = FeatureBridge.covered(road).clone();
        FeatureBridge.coverRoads = 0;
        ExtrasCheck.check(F, "the far hills are graded by the weather, and a wheel's dust off a covered road is the cover's",
                same && roadSame && snowy[2] > snowy[0] - 10 && snowy[0] > hill[0] && dust[2] > 0xd0,
                "a hill (128, 71, 0) shows (" + snowy[0] + ", " + snowy[1] + ", " + snowy[2] + ") in snow; dust off a tan"
                        + " road (" + dust[0] + ", " + dust[1] + ", " + dust[2] + ")");
    }

    /** The share of tan a face weathered from tan shows ({@code fromTan}), against the same face from black. */
    private static float own(int fromTan, int fromBlack) {
        return (red(fromTan) - red(fromBlack)) / (float) red(TAN);
    }

    private static int red(int rgb) {
        return rgb >> 16 & 0xff;
    }

    private static int blue(int rgb) {
        return rgb & 0xff;
    }

    private static String hex(int rgb) {
        return String.format("#%06x", rgb & 0xffffff);
    }
}
