package nfm.lit.features;

/**
 * A car's place and turn after a tick, as {@link RaceView} has it, with its
 * sines and cosines worked out once: turns world points into the car's own
 * frame (as its model's corners are) and back. What an extra draws with a
 * car, lights and the rain on it, is worked out in the world and drawn in
 * the car's frame ({@link Canvas#onCar}, {@link Canvas#onBody},
 * {@link Canvas#onGround}), so every frame between the ticks shows it where
 * the car is then, turned as the car is (the owner, 2026-12-12: the
 * headlights and tail lights "lag behind").
 */
public final class CarFrame {

    private float x;
    private float y;
    private float z;
    private float sr;
    private float cr;
    private float sp;
    private float cp;
    private float sy;
    private float cy;

    /** Car {@code car} as it is after the tick {@code r} shows; this frame. */
    public CarFrame of(RaceView r, int car) {
        x = r.x[car];
        y = r.y[car];
        z = r.z[car];
        double roll = Math.toRadians(r.xy[car]);
        double pitch = Math.toRadians(r.zy[car]);
        double yaw = Math.toRadians(r.xz[car]);
        sr = (float) Math.sin(roll);
        cr = (float) Math.cos(roll);
        sp = (float) Math.sin(pitch);
        cp = (float) Math.cos(pitch);
        sy = (float) Math.sin(yaw);
        cy = (float) Math.cos(yaw);
        return this;
    }

    /** World point {@code (wx, wy, wz)} in the car's own frame, into {@code out[at..at+2]}: undoes {@link #toWorld}. */
    public void toCar(float wx, float wy, float wz, float[] out, int at) {
        float dx = wx - x;
        float dy = wy - y;
        float dz = wz - z;
        // the yaw undone, then the pitch, then the roll (RaceView.toWorld turns by roll, pitch, yaw)
        float x1 = dx * cy + dz * sy;
        float z2 = -dx * sy + dz * cy;
        float y1 = dy * cp + z2 * sp;
        out[at + 2] = -dy * sp + z2 * cp;
        out[at] = x1 * cr + y1 * sr;
        out[at + 1] = -x1 * sr + y1 * cr;
    }

    /** The {@code n} world corners {@code wx, wy, wz} in the car's own frame, into {@code lx, ly, lz}. */
    public void toCar(float[] wx, float[] wy, float[] wz, int n, float[] lx, float[] ly, float[] lz) {
        for (int k = 0; k < n; k++) {
            float dx = wx[k] - x;
            float dy = wy[k] - y;
            float dz = wz[k] - z;
            float x1 = dx * cy + dz * sy;
            float z2 = -dx * sy + dz * cy;
            float y1 = dy * cp + z2 * sp;
            lz[k] = -dy * sp + z2 * cp;
            lx[k] = x1 * cr + y1 * sr;
            ly[k] = -x1 * sr + y1 * cr;
        }
    }

    /** Point {@code (lx, ly, lz)} of the car's own frame in the world, into {@code out[0..2]}, as {@link RaceView#toWorld}. */
    public void toWorld(float lx, float ly, float lz, float[] out) {
        float x1 = lx * cr - ly * sr;
        float y1 = lx * sr + ly * cr;
        float y2 = y1 * cp - lz * sp;
        float z2 = y1 * sp + lz * cp;
        out[0] = x + x1 * cy - z2 * sy;
        out[1] = y + y2;
        out[2] = z + x1 * sy + z2 * cy;
    }
}
