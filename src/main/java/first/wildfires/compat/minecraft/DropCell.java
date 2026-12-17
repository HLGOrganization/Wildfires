package first.wildfires.compat.minecraft;

/** Per-section mutation stamp, only compared on the server thread. */
public interface DropCell {
    long wildfires$revision();

    final class Stamp {
        private DropCell low, high;
        private long bottom, top;

        boolean matches(DropCell a, DropCell b) {
            return a == low && b == high && valid();
        }

        boolean valid() {
            return low != null && low.wildfires$revision() == bottom
                    && (low == high || high.wildfires$revision() == top);
        }

        void capture(DropCell a, DropCell b) {
            low = a;
            high = b;
            bottom = a.wildfires$revision();
            top = b.wildfires$revision();
        }

        void reset() { low = high = null; }
    }
}
