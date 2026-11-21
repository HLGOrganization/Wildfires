package first.wildfires.bow;

import java.util.function.IntBinaryOperator;

/** Visible arc coordinates in the source texture, measured at pixel centers. */
final class BowBendTrack {
    final int width;
    final int height;
    final int firstColumn;
    final int lastColumn;
    private final byte[] alpha;
    private final double[] centerY;

    BowBendTrack(int width, int height, IntBinaryOperator pixelAlpha) {
        this.width = width;
        this.height = height;
        alpha = new byte[width * height];
        centerY = new double[width];

        int first = -1;
        int previous = -1;
        for (int x = 0; x < width; x++) {
            double weightedY = 0.0D;
            int totalAlpha = 0;
            for (int y = 0; y < height; y++) {
                int opacity = pixelAlpha.applyAsInt(x, y);
                alpha[y * width + x] = (byte) opacity;
                weightedY += (y + 0.5D) * opacity;
                totalAlpha += opacity;
            }
            if (totalAlpha == 0) {
                continue;
            }
            centerY[x] = weightedY / totalAlpha;
            if (previous < 0) {
                first = x;
            } else {
                for (int gap = previous + 1; gap < x; gap++) {
                    double fraction = (gap - previous) / (double) (x - previous);
                    centerY[gap] = lerp(centerY[previous], centerY[x], fraction);
                }
            }
            previous = x;
        }
        if (first == previous) {
            throw new IllegalArgumentException("Bow-bend track must have at least two visible columns");
        }
        firstColumn = first;
        lastColumn = previous;
    }

    int alphaAt(int x, int y) {
        return Byte.toUnsignedInt(alpha[y * width + x]);
    }

    double positionAt(double column) {
        return (column - firstColumn) / (lastColumn - firstColumn);
    }

    double columnAt(double position) {
        return lerp(firstColumn, lastColumn, position);
    }

    double centerYAt(double column) {
        int left = (int) Math.floor(column);
        return lerp(centerY[left], centerY[Math.min(left + 1, lastColumn)], column - left);
    }

    private static double lerp(double start, double end, double fraction) {
        return start + (end - start) * fraction;
    }
}
