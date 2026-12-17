package first.wildfires.compat.minecraft;

public final class EcologyReadsTest {
    public static void main(String[] args) {
        int checks = 0;
        for (int x = -64; x <= 64; x++) for (int z = -64; z <= 64; z++) {
            for (int radius : new int[]{1, 3}) {
                boolean local = Math.floorDiv(x - radius, 16) == Math.floorDiv(x + radius, 16)
                        && Math.floorDiv(z - radius, 16) == Math.floorDiv(z + radius, 16);
                if (EcologyReads.interior(x, z, radius) != local) throw new AssertionError("edge");
                checks++;
            }
            if (!EcologyReads.ownColumn(x, z, Math.floorDiv(x, 16), Math.floorDiv(z, 16))
                    || EcologyReads.ownColumn(x, z, (x >> 4) + 1, z >> 4)) throw new AssertionError("chunk");
        }
        if (EcologyReads.ownColumn(30000000, 0, 1875000, 0)
                || EcologyReads.ownColumn(-30000001, 0, -1875001, 0)) throw new AssertionError("bounds");
        System.out.println("Ecology coordinate checks OK: " + checks);
    }
}
