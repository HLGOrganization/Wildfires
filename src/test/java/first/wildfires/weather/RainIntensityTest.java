package first.wildfires.weather;

public final class RainIntensityTest {
    public static void main(String[] args) {
        float[][] expected = {{.3f,.6f,1f,1.5f,2f},{.8f,1.2f,1.8f,2.5f,3.5f}};
        for (int mode = 0; mode < 2; mode++) {
            for (int i = 0; i < 5; i++) {
                float scale = RainIntensity.scale(50 + 100*i, mode == 1);
                if (Math.abs(scale - expected[mode][i]) > .00001f) throw new AssertionError();
                int sum = 0;
                for (int r = 0; r < 10000; r++) sum += RainIntensity.roundedGain(scale, (r + .5f) / 10000);
                if (Math.abs(sum / 10000f - scale) > .0001f) throw new AssertionError();
            }
        }
        for (int i = -10; i <= 510; i++) {
            for (boolean storm : new boolean[]{false, true}) {
                float delta = RainIntensity.scale(i + 1, storm) - RainIntensity.scale(i, storm);
                if (delta < 0 || delta > .01001f) throw new AssertionError();
            }
            if (RainIntensity.scale(i, true) <= RainIntensity.scale(i, false)) throw new AssertionError();
        }
        System.out.println("Rain curves and fractional gains passed");
    }
}
