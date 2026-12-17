package first.wildfires.compat.minecraft;

public final class EcologyProbeTest {
    public static void main(String[] args) {
        int[] counts = new int[16];
        int[] paths = new int[5];
        for (int t = 0; t < EcologyProbe.TOTAL; t++) {
            int m = EcologyProbe.modeAt(t);
            counts[m]++;
            for (int op = 0; op < 5; op++) if (EcologyProbe.use(m, op)) paths[op]++;
            if (EcologyProbe.use(m, 1) && !EcologyProbe.use(m, 0)) throw new AssertionError("spread needs soil");
            if ((t+1) % EcologyProbe.ROUND == 0) {
                for (int n : counts) if (n != (t+1)/16) throw new AssertionError("unbalanced");
            }
        }
        if (!java.util.Arrays.equals(paths,new int[]{1440,960,480,960,960})) throw new AssertionError();
        System.out.println("16 modes x 120 ticks, balanced over 12 rounds");
    }
}
