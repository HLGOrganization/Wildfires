package first.wildfires.bow;

public final class BowBendGameSelfTest {
    private BowBendGameSelfTest() {
    }

    public static void main(String[] args) {
        checkWidths(true, 0.0D, 0.0D, 0.05D, 0.80D, 0.15D);
        checkWidths(false, 0.0D, 0.0D, 0.05D, 0.80D, 0.15D);
        checkWidths(true, 200.0D, 0.0D, 0.05D, 0.0D, 0.95D);
        checkWidths(false, 200.0D, 0.0D, 0.05D, 0.0D, 0.95D);
        checkWidths(true, 400.0D, 0.05D, 0.10D, 0.0D, 0.85D);
        checkWidths(false, 400.0D, 0.10D, 0.20D, 0.0D, 0.70D);

        checkZone(0.02D, true, 0.0D, BowBendGame.Zone.RED);
        checkZone(0.10D, true, 0.0D, BowBendGame.Zone.BLACK);
        checkZone(0.50D, true, 0.0D, BowBendGame.Zone.YELLOW);
        checkZone(0.50D, true, 200.0D, BowBendGame.Zone.YELLOW);
        // Keep the assertion inside the yellow interval instead of on its floating-point edge.
        checkZone(0.48D, true, 200.0D, BowBendGame.Zone.YELLOW);
        checkZone(0.47D, true, 200.0D, BowBendGame.Zone.RED);
        checkZone(0.50D, true, 201.0D, BowBendGame.Zone.GREEN);
        checkZone(0.50D, true, 400.0D, BowBendGame.Zone.GREEN);
        checkZone(0.46D, true, 400.0D, BowBendGame.Zone.YELLOW);
        checkZone(0.20D, true, 400.0D, BowBendGame.Zone.RED);
        System.out.println("BowBendGameSelfTest PASS");
    }

    private static void checkWidths(boolean dry, double temperature, double green, double yellow,
                                    double black, double red) {
        checkNear(BowBendGame.greenWidthAt(dry, temperature), green, "green width");
        checkNear(BowBendGame.yellowWidthAt(dry, temperature), yellow, "yellow width");
        checkNear(BowBendGame.blackWidthAt(temperature), black, "black width");
        checkNear(BowBendGame.redWidthAt(dry, temperature), red, "red width");
        checkNear(green + yellow + black + red, 1.0D, "total width");
    }

    private static void checkZone(double position, boolean dry, double temperature, BowBendGame.Zone expected) {
        BowBendGame.Zone actual = BowBendGame.zoneAt(position, dry, temperature);
        if (actual != expected) {
            throw new AssertionError("Expected " + expected + " at " + temperature + " C, got " + actual);
        }
    }

    private static void checkNear(double actual, double expected, String label) {
        if (Math.abs(actual - expected) > 1.0E-9D) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
