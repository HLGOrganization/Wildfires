package first.wildfires.weather;

/** Annual rainfall in mm. Interpolate between the five band centres. */
public final class RainIntensity {
    private static final float[] NORMAL = {0.3f, 0.6f, 1f, 1.5f, 2f};
    private static final float[] STORM = {0.8f, 1.2f, 1.8f, 2.5f, 3.5f};

    private RainIntensity() {}

    public static float scale(float mm, boolean storm) {
        if (!Float.isFinite(mm)) return 1f;
        float x = Math.max(0f, Math.min(4f, (mm - 50f) / 100f));
        int i = Math.min(3, (int) x);
        float[] values = storm ? STORM : NORMAL;
        return values[i] + (values[i + 1] - values[i]) * (x - i);
    }

    // Stochastic rounding keeps small positive gains meaningful even below one point.
    public static int roundedGain(float gain, float roll) {
        int whole = (int) gain;
        return whole + (roll < gain - whole ? 1 : 0);
    }
}
