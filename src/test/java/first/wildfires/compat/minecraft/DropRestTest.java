package first.wildfires.compat.minecraft;

public final class DropRestTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        var gate = new DropRest.Gate();
        for (int i = 1; i < 20; i++) check(!gate.advance(true, i > 1, i + 1));
        check(gate.advance(true, true, 21));
        int full = 0, moves = 0;
        for (int i = 22; i <= 221; i++) if (!gate.advance(true, true, i)) {
            full++;
            if (i % 4 == 0) moves++;
        }
        check(moves == 10);
        check(full == 10);
        check(!gate.advance(true, false, 222));
        for (int i = 1; i <= 18; i++) check(!gate.advance(true, true, i));
        check(!gate.advance(false, true, 19));
        check(!gate.advance(true, true, 21));
        check(DropRest.Gate.gentle(0, -0.16, 0));
        check(!DropRest.Gate.gentle(0, -0.18, 0));
        check(!DropRest.Gate.gentle(0, 0.01, 0));
        check(!DropRest.Gate.gentle(0.001, 0, 0));
        check(!DropRest.Gate.gentle(0, 0, -0.001));
        check(DropRest.Gate.inactiveFireTimer(-1));
        check(DropRest.Gate.inactiveFireTimer(0));
        check(!DropRest.Gate.inactiveFireTimer(1));
        check(!DropRest.Gate.inactiveFireTimer(Integer.MAX_VALUE));
        for (int i = 0; i < 20; i++) gate.advance(true, true, i);
        check(gate.advance(true, true, 21));
        gate.reset();
        for (int i = 1; i < 20; i++) check(!gate.advance(true, true, i));
        check(gate.advance(true, true, 21));
        int[] scans = new int[20];
        for (int id = -1000; id < 1000; id++) {
            int attempts = 0;
            for (int tick = 0; tick < 20; tick++) if (DropRest.Gate.rebuild(tick + id)) {
                scans[tick]++;
                attempts++;
            }
            check(attempts == 1);
        }
        for (int bucket : scans) check(bucket == 100);
        var stamp = new DropCell.Stamp();
        long[] rev = { 0, 0 };
        DropCell low = () -> rev[0], high = () -> rev[1];
        check(!stamp.valid());
        stamp.capture(low, high);
        check(stamp.matches(low, high));
        check(!stamp.matches(high, low));
        rev[0]++;
        check(!stamp.valid());
        stamp.capture(low, high);
        rev[1]++;
        check(!stamp.valid());
        stamp.capture(low, low);
        check(stamp.valid());
        rev[0]++;
        check(!stamp.valid());
        stamp.reset();
        check(!stamp.valid());
        check(!DropRest.Gate.interior(-16, -4));
        check(!DropRest.Gate.interior(8, -1));
        check(DropRest.Gate.interior(-2, -15));
        // A replacement with identical counters is not the same live palette.
        DropCell replacement = () -> rev[0];
        stamp.capture(low, high);
        check(!stamp.matches(replacement, high));
        check(!stamp.matches(low, replacement));
        check(stamp.matches(low, high));
        stamp.capture(low, low);
        check(!stamp.matches(replacement, replacement));
        check(!stamp.matches(low, replacement));
        System.out.println("DropRest gate OK, 10 full checks in 200 ticks");
    }
}
