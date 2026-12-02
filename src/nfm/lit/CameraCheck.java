package nfm.lit;

import nfm.lit.features.ExtrasCheck;

/**
 * The check of the chase camera's settings (camera, "The chase camera is
 * the player's to set"), run with the conveniences' checks
 * ({@code java -cp madness.jar nfm.lit.features.ExtrasCheck qol}): at the
 * game's own settings the camera is not moved; farther, higher and wider
 * move it as set, with the car kept where the game shows it; and the
 * smoothing eases the heading and the height.
 */
public final class CameraCheck {

    private CameraCheck() {
    }

    public static void run(String feature) {
        int fov = ChaseCamera.fov();
        int distance = ChaseCamera.distance();
        int height = ChaseCamera.height();
        int smoothing = ChaseCamera.smoothing();
        try {
            placing(feature);
            easing(feature);
        } finally {
            ChaseCamera.setFov(fov);
            ChaseCamera.setDistance(distance);
            ChaseCamera.setHeight(height);
            ChaseCamera.setSmoothing(smoothing);
        }
    }

    /** The game's camera behind a car heading 30 degrees, at the game's own place, as Medium.follow puts it. */
    private static int[] game(int carX, int carY, int carZ, int heading) {
        double h = Math.toRadians(heading);
        return new int[] {carX - GameFacts.GAME_WIDTH / 2 + (int) (ChaseCamera.DISTANCE * Math.sin(h)), carY - 250 - 360,
            carZ - 50 - (int) (ChaseCamera.DISTANCE * Math.cos(h)), 360 - heading, ChaseCamera.PITCH};
    }

    private static void placing(String feature) {
        ChaseCamera.setFov(100);
        ChaseCamera.setDistance(100);
        ChaseCamera.setHeight(100);
        ChaseCamera.setSmoothing(ChaseCamera.SMOOTHING_OFF);
        int[] own = game(1000, 200, 5000, 30);
        int[] cam = own.clone();
        float raw = ChaseCamera.heading(cam, 1000, 5000);
        ChaseCamera.place(cam, 1000, 200, 5000, raw, 200);
        boolean same = ChaseCamera.classic() && Math.abs(raw - 30F) < 0.2F && Math.abs(cam[0] - own[0]) <= 1
                && cam[1] == own[1] && Math.abs(cam[2] - own[2]) <= 1 && cam[3] == own[3] && cam[4] == own[4];
        ChaseCamera.setDistance(200);
        ChaseCamera.setHeight(160);
        ChaseCamera.setFov(125);
        int[] far = own.clone();
        ChaseCamera.place(far, 1000, 200, 5000, raw, 200);
        float behind = (float) Math.hypot(far[0] + GameFacts.GAME_WIDTH / 2 - 1000, far[2] + 50 - 5000);
        double carBelow = Math.toDegrees(Math.atan2(250, 800)) - ChaseCamera.PITCH;
        double nowBelow = Math.toDegrees(Math.atan2(400, 1600)) - far[4];
        boolean moved = Math.abs(behind - 1600F) < 3F && far[1] == own[1] - 150 && Math.abs(nowBelow - carBelow) < 1D
                && far[3] == own[3] && ChaseCamera.focus(400) == 320 && !ChaseCamera.classic();
        ExtrasCheck.check(feature, "the chase camera moves as set and only then", same && moved,
                "at the game's own: " + java.util.Arrays.toString(cam) + " for " + java.util.Arrays.toString(own) + " "
                        + same + "; at 200% distance, 160% height, 125% wide: " + Math.round(behind)
                        + " behind (1600), " + (own[1] - far[1]) + " higher (150), the car "
                        + Math.round(nowBelow * 10) / 10D + " degrees below the middle (" + Math.round(carBelow * 10) / 10D
                        + "), focus " + ChaseCamera.focus(400) + " (320) " + moved);
    }

    private static void easing(String feature) {
        ChaseCamera.setSmoothing(ChaseCamera.SMOOTHING_OFF);
        float[] off = ChaseCamera.step(true, 0F, 100F, 40F, 300F);
        ChaseCamera.setSmoothing(ChaseCamera.SMOOTHING_HEAVY);
        float[] heavy = ChaseCamera.step(true, 0F, 100F, 40F, 300F);
        float[] across = ChaseCamera.step(true, 170F, 100F, -170F, 100F); // the short way round
        float[] swing = ChaseCamera.step(true, 0F, 100F, 170F, 100F); // a look back: at once
        float[] first = ChaseCamera.step(false, 0F, 0F, 40F, 300F);
        float[] h = {0F, 100F};
        for (int t = 0; t < 20; t++) {
            h = ChaseCamera.step(true, h[0], h[1], 40F, 300F);
        }
        boolean ok = off[0] == 40F && off[1] == 300F && Math.abs(heavy[0] - 12F) < 0.01F
                && Math.abs(heavy[1] - 160F) < 0.01F && Math.abs(Math.abs(across[0]) - 176F) < 0.01F
                && swing[0] == 170F && first[0] == 40F && Math.abs(h[0] - 40F) < 0.1F && Math.abs(h[1] - 300F) < 0.2F;
        ExtrasCheck.check(feature, "the chase camera's smoothing eases the heading and the height", ok,
                "off: " + off[0] + ", " + off[1] + " (40, 300); heavy a tick on: " + heavy[0] + ", " + heavy[1]
                        + " (12, 160: 70% of the way left kept); across 180: " + across[0] + " (-176 or 176); a look back's swing " + swing[0]
                        + " (170); the first tick " + first[0] + "; after 20 ticks " + h[0] + ", " + h[1]);
    }
}
