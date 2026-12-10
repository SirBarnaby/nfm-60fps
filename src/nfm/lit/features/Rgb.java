package nfm.lit.features;

/**
 * The extras' arithmetic on colours (0xRRGGBB), in one place: each extra had
 * its own copy of the same few lines. Only for what is drawn.
 */
public final class Rgb {

    /* the light the extras' solid things are lit by: from above, a little from one side and from behind */
    private static final float LIGHT_X = 0.36F;
    private static final float LIGHT_Y = -0.84F;
    private static final float LIGHT_Z = 0.40F;

    private Rgb() {
    }

    /** {@code a} moved {@code share} of the way to {@code b}, the share held to 0 to 1, each channel rounded. */
    public static int mix(int a, int b, float share) {
        float t = Math.max(0F, Math.min(1F, share));
        int r = Math.round((a >> 16 & 0xff) + ((b >> 16 & 0xff) - (a >> 16 & 0xff)) * t);
        int g = Math.round((a >> 8 & 0xff) + ((b >> 8 & 0xff) - (a >> 8 & 0xff)) * t);
        int bl = Math.round((a & 0xff) + ((b & 0xff) - (a & 0xff)) * t);
        return r << 16 | g << 8 | bl;
    }

    /** {@code a} turned {@code share} (0 to 1, not held there) of the way to {@code b}, each channel cut to a whole number. */
    public static int blend(int a, int b, float share) {
        int r = (int) (((a >> 16) & 0xFF) + ((((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * share));
        int g = (int) (((a >> 8) & 0xFF) + ((((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * share));
        int bl = (int) ((a & 0xFF) + (((b & 0xFF) - (a & 0xFF)) * share));
        return r << 16 | g << 8 | bl;
    }

    /** {@code rgb} times {@code f} (not below 0), each channel cut to a whole number and no brighter than 255. */
    public static int times(int rgb, float f) {
        int r = Math.min(255, (int) ((rgb >> 16 & 0xff) * f));
        int g = Math.min(255, (int) ((rgb >> 8 & 0xff) * f));
        int b = Math.min(255, (int) ((rgb & 0xff) * f));
        return r << 16 | g << 8 | b;
    }

    /** How much a face turned along {@code (nx, ny, nz)} (one unit long) faces the light: 1 straight at it, below 0 away. */
    public static float light(float nx, float ny, float nz) {
        return -(nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
    }

    /**
     * {@code rgb} lit for a face whose normal {@code (nx, ny, nz)} points out
     * of it (up is {@code (0, -1, 0)}): {@link #lit} with the normal turned
     * round, as {@link #light} takes it the light's own way round, so a face
     * open to the sky is lit full.
     */
    public static int litOut(int rgb, float nx, float ny, float nz) {
        return lit(rgb, -nx, -ny, -nz);
    }

    /** {@code rgb} lit by the light from above: a face turned to it full, one turned away darker. */
    public static int lit(int rgb, float nx, float ny, float nz) {
        float k = 0.62F + 0.38F * Math.max(-0.4F, Math.min(1F, light(nx, ny, nz)));
        int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * k));
        int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * k));
        int b = Math.min(255, (int) ((rgb & 0xFF) * k));
        return r << 16 | g << 8 | b;
    }
}
